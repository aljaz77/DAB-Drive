package app.dabdrive

import android.app.Application
import android.media.AudioManager
import android.util.Log
import app.dabdrive.overlay.StationOverlay
import app.dabdrive.radio.PictureStore
import app.dabdrive.radio.PrefsStationStore
import app.dabdrive.radio.Radio
import app.dabdrive.radio.RadioController
import app.dabdrive.radio.UsbRadio
import app.dabdrive.radio.orderStations
import app.dabdrive.settings.SettingsRepository
import app.dabdrive.tuner.DemoTuner
import io.github.jvspier.dabplay.audio.AudioPlayer
import io.github.jvspier.dabplay.data.StationStore
import io.github.jvspier.dabplay.engine.AudioFocus
import io.github.jvspier.dabplay.engine.DabEngine
import io.github.jvspier.dabplay.engine.EngineLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.io.File

private object Logcat : EngineLog {
    override fun i(tag: String, msg: String) { Log.i(tag, msg) }
    override fun w(tag: String, msg: String, t: Throwable?) { Log.w(tag, msg, t) }
    override fun e(tag: String, msg: String, t: Throwable?) { Log.e(tag, msg, t) }
    override fun logcatOnly(tag: String, msg: String) { Log.d(tag, msg) }
}

class DabApp : Application() {
    private val scope = MainScope()

    lateinit var settings: SettingsRepository
        private set
    lateinit var radio: Radio
        private set

    lateinit var pictures: PictureStore
        private set

    lateinit var overlay: StationOverlay
        private set

    /** Null in demo mode. */
    var usb: UsbConnector? = null
        private set

    override fun onCreate() {
        super.onCreate()
        settings = SettingsRepository(getSharedPreferences("settings", MODE_PRIVATE))
        radio = if (settings.settings.value.demoMode) {
            // Demo stations are kept apart so they never mix with real ones.
            RadioController(DemoTuner(), PrefsStationStore(getSharedPreferences("stations_demo", MODE_PRIVATE)), scope)
        } else {
            usbRadio()
        }
        radio.order = { state -> orderStations(state, settings.settings.value.sort, settings.settings.value.favoritesOnly) }
        pictures = PictureStore(File(filesDir, "pictures"))
        overlay = StationOverlay(this, radio, settings, pictures)
        scope.launch(Dispatchers.IO) {
            radio.state.collect { s ->
                val key = s.current?.key
                val slide = s.slide
                if (key != null && slide != null) {
                    runCatching { pictures.save(key, slide) }
                        .onFailure { Log.w("DabApp", "saving a station picture failed", it) }
                }
            }
        }
        scope.launch {
            settings.settings.map { it.refreshWhileMuted }.collect(radio::setMutedRefresh)
        }
        // Polled, because Android has no public broadcast for mute and volume changes.
        val audio = getSystemService(AudioManager::class.java)
        scope.launch {
            while (true) {
                radio.setMuted(
                    audio.isStreamMute(AudioManager.STREAM_MUSIC) || audio.getStreamVolume(AudioManager.STREAM_MUSIC) == 0,
                )
                delay(500)
            }
        }
        scope.launch {
            settings.settings.map { it.refreshWhilePaused }.collect(radio::setIdleRefresh)
        }
    }

    private fun usbRadio(): Radio {
        val store = StationStore(File(filesDir, "stations.json"), onError = { Log.e("DabApp", "saving stations failed", it) })
        val engine = DabEngine(
            store,
            AudioFocus(getSystemService(AudioManager::class.java)),
            newAudio = { AudioPlayer(volume = { settings.settings.value.radioVolumePercent / 100f }) },
            events = Logcat,
            resumeOnStart = { settings.settings.value.autoPlay },
            usbThreadSetup = { android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_AUDIO) },
        )
        val radio = UsbRadio(engine, store, getSharedPreferences("usb_radio", MODE_PRIVATE), scope)
        usb = UsbConnector(this, engine).also { it.start() }
        return radio
    }
}
