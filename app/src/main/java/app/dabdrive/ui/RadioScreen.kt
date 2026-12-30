package app.dabdrive.ui

import android.graphics.BitmapFactory
import android.text.format.DateFormat
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.dabdrive.R
import app.dabdrive.radio.orderStations
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Icon
import androidx.compose.runtime.remember
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import app.dabdrive.radio.RadioState
import app.dabdrive.radio.ScanMode
import app.dabdrive.settings.PanelPosition
import app.dabdrive.settings.StationView
import app.dabdrive.settings.UiSettings
import app.dabdrive.tuner.Station
import kotlinx.coroutines.delay
import java.util.Date
import kotlin.math.abs

class RadioActions(
    val play: (Station) -> Unit = {},
    val togglePlay: () -> Unit = {},
    val skip: (Int) -> Unit = {},
    val toggleFavorite: (Station) -> Unit = {},
    val fullScan: () -> Unit = {},
    val stopScan: () -> Unit = {},
    val openSettings: () -> Unit = {},
)

@Composable
fun RadioScreen(
    state: RadioState,
    settings: UiSettings,
    tunerDescription: String,
    actions: RadioActions,
    pictures: Map<String, ByteArray> = emptyMap(),
    /** Keeps the current station scrolled into view. */
    followCurrent: Boolean = false,
) {
    // What the station is sending now, or else the last picture it sent.
    val current = state.slide ?: state.current?.let { pictures[it.key] }
    Column(Modifier.fillMaxSize()) {
        TopBar(state, settings, tunerDescription, actions)
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val share = settings.panelSizePercent / 100f
            val panelWidth = maxWidth * share
            val panelHeight = maxOf(maxHeight * share, 160.dp)
            val side = Modifier.width(panelWidth).fillMaxHeight()
            val band = Modifier.height(panelHeight).fillMaxWidth()
            when (settings.panel) {
                PanelPosition.LEFT -> Row {
                    NowPlaying(state, settings, actions, side, current)
                    Stations(state, settings, actions, pictures, followCurrent, Modifier.weight(1f).fillMaxHeight())
                }
                PanelPosition.RIGHT -> Row {
                    Stations(state, settings, actions, pictures, followCurrent, Modifier.weight(1f).fillMaxHeight())
                    NowPlaying(state, settings, actions, side, current)
                }
                PanelPosition.TOP -> Column {
                    NowPlayingBar(state, settings, actions, band, current, compact = false)
                    Stations(state, settings, actions, pictures, followCurrent, Modifier.weight(1f).fillMaxWidth())
                }
                PanelPosition.BOTTOM -> Column {
                    Stations(state, settings, actions, pictures, followCurrent, Modifier.weight(1f).fillMaxWidth())
                    NowPlayingBar(state, settings, actions, band, current, compact = false)
                }
                PanelPosition.HIDDEN -> Column {
                    Stations(state, settings, actions, pictures, followCurrent, Modifier.weight(1f).fillMaxWidth())
                    NowPlayingBar(state, settings, actions, Modifier.height(88.dp).fillMaxWidth(), current, compact = true)
                }
            }
        }
    }
}

@Composable
private fun TopBar(state: RadioState, settings: UiSettings, tunerDescription: String, actions: RadioActions) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        val status = when (state.scanMode) {
            ScanMode.FULL -> "Scanning ${state.scanChannel.orEmpty()}…"
            ScanMode.IDLE -> "Refreshing list while paused (${state.scanChannel.orEmpty()})"
            ScanMode.MUTED -> "Refreshing list while muted (${state.scanChannel.orEmpty()})"
            ScanMode.NONE -> state.status ?: tunerDescription
        }
        Text(status, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 14.sp)
        if (settings.showClock) Clock()
        TextButton(
            onClick = if (state.scanMode == ScanMode.FULL) actions.stopScan else actions.fullScan,
            modifier = Modifier.heightIn(min = 56.dp),
        ) {
            Text(if (state.scanMode == ScanMode.FULL) "Stop scan" else "Scan")
        }
        Spacer(Modifier.width(32.dp))
        TextButton(onClick = actions.openSettings, modifier = Modifier.heightIn(min = 56.dp)) { Text("Settings") }
    }
}

