package app.dabdrive

import android.os.Looper
import androidx.media3.common.Player
import app.dabdrive.playback.RadioPlayer
import app.dabdrive.radio.RadioController
import app.dabdrive.radio.RadioState
import app.dabdrive.radio.SavedState
import app.dabdrive.radio.StationStore
import app.dabdrive.radio.findStation
import app.dabdrive.tuner.DemoTuner
import app.dabdrive.tuner.Station
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class PlaybackTest {
    private val stations = listOf("Alpha", "Bravo", "Charlie Rock")
        .mapIndexed { i, n -> Station(i.toLong(), n, "Ensemble", "5C") }

    private fun radio() = RadioController(
        DemoTuner(),
        object : StationStore {
            override fun load() = SavedState(stations)
            override fun save(state: SavedState) {}
        },
        CoroutineScope(SupervisorJob() + Dispatchers.Main),
    )

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    @Test
    fun steeringWheelKeysWorkBeforeAnyStationWasChosenAndWrap() {
        val radio = radio()
        val player = RadioPlayer(radio)
        assertEquals(3, player.mediaItemCount)
        player.seekToPrevious()
        idle()
        player.refresh()
        assertEquals("Charlie Rock", radio.state.value.current?.name)
        player.seekToNext()
        idle()
        assertEquals("Alpha", radio.state.value.current?.name)
    }

    @Test
    fun pausedIsReadyAndQueueEntriesCanBeChosen() {
        val radio = radio()
        val player = RadioPlayer(radio)
        player.seekTo(1, 0)
        idle()
        player.refresh()
        assertEquals("Bravo", radio.state.value.current?.name)
        player.pause()
        idle()
        assertEquals(Player.STATE_READY, player.playbackState)
        assertEquals(false, player.playWhenReady)
        player.release()
    }

    @Test
    fun voiceSearchFindsStations() {
        val state = RadioState(stations)
        assertEquals("Charlie Rock", findStation(state, "", "rock")?.name)
        assertEquals("Alpha", findStation(state, "", "")?.name)
        assertNull(findStation(state, "", "nothing like it"))
    }
}
