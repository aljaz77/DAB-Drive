package app.dabdrive.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings as AndroidSettings
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.dabdrive.settings.Accent
import app.dabdrive.settings.PanelPosition
import app.dabdrive.settings.SortOrder
import app.dabdrive.settings.StationView
import app.dabdrive.settings.ThemeMode
import app.dabdrive.settings.UiSettings
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    s: UiSettings,
    update: ((UiSettings) -> UiSettings) -> Unit,
    openUsb: () -> Unit,
    back: () -> Unit,
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = back, modifier = Modifier.heightIn(min = 56.dp)) { Text("← Back") }
            Text("Settings", fontSize = 24.sp, fontWeight = FontWeight.Bold)
        }

        Header("Look")
        Choice("Theme", ThemeMode.entries, s.theme, { it.label }) { v -> update { it.copy(theme = v) } }
        Choice("Accent color", Accent.entries, s.accent, { it.label }) { v -> update { it.copy(accent = v) } }
        Range("Text size", s.textScalePercent, 80..160, "%") { v -> update { it.copy(textScalePercent = v) } }
        Range("Corner roundness", s.cornerDp, 0..40, "") { v -> update { it.copy(cornerDp = v) } }

        Header("Layout")
        Choice("Now playing panel", PanelPosition.entries, s.panel, { it.label }) { v -> update { it.copy(panel = v) } }
        Range("Panel size", s.panelSizePercent, 25..65, "%") { v -> update { it.copy(panelSizePercent = v) } }
        Range("Button size", s.buttonSizeDp, 56..120, "") { v -> update { it.copy(buttonSizeDp = v) } }
        Choice("Stations as", StationView.entries, s.view, { it.label }) { v -> update { it.copy(view = v) } }
        Range("Grid tile width", s.tileWidthDp, 120..320, "") { v -> update { it.copy(tileWidthDp = v) } }
        Choice("Sort by", SortOrder.entries, s.sort, { it.label }) { v -> update { it.copy(sort = v) } }
        Toggle("Favorites only", s.favoritesOnly) { v -> update { it.copy(favoritesOnly = v) } }

        Header("Show")
        Toggle("Picture of the playing station", s.showLogo) { v -> update { it.copy(showLogo = v) } }
        Range("Its size", s.pictureSizeDp, 80..480, "") { v -> update { it.copy(pictureSizeDp = v) } }
        Toggle("Pictures in the station list", s.listPictures) { v -> update { it.copy(listPictures = v) } }
        Range("Their size", s.listPictureSizeDp, 40..160, "") { v -> update { it.copy(listPictureSizeDp = v) } }
        Text("A station's picture appears after you have listened to it, if it sends one.", fontSize = 12.sp)
        Toggle("Radio text", s.showRadioText) { v -> update { it.copy(showRadioText = v) } }
        Toggle("Ensemble name", s.showEnsemble) { v -> update { it.copy(showEnsemble = v) } }
        Toggle("Signal strength", s.showSignal) { v -> update { it.copy(showSignal = v) } }
        Toggle("Clock", s.showClock) { v -> update { it.copy(showClock = v) } }

        Header("Behaviour")
        Toggle("Play last station on start", s.autoPlay) { v -> update { it.copy(autoPlay = v) } }
        Toggle("Keep screen on", s.keepScreenOn) { v -> update { it.copy(keepScreenOn = v) } }
        Toggle("Refresh station list while paused", s.refreshWhilePaused) { v -> update { it.copy(refreshWhilePaused = v) } }

        Toggle("Refresh station list while muted", s.refreshWhileMuted) { v -> update { it.copy(refreshWhileMuted = v) } }

        Header("Sound")
        Range("Radio volume", s.radioVolumePercent, 10..200, "%") { v -> update { it.copy(radioVolumePercent = v) } }
        Text("Compared with other apps. The car's volume still turns everything up or down.", fontSize = 12.sp)

        Header("Over other apps")
        Toggle("Show the radio on next / previous", s.overlay) { v -> update { it.copy(overlay = v) } }
        OverlayPermission()
        Range("Stays for", s.overlaySeconds, 2..15, " s") { v -> update { it.copy(overlaySeconds = v) } }
        Range("Screen covered", s.overlaySizePercent, 50..100, "%") { v -> update { it.copy(overlaySizePercent = v) } }

        Header("Hardware")
        Toggle("Demo stations, no stick (restart the app)", s.demoMode) { v -> update { it.copy(demoMode = v) } }
        TextButton(onClick = openUsb) { Text("Show connected USB devices") }
        TextButton(onClick = { update { UiSettings() } }) { Text("Reset all settings") }
        Text(
            "USB drivers and DAB decoding come from DABplay+, © 2026 jvspier, MIT licence.",
            Modifier.padding(top = 16.dp), fontSize = 12.sp,
        )
    }
}

/** Android only draws over other apps once the user has allowed it on a system screen. */
@Composable
private fun OverlayPermission() {
    val context = LocalContext.current
    var allowed by remember { mutableStateOf(AndroidSettings.canDrawOverlays(context)) }
    var failed by remember { mutableStateOf(false) }
    // Looked up again on return from the system screen.
    LifecycleResumeEffect(Unit) {
        allowed = AndroidSettings.canDrawOverlays(context)
        onPauseOrDispose {}
    }
    if (allowed) return
    TextButton(
        onClick = {
            val screen = Intent(AndroidSettings.ACTION_MANAGE_OVERLAY_PERMISSION)
            val own = Uri.fromParts("package", context.packageName, null)
            failed = listOf(Intent(screen).setData(own), screen)
                .none { runCatching { context.startActivity(it) }.isSuccess }
        },
        modifier = Modifier.heightIn(min = 56.dp),
    ) { Text("Needed first: allow display over other apps") }
    if (failed) Text("This system has no screen for that permission.", fontSize = 12.sp)
}

@Composable
private fun Header(text: String) =
    Text(text, Modifier.padding(top = 16.dp, bottom = 4.dp), fontSize = 20.sp, fontWeight = FontWeight.Bold)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> Choice(title: String, options: List<T>, selected: T, label: (T) -> String, pick: (T) -> Unit) {
    Column(Modifier.padding(vertical = 4.dp)) {
        Text(title)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach {
                FilterChip(selected = it == selected, onClick = { pick(it) }, label = { Text(label(it)) }, modifier = Modifier.heightIn(min = 56.dp))
            }
        }
    }
}

@Composable
private fun Range(title: String, value: Int, range: IntRange, unit: String, set: (Int) -> Unit) {
    // Applied when the finger lifts, so the screen does not reflow under it.
    var dragged by remember(value) { mutableFloatStateOf(value.toFloat()) }
    Column(Modifier.padding(vertical = 4.dp)) {
        Text("$title: ${dragged.roundToInt()}$unit")
        Slider(
            value = dragged,
            onValueChange = { dragged = it },
            onValueChangeFinished = { set(dragged.roundToInt()) },
            valueRange = range.first.toFloat()..range.last.toFloat(),
        )
    }
}

@Composable
private fun Toggle(title: String, checked: Boolean, set: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = set)
    }
}