@Composable
private fun Clock() {
    val context = LocalContext.current
    val time by produceState("") {
        while (true) {
            value = DateFormat.getTimeFormat(context).format(Date())
            delay(1_000)
        }
    }
    Text(time, Modifier.padding(horizontal = 8.dp), fontSize = 18.sp, fontWeight = FontWeight.Bold)
}

@Composable
private fun Logo(station: Station, settings: UiSettings, size: Int) {
    // A stable colour per station until real DAB logos are supported.
    val color = Color.hsv((abs(station.name.hashCode()) % 360).toFloat(), 0.55f, 0.65f)
    val initials = station.name.split(' ').filter { it.isNotEmpty() }.take(2).joinToString("") { it.take(1) }
    Box(
        Modifier.size(size.dp).clip(RoundedCornerShape(settings.cornerDp.dp)).background(color),
        contentAlignment = Alignment.Center,
    ) {
        Text(initials.uppercase(), color = Color.White, fontWeight = FontWeight.Bold, fontSize = (size / 3).sp)
    }
}

/** The station's picture, if there is one; otherwise its initials. Never wider or taller than [size]. */
@Composable
private fun Artwork(station: Station, bytes: ByteArray?, settings: UiSettings, size: Dp) {
    val picture = remember(bytes) { bytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() } }
    if (picture == null) {
        Logo(station, settings, size.value.toInt())
    } else {
        // Station pictures are usually wider than tall, so the box follows the picture's shape.
        val ratio = picture.width.toFloat() / picture.height
        val width = if (ratio >= 1f) size else size * ratio
        Image(
            picture, "Station picture",
            Modifier.size(width, width / ratio).clip(RoundedCornerShape(settings.cornerDp.dp)),
            contentScale = ContentScale.Fit,
        )
    }
}

@Composable
private fun NowPlaying(
    state: RadioState,
    settings: UiSettings,
    actions: RadioActions,
    modifier: Modifier,
    picture: ByteArray?,
) {
    BoxWithConstraints(modifier) {
        val pictureWidth = minOf(settings.pictureSizeDp.dp, maxWidth - 24.dp)
        // Never let the three buttons outgrow the panel.
        val button = minOf(settings.buttonSizeDp.dp, (maxWidth - 48.dp) / 3, maxHeight - 16.dp)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Controls come first so they stay reachable when the panel is small.
            Controls(state, settings, actions, button)
            Spacer(Modifier.height(12.dp))
            StationInfo(state, settings, TextAlign.Center, Alignment.CenterHorizontally)
            val station = state.current ?: return@Column
            // Above the picture, so that a big picture never pushes it off the screen.
            FavoriteButton(station, state, actions)
            if (settings.showLogo) Artwork(station, picture, settings, pictureWidth)
        }
    }
}

/** The wide form of the panel, for the top or bottom of the screen and as the bar when the panel is hidden. */
@Composable
private fun NowPlayingBar(
    state: RadioState,
    settings: UiSettings,
    actions: RadioActions,
    modifier: Modifier,
    picture: ByteArray?,
    compact: Boolean,
) {
    BoxWithConstraints(modifier) {
        val button = minOf(settings.buttonSizeDp.dp, maxWidth / 8, if (compact) 120.dp else maxHeight - 16.dp)
        val logo = minOf(settings.pictureSizeDp.dp, maxHeight - 16.dp, maxWidth / 4)
        Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Controls(state, settings, actions, button)
            Spacer(Modifier.width(16.dp))
            val station = state.current
            if (!compact && settings.showLogo && station != null) {
                Artwork(station, picture, settings, logo)
                Spacer(Modifier.width(16.dp))
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                StationInfo(state, settings, TextAlign.Start, Alignment.Start, compact)
            }
            if (station != null) FavoriteButton(station, state, actions)
        }
    }
}

@Composable
private fun Controls(state: RadioState, settings: UiSettings, actions: RadioActions, button: Dp) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Control(R.drawable.ic_previous, "Previous station", settings, button) { actions.skip(-1) }
        Control(
            if (state.playing) R.drawable.ic_pause else R.drawable.ic_play,
            if (state.playing) "Pause" else "Play",
            settings, button, actions.togglePlay,
        )
        Control(R.drawable.ic_next, "Next station", settings, button) { actions.skip(1) }
    }
}

