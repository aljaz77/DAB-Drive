package app.dabdrive

import androidx.compose.material3.Surface
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import app.dabdrive.radio.RadioState
import app.dabdrive.settings.Accent
import app.dabdrive.settings.PanelPosition
import app.dabdrive.settings.StationView
import app.dabdrive.settings.ThemeMode
import app.dabdrive.settings.UiSettings
import app.dabdrive.tuner.Reception
import app.dabdrive.tuner.Station
import app.dabdrive.ui.DabTheme
import app.dabdrive.ui.RadioActions
import app.dabdrive.ui.RadioScreen
import app.dabdrive.ui.SettingsScreen
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w1024dp-h600dp-land-mdpi", application = android.app.Application::class)
class ScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val stations = listOf("North FM", "Pulse", "Classic Drive", "News 24", "Retro Gold", "Valley Radio", "Jazz Corner")
        .mapIndexed { i, n -> Station(i.toLong(), n, "Demo National", "5C") }
    private val state = RadioState(
        stations = stations,
        favorites = setOf(stations[0].key, stations[2].key),
        current = stations[2],
        playing = true,
        reception = Reception(84, "Demo Artist - Demo Song"),
    )

    private fun shoot(name: String, settings: UiSettings) {
        compose.setContent {
            DabTheme(settings) { Surface { RadioScreen(state, settings, "Demo", RadioActions()) } }
        }
        compose.onRoot().captureRoboImage("build/screenshots/$name.png")
    }

    @Test
    fun defaultLayout() = shoot("default", UiSettings(showClock = false))

    @Test
    fun customLayout() = shoot(
        "custom",
        UiSettings(
            theme = ThemeMode.LIGHT, accent = Accent.ORANGE, view = StationView.LIST,
            panel = PanelPosition.RIGHT, cornerDp = 4, textScalePercent = 115, showClock = false,
        ),
    )

    @Test
    fun bottomPanelBigButtons() = shoot(
        "bottom",
        UiSettings(panel = PanelPosition.BOTTOM, panelSizePercent = 25, buttonSizeDp = 120, showClock = false),
    )

    @Test
    fun narrowPanelBigButtons() = shoot(
        "narrow",
        UiSettings(panelSizePercent = 25, buttonSizeDp = 120, showClock = false),
    )

    @Test
    fun hiddenPanel() = shoot("hidden", UiSettings(panel = PanelPosition.HIDDEN, showClock = false))

    @Test
    fun bigPictures() {
        val slide = java.io.ByteArrayOutputStream().also { out ->
            val bitmap = android.graphics.Bitmap.createBitmap(320, 240, android.graphics.Bitmap.Config.ARGB_8888)
            bitmap.eraseColor(android.graphics.Color.rgb(200, 60, 60))
            bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out)
        }.toByteArray()
        val settings = UiSettings(panelSizePercent = 50, pictureSizeDp = 400, listPictureSizeDp = 80, showClock = false)
        compose.setContent {
            DabTheme(settings) {
                Surface { RadioScreen(state, settings, "Demo", RadioActions(), mapOf(stations[2].key to slide, stations[0].key to slide)) }
            }
        }
        compose.onRoot().captureRoboImage("build/screenshots/pictures.png")
    }

    @Test
    fun settingsScreen() {
        compose.setContent {
            DabTheme(UiSettings()) { Surface { SettingsScreen(UiSettings(), {}, {}, {}) } }
        }
        compose.onRoot().captureRoboImage("build/screenshots/settings.png")
    }
}
