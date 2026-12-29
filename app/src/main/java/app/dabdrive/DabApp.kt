package app.dabdrive

import android.app.Application
import app.dabdrive.radio.PrefsStationStore
import app.dabdrive.radio.RadioController
import app.dabdrive.radio.orderStations
import app.dabdrive.settings.SettingsRepository
import app.dabdrive.tuner.DemoTuner
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class DabApp : Application() {
    private val scope = MainScope()

    lateinit var settings: SettingsRepository
        private set
    lateinit var radio: RadioController
        private set

    override fun onCreate() {
        super.onCreate()
        settings = SettingsRepository(getSharedPreferences("settings", MODE_PRIVATE))
        // Demo stations are kept apart so they never mix with real ones later.
        radio = RadioController(DemoTuner(), PrefsStationStore(getSharedPreferences("stations_demo", MODE_PRIVATE)), scope)
        radio.order = { state -> orderStations(state, settings.settings.value.sort, settings.settings.value.favoritesOnly) }
        scope.launch {
            settings.settings.map { it.refreshWhilePaused }.collect(radio::setIdleRefresh)
        }
    }
}