@Composable
private fun StationInfo(
    state: RadioState,
    settings: UiSettings,
    align: TextAlign,
    horizontal: Alignment.Horizontal,
    compact: Boolean = false,
) {
    val station = state.current
    Column(horizontalAlignment = horizontal) {
        if (station == null) {
            Text("No station selected", textAlign = align)
            return@Column
        }
        val nameSize = if (compact) 22.sp else 30.sp
        Text(station.name, fontSize = nameSize, lineHeight = nameSize * 1.2f, fontWeight = FontWeight.Bold, textAlign = align)
        if (!compact) {
            if (settings.showEnsemble) Text("${station.ensemble} · ${station.channel}", fontSize = 14.sp)
            if (settings.showSignal) {
                state.reception?.let { Text("Signal ${it.signalPercent}%", fontSize = 14.sp) }
            }
        }
        if (settings.showRadioText) {
            val text = if (state.playing) state.reception?.radioText ?: "Tuning…" else "Paused"
            Text(
                text, fontSize = if (compact) 14.sp else 18.sp, textAlign = align,
                maxLines = if (compact) 1 else Int.MAX_VALUE, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun FavoriteButton(station: Station, state: RadioState, actions: RadioActions) {
    TextButton(onClick = { actions.toggleFavorite(station) }, modifier = Modifier.heightIn(min = 64.dp)) {
        Text(if (station.key in state.favorites) "★ Favorite" else "☆ Add to favorites", fontSize = 18.sp)
    }
}

@Composable
private fun Control(icon: Int, label: String, settings: UiSettings, size: Dp, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.size(size),
        shape = RoundedCornerShape(settings.cornerDp.dp),
        contentPadding = PaddingValues(0.dp),
    ) {
        Icon(painterResource(icon), label, Modifier.size(size / 2))
    }
}

@Composable
private fun Stations(
    state: RadioState,
    settings: UiSettings,
    actions: RadioActions,
    pictures: Map<String, ByteArray>,
    followCurrent: Boolean,
    modifier: Modifier,
) {
    val stations = remember(state.stations, state.favorites, settings.sort, settings.favoritesOnly) {
        orderStations(state, settings.sort, settings.favoritesOnly)
    }
    if (stations.isEmpty()) {
        Box(modifier.padding(24.dp), contentAlignment = Alignment.Center) {
            Text(
                if (state.stations.isEmpty()) "No stations yet. Press Scan."
                else "No favorites yet. Turn off \"Favorites only\" in Settings.",
                textAlign = TextAlign.Center,
            )
        }
        return
    }
    val grid = rememberLazyGridState()
    val list = rememberLazyListState()
    if (followCurrent) {
        val index = stations.indexOfFirst { it.key == state.current?.key }
        LaunchedEffect(index, settings.view) {
            if (index < 0) return@LaunchedEffect
            if (settings.view == StationView.GRID) grid.scrollToItem(index) else list.scrollToItem(index)
        }
    }
    val spacing = Arrangement.spacedBy(8.dp)
    val padding = PaddingValues(8.dp)
    when (settings.view) {
        StationView.GRID -> LazyVerticalGrid(
            GridCells.Adaptive(settings.tileWidthDp.dp), modifier, state = grid,
            contentPadding = padding, verticalArrangement = spacing, horizontalArrangement = spacing,
        ) {
            items(stations, key = { it.key }) { StationItem(it, state, settings, actions, pictures[it.key]) }
        }
        StationView.LIST -> LazyColumn(modifier, state = list, contentPadding = padding, verticalArrangement = spacing) {
            items(stations, key = { it.key }) { StationItem(it, state, settings, actions, pictures[it.key]) }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StationItem(
    station: Station,
    state: RadioState,
    settings: UiSettings,
    actions: RadioActions,
    picture: ByteArray?,
) {
    val selected = station.key == state.current?.key
    Surface(
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(settings.cornerDp.dp),
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(settings.cornerDp.dp)).combinedClickable(
            onClick = { actions.play(station) },
            onLongClick = { actions.toggleFavorite(station) },
            onLongClickLabel = "Toggle favorite",
        ),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (settings.listPictures) {
                Artwork(station, picture, settings, settings.listPictureSizeDp.dp)
                Spacer(Modifier.width(12.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(station.name, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (settings.showEnsemble) {
                    Text(station.ensemble, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (station.key in state.favorites) Text("★", color = MaterialTheme.colorScheme.primary, fontSize = 18.sp)
        }
    }
}
