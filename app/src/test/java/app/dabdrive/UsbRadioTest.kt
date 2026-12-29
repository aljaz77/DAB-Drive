package app.dabdrive

import android.content.Context
import android.os.Looper
import app.dabdrive.radio.UsbRadio
import io.github.jvspier.dabplay.data.ServiceKey
import io.github.jvspier.dabplay.data.StationStore
import io.github.jvspier.dabplay.data.StoredEnsemble
import io.github.jvspier.dabplay.data.StoredService
import io.github.jvspier.dabplay.engine.AudioOut
import io.github.jvspier.dabplay.engine.DabEngine
import io.github.jvspier.dabplay.engine.EngineLog
import io.github.jvspier.dabplay.engine.Focus
import io.github.jvspier.dabplay.engine.FocusChange
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class UsbRadioTest {
    @Test
    fun storedStationsShowWithoutAStickAndCanBeFavorites() {
        val context = RuntimeEnvironment.getApplication()
        val store = StationStore(File(context.filesDir, "stations.json"))
        val service = StoredService(ServiceKey(0xE0, 0x1234), "Radio One ", 1, 96, 63)
        store.applyScan(listOf(StoredEnsemble(1, "5C", 178352, "Mux", 0, 0, listOf(service))), setOf("5C"))
        val focus = object : Focus {
            override fun request(onChange: (FocusChange) -> Unit) = true
            override fun abandon() {}
        }
        val log = object : EngineLog {
            override fun i(tag: String, msg: String) {}
            override fun w(tag: String, msg: String, t: Throwable?) {}
            override fun e(tag: String, msg: String, t: Throwable?) {}
            override fun logcatOnly(tag: String, msg: String) {}
        }
        val engine = DabEngine(store, focus, { error("no audio without a stick") as AudioOut }, log)
        val radio = UsbRadio(engine, store, context.getSharedPreferences("t", Context.MODE_PRIVATE), CoroutineScope(SupervisorJob() + Dispatchers.Main))
        shadowOf(Looper.getMainLooper()).idle()

        val station = radio.state.value.stations.single()
        assertEquals("Radio One", station.name)
        assertEquals("E0.1234", station.key)
        assertEquals("Connect the DAB stick", radio.state.value.status)
        radio.play(station)
        assertFalse("nothing can play without a stick", radio.state.value.playing)
        radio.toggleFavorite(station)
        assertEquals(setOf(station.key), radio.state.value.favorites)
    }
}
