package app.dabdrive.settings

import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode(val label: String) { SYSTEM("System"), DARK("Dark"), BLACK("Black"), LIGHT("Light") }

enum class Accent(val label: String, val argb: Long) {
    SKY("Sky", 0xFF4FC3F7), TEAL("Teal", 0xFF26A69A), GREEN("Green", 0xFF66BB6A),
    AMBER("Amber", 0xFFFFCA28), ORANGE("Orange", 0xFFFF7043), RED("Red", 0xFFEF5350),
    PINK("Pink", 0xFFEC407A), PURPLE("Purple", 0xFF7E57C2),
}

enum class StationView(val label: String) { GRID("Grid"), LIST("List") }

enum class PanelPosition(val label: String) {
    LEFT("Left"), RIGHT("Right"), TOP("Top"), BOTTOM("Bottom"), HIDDEN("Hidden")
}

enum class SortOrder(val label: String) { NAME("Name"), ENSEMBLE("Ensemble"), FAVORITES_FIRST("Favorites first") }

data class UiSettings(
    val theme: ThemeMode = ThemeMode.DARK,
    val accent: Accent = Accent.SKY,
    val view: StationView = StationView.GRID,
    val tileWidthDp: Int = 180,
    val panel: PanelPosition = PanelPosition.LEFT,
    val panelSizePercent: Int = 40,
    val textScalePercent: Int = 100,
    val buttonSizeDp: Int = 72,
    val cornerDp: Int = 16,
    val showLogo: Boolean = true,
    val pictureSizeDp: Int = 160,
    val listPictures: Boolean = true,
    val listPictureSizeDp: Int = 56,
    val showRadioText: Boolean = true,
    val showEnsemble: Boolean = true,
    val showSignal: Boolean = true,
    val showClock: Boolean = true,
    val sort: SortOrder = SortOrder.FAVORITES_FIRST,
    val favoritesOnly: Boolean = false,
    val keepScreenOn: Boolean = true,
    val autoPlay: Boolean = true,
    val refreshWhilePaused: Boolean = true,
    val refreshWhileMuted: Boolean = true,
    val demoMode: Boolean = false,
    val radioVolumePercent: Int = 100,
    val overlay: Boolean = true,
    val overlaySeconds: Int = 5,
    val overlaySizePercent: Int = 100,
)

class SettingsRepository(private val prefs: SharedPreferences) {
    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<UiSettings> = _settings.asStateFlow()

    fun update(change: (UiSettings) -> UiSettings) {
        val s = change(_settings.value)
        _settings.value = s
        prefs.edit()
            .putString("theme", s.theme.name)
            .putString("accent", s.accent.name)
            .putString("view", s.view.name)
            .putInt("tileWidth", s.tileWidthDp)
            .putString("panel", s.panel.name)
            .putInt("panelSize", s.panelSizePercent)
            .putInt("textScale", s.textScalePercent)
            .putInt("buttonSize", s.buttonSizeDp)
            .putInt("corner", s.cornerDp)
            .putBoolean("showLogo", s.showLogo)
            .putInt("pictureSize", s.pictureSizeDp)
            .putBoolean("listPictures", s.listPictures)
            .putInt("listPictureSize", s.listPictureSizeDp)
            .putBoolean("showRadioText", s.showRadioText)
            .putBoolean("showEnsemble", s.showEnsemble)
            .putBoolean("showSignal", s.showSignal)
            .putBoolean("showClock", s.showClock)
            .putString("sort", s.sort.name)
            .putBoolean("favoritesOnly", s.favoritesOnly)
            .putBoolean("keepScreenOn", s.keepScreenOn)
            .putBoolean("autoPlay", s.autoPlay)
            .putBoolean("refreshWhilePaused", s.refreshWhilePaused)
            .putBoolean("refreshWhileMuted", s.refreshWhileMuted)
            .putBoolean("demoMode", s.demoMode)
            .putInt("radioVolume", s.radioVolumePercent)
            .putBoolean("overlay", s.overlay)
            .putInt("overlaySeconds", s.overlaySeconds)
            .putInt("overlaySize", s.overlaySizePercent)
            .apply()
    }

    private inline fun <reified E : Enum<E>> enum(key: String, default: E): E =
        enumValues<E>().find { it.name == prefs.getString(key, null) } ?: default

    private fun load(): UiSettings {
        val d = UiSettings()
        return UiSettings(
            theme = enum("theme", d.theme),
            accent = enum("accent", d.accent),
            view = enum("view", d.view),
            tileWidthDp = prefs.getInt("tileWidth", d.tileWidthDp),
            panel = enum("panel", d.panel),
            panelSizePercent = prefs.getInt("panelSize", d.panelSizePercent),
            textScalePercent = prefs.getInt("textScale", d.textScalePercent),
            buttonSizeDp = prefs.getInt("buttonSize", d.buttonSizeDp),
            cornerDp = prefs.getInt("corner", d.cornerDp),
            showLogo = prefs.getBoolean("showLogo", d.showLogo),
            pictureSizeDp = prefs.getInt("pictureSize", d.pictureSizeDp),
            listPictures = prefs.getBoolean("listPictures", d.listPictures),
            listPictureSizeDp = prefs.getInt("listPictureSize", d.listPictureSizeDp),
            showRadioText = prefs.getBoolean("showRadioText", d.showRadioText),
            showEnsemble = prefs.getBoolean("showEnsemble", d.showEnsemble),
            showSignal = prefs.getBoolean("showSignal", d.showSignal),
            showClock = prefs.getBoolean("showClock", d.showClock),
            sort = enum("sort", d.sort),
            favoritesOnly = prefs.getBoolean("favoritesOnly", d.favoritesOnly),
            keepScreenOn = prefs.getBoolean("keepScreenOn", d.keepScreenOn),
            autoPlay = prefs.getBoolean("autoPlay", d.autoPlay),
            refreshWhilePaused = prefs.getBoolean("refreshWhilePaused", d.refreshWhilePaused),
            refreshWhileMuted = prefs.getBoolean("refreshWhileMuted", d.refreshWhileMuted),
            demoMode = prefs.getBoolean("demoMode", d.demoMode),
            radioVolumePercent = prefs.getInt("radioVolume", d.radioVolumePercent),
            overlay = prefs.getBoolean("overlay", d.overlay),
            overlaySeconds = prefs.getInt("overlaySeconds", d.overlaySeconds),
            overlaySizePercent = prefs.getInt("overlaySize", d.overlaySizePercent),
        )
    }
}
