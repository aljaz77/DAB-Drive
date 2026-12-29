package app.dabdrive.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import app.dabdrive.radio.PictureStore
import app.dabdrive.radio.Radio
import app.dabdrive.settings.SettingsRepository

enum class Screen { RADIO, SETTINGS, USB }

@Composable
fun DabDriveApp(radio: Radio, repository: SettingsRepository, pictureStore: PictureStore) {
    val pictures by pictureStore.pictures.collectAsState()
    val settings by repository.settings.collectAsState()
    val state by radio.state.collectAsState()
    var screen by rememberSaveable { mutableStateOf(Screen.RADIO) }

    DabTheme(settings) {
        Surface(Modifier.fillMaxSize()) {
            Surface(Modifier.safeDrawingPadding()) {
                BackHandler(screen != Screen.RADIO) { screen = Screen.RADIO }
                when (screen) {
                    Screen.RADIO -> RadioScreen(
                        state, settings, radio.tunerDescription,
                        remember(radio) { RadioActions(
                            play = radio::play,
                            togglePlay = radio::togglePlay,
                            skip = radio::skip,
                            toggleFavorite = radio::toggleFavorite,
                            fullScan = radio::fullScan,
                            stopScan = radio::stopScan,
                            openSettings = { screen = Screen.SETTINGS },
                        ) },
                        pictures,
                    )
                    Screen.SETTINGS -> SettingsScreen(
                        settings,
                        update = repository::update,
                        openUsb = { screen = Screen.USB },
                        back = { screen = Screen.RADIO },
                    )
                    Screen.USB -> UsbScreen(back = { screen = Screen.SETTINGS })
                }
            }
        }
    }
}
