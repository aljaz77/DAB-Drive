package app.dabdrive

import android.content.Context
import android.os.Looper
import androidx.media3.common.util.UnstableApi
import app.dabdrive.overlay.StationOverlay
import app.dabdrive.playback.RadioPlayer
import app.dabdrive.radio.PictureStore
import app.dabdrive.radio.RadioController
import app.dabdrive.radio.SavedState
import app.dabdrive.radio.StationStore
import app.dabdrive.settings.SettingsRepository
import app.dabdrive.tuner.DemoTuner
import app.dabdrive.tuner.Station
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSettings
import java.io.File
import java.time.Duration

@UnstableApi
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class StationOverlayTest {
    private val context = RuntimeEnvironment.getApplication()
    private val stations = listOf("Alpha", "Bravo").mapIndexed { i, n -> Station(i.toLong(), n, "Ensemble", "5C") }
    private val radio = RadioController(
        DemoTuner(),
        object : StationStore {
            override fun load() = SavedState(stations)
            override fun save(state: SavedState) {}
        },
        CoroutineScope(SupervisorJob() + Dispatchers.Main),
    )
    private val overlay = StationOverlay(
        context, radio,
        SettingsRepository(context.getSharedPreferences("o", Context.MODE_PRIVATE)),
        PictureStore(File(context.filesDir, "p")),
    )

    private fun pass(seconds: Long) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(seconds))

    @Test
    fun appearsOnNextAndLeavesByItself() {
        ShadowSettings.setCanDrawOverlays(true)
        RadioPlayer(radio) { overlay.stationStepped() }.seekToNext()
        pass(1)
        assertTrue(overlay.showing)
        pass(5)
        assertFalse(overlay.showing)
    }

    @Test
    fun staysAwayWhileTheAppIsOnScreenOrWithoutPermission() {
        ShadowSettings.setCanDrawOverlays(false)
        overlay.stationStepped()
        assertFalse(overlay.showing)
        ShadowSettings.setCanDrawOverlays(true)
        overlay.appVisible = true
        overlay.stationStepped()
        assertFalse(overlay.showing)
        overlay.appVisible = false
        overlay.stationStepped()
        assertTrue(overlay.showing)
        overlay.appVisible = true
        assertFalse(overlay.showing)
    }
}
