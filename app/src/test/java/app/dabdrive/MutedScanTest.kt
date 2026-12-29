package app.dabdrive

import android.content.Context
import app.dabdrive.radio.ScanMode
import app.dabdrive.radio.UsbRadio
import io.github.jvspier.dabplay.data.StationStore
import io.github.jvspier.dabplay.engine.Broadcast
import io.github.jvspier.dabplay.engine.DabEngine
import io.github.jvspier.dabplay.engine.FakeAudio
import io.github.jvspier.dabplay.engine.FakeDongle
import io.github.jvspier.dabplay.engine.FakeDrivers
import io.github.jvspier.dabplay.engine.FakeFocus
import io.github.jvspier.dabplay.engine.ScriptedTuner
import io.github.jvspier.dabplay.engine.TestLog
import io.github.jvspier.dabplay.engine.TestService
import io.github.jvspier.dabplay.tuner.RawTuner
import io.github.jvspier.dabplay.tuner.Tuned
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.newSingleThreadContext
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.nio.file.Files

/** A muted scan against the real engine and a scripted stick that takes a while to tune, like a real one. */
@OptIn(ExperimentalCoroutinesApi::class, DelicateCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class MutedScanTest {
    private val frequency = 220352 // 11C
    private val service = TestService(0x83C7, "538", subchannel = 2)
    private val scripted = ScriptedTuner(mutableMapOf(frequency to Broadcast.fic(0x8008, "Mux", listOf(service))))
    private val slow = object : RawTuner by scripted {
        override fun tune(khz: Int, retries: Boolean): Tuned {
            Thread.sleep(60)
            return scripted.tune(khz, retries)
        }
    }
    private val main = newSingleThreadContext("test-main")
    private val scope = CoroutineScope(SupervisorJob() + main)
    private lateinit var engine: DabEngine
    private lateinit var radio: UsbRadio

    private fun onMain(block: () -> Unit) = runBlocking(main) { block() }

    private fun await(what: String, condition: () -> Boolean) {
        val end = System.currentTimeMillis() + 20_000
        while (!condition()) {
            assertTrue("timed out waiting for $what: ${radio.state.value}", System.currentTimeMillis() < end)
            Thread.sleep(20)
        }
    }

    @Before
    fun playAStation() {
        val context = RuntimeEnvironment.getApplication()
        val store = StationStore(File(Files.createTempDirectory("muted").toFile(), "stations.json"))
        engine = DabEngine(store, FakeFocus(), { FakeAudio() }, TestLog(), resumeOnStart = { false }, drivers = FakeDrivers { slow })
        onMain {
            radio = UsbRadio(engine, store, context.getSharedPreferences("m", Context.MODE_PRIVATE), scope, idleDelayMs = 100)
            radio.setMutedRefresh(true)
        }
        engine.attach(FakeDongle("usb-1")) // an empty list, so the engine scans first
        await("the first scan") { radio.state.value.stations.size == 1 && radio.state.value.scanMode == ScanMode.NONE }
        onMain { radio.play(radio.state.value.stations.single()) }
        await("playback") { engine.state.value.playing }
    }

    @After
    fun stop() {
        engine.detached(null)
        scope.cancel()
        main.close()
    }

    private fun muteAndAwaitScan() {
        onMain { radio.setMuted(true) }
        await("the muted scan") { radio.state.value.scanMode == ScanMode.MUTED }
        assertTrue("still counts as playing", radio.state.value.playing)
    }

    private fun awaitBackOnAir() =
        await("the station again") { engine.state.value.playing && radio.state.value.scanMode == ScanMode.NONE }

    @Test
    fun unmutingCutsTheScanShort() {
        muteAndAwaitScan()
        val tunes = scripted.calls.count { it.startsWith("tune") }
        onMain { radio.setMuted(false) }
        awaitBackOnAir()
        assertTrue("stopped early", scripted.calls.count { it.startsWith("tune") } - tunes < 10)
        assertEquals("538", radio.state.value.current?.name)
    }

    @Test
    fun aScanThatFinishesWhileMutedGoesBackToTheStation() {
        muteAndAwaitScan()
        awaitBackOnAir()
        Thread.sleep(500)
        assertEquals("not again straight away", ScanMode.NONE, radio.state.value.scanMode)
        assertTrue(radio.state.value.playing)
    }

    @Test
    fun pausingDuringTheScanStaysPaused() {
        muteAndAwaitScan()
        onMain { radio.pause() }
        await("the scan to stop") { engine.state.value.scan == null }
        onMain { radio.setMuted(false) }
        Thread.sleep(500)
        assertTrue(!radio.state.value.playing && !engine.state.value.playing)
    }
}
