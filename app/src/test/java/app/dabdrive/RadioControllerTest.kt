package app.dabdrive

import app.dabdrive.radio.RadioController
import app.dabdrive.radio.SavedState
import app.dabdrive.radio.ScanMode
import app.dabdrive.radio.StationStore
import app.dabdrive.tuner.BandIII
import app.dabdrive.tuner.Channel
import app.dabdrive.tuner.Reception
import app.dabdrive.tuner.Station
import app.dabdrive.tuner.Tuner
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private class MemoryStore(var saved: SavedState = SavedState()) : StationStore {
    override fun load() = saved
    override fun save(state: SavedState) { saved = state }
}

private class FakeTuner(var found: Map<String, List<Station>>) : Tuner {
    override val description = "fake"
    val scanned = mutableListOf<String>()

    override suspend fun scan(channel: Channel): List<Station> {
        delay(1_000)
        scanned += channel.name
        return found[channel.name].orEmpty()
    }

    override fun play(station: Station): Flow<Reception> = flow { emit(Reception(80, station.name)) }
}

private fun station(name: String, channel: String = "5A") = Station(name.hashCode().toLong(), name, "Ensemble", channel)

@OptIn(ExperimentalCoroutinesApi::class)
class RadioControllerTest {
    private val channels = BandIII.channels.take(3) // 5A, 5B, 5C
    private val a = station("Alpha")
    private val b = station("Bravo")
    private val c = station("Charlie", "5C")

    private fun TestScope.controller(tuner: Tuner, store: StationStore) =
        RadioController(tuner, store, backgroundScope, channels, idleDelayMs = 10_000, idleIntervalMs = 60_000)

    @Test
    fun bandHasAllBlocks() {
        assertEquals(38, BandIII.channels.size)
        assertEquals(BandIII.channels.sortedBy { it.frequencyKhz }, BandIII.channels)
    }

    @Test
    fun fullScanCollectsStationsAndSavesThem() = runTest {
        val store = MemoryStore()
        val radio = controller(FakeTuner(mapOf("5A" to listOf(a, b), "5C" to listOf(c))), store)
        radio.fullScan()
        advanceTimeBy(5_000)
        assertEquals(listOf(a, b, c), radio.state.value.stations)
        assertEquals(listOf(a, b, c), store.saved.stations)
        assertEquals(ScanMode.NONE, radio.state.value.scanMode)
    }

    @Test
    fun emptyChannelDoesNotForgetStations() = runTest {
        val radio = controller(FakeTuner(emptyMap()), MemoryStore(SavedState(listOf(a, c))))
        radio.fullScan()
        advanceTimeBy(5_000)
        assertEquals(listOf(a, c), radio.state.value.stations)
    }

    @Test
    fun neverScansWhilePlaying() = runTest {
        val tuner = FakeTuner(emptyMap())
        val radio = controller(tuner, MemoryStore(SavedState(listOf(a))))
        radio.setIdleRefresh(true)
        radio.play(a)
        advanceTimeBy(600_000)
        assertTrue(tuner.scanned.isEmpty())
        assertTrue(radio.state.value.playing)
    }

    @Test
    fun scansOnceQuietAndStopsWhenPlaybackResumes() = runTest {
        val tuner = FakeTuner(mapOf("5A" to listOf(a, b)))
        val radio = controller(tuner, MemoryStore(SavedState(listOf(a))))
        radio.setIdleRefresh(true)
        radio.play(a)
        radio.pause()
        advanceTimeBy(9_000)
        assertTrue("waits before retuning", tuner.scanned.isEmpty())
        advanceTimeBy(2_500)
        assertEquals(ScanMode.IDLE, radio.state.value.scanMode)
        assertEquals(listOf(a, b), radio.state.value.stations)
        radio.play(a)
        val count = tuner.scanned.size
        advanceTimeBy(600_000)
        assertEquals(count, tuner.scanned.size)
        assertEquals(ScanMode.NONE, radio.state.value.scanMode)
    }

    @Test
    fun turningRefreshOffStopsIt() = runTest {
        val tuner = FakeTuner(emptyMap())
        val radio = controller(tuner, MemoryStore())
        radio.setIdleRefresh(true)
        radio.setIdleRefresh(false)
        advanceTimeBy(600_000)
        assertTrue(tuner.scanned.isEmpty())
    }

    @Test
    fun skipStaysInFavoritesAndWraps() = runTest {
        val store = MemoryStore(SavedState(listOf(a, b, c), favorites = setOf(a.key, c.key)))
        val radio = controller(FakeTuner(emptyMap()), store)
        radio.play(c)
        radio.skip(1)
        runCurrent()
        assertEquals(a, radio.state.value.current)
        radio.toggleFavorite(a)
        assertFalse(a.key in store.saved.favorites)
        radio.skip(1)
        assertEquals(b, radio.state.value.current)
    }
}
