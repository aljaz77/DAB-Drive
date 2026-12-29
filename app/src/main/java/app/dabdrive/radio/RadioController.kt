package app.dabdrive.radio

import app.dabdrive.tuner.BandIII
import app.dabdrive.tuner.Channel
import app.dabdrive.tuner.Reception
import app.dabdrive.tuner.Station
import app.dabdrive.tuner.Tuner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ScanMode { NONE, FULL, IDLE }

data class RadioState(
    val stations: List<Station> = emptyList(),
    val favorites: Set<String> = emptySet(),
    val current: Station? = null,
    val playing: Boolean = false,
    val reception: Reception? = null,
    val scanMode: ScanMode = ScanMode.NONE,
    val scanChannel: String? = null,
)

/**
 * Owns the single tuner and decides what it is doing: playing, scanning or nothing.
 * Must be used from one thread (the main thread in the app).
 */
class RadioController(
    private val tuner: Tuner,
    private val store: StationStore,
    private val scope: CoroutineScope,
    private val channels: List<Channel> = BandIII.channels,
    private val idleDelayMs: Long = 10_000,
    private val idleIntervalMs: Long = 5 * 60_000,
) {
    /** The user's chosen station order; set by the app. */
    var order: (RadioState) -> List<Station> = { s -> s.stations.sortedBy { it.name.lowercase() } }

    val tunerDescription: String get() = tuner.description

    private val _state: MutableStateFlow<RadioState>
    val state: StateFlow<RadioState>

    private var job: Job? = null
    private var idleRefresh = false

    init {
        val saved = store.load()
        _state = MutableStateFlow(
            RadioState(
                stations = saved.stations,
                favorites = saved.favorites,
                current = saved.stations.find { it.key == saved.lastKey },
            ),
        )
        state = _state.asStateFlow()
    }

    fun setIdleRefresh(enabled: Boolean) {
        if (idleRefresh == enabled) return
        idleRefresh = enabled
        val s = _state.value
        if (!s.playing && s.scanMode != ScanMode.FULL) goIdle()
    }

    fun play(station: Station? = _state.value.current ?: skipList().firstOrNull()) {
        if (station == null) return
        job?.cancel()
        _state.update {
            it.copy(current = station, playing = true, reception = null, scanMode = ScanMode.NONE, scanChannel = null)
        }
        persist()
        job = scope.launch {
            tuner.play(station).collect { r -> _state.update { it.copy(reception = r) } }
        }
    }

    fun pause() {
        if (!_state.value.playing) return
        goIdle()
    }

    fun togglePlay() = if (_state.value.playing) pause() else play()

    /** Moves [delta] places through [list], wrapping around. */
    fun skip(delta: Int, list: List<Station> = skipList()) {
        if (list.isEmpty()) return
        val current = _state.value.current
        var index = list.indexOfFirst { it.key == current?.key }
        // With nothing chosen the car screen shows the first entry. A station hidden from the
        // list sits before it, so "next" goes to the first entry and "previous" to the last.
        if (current == null || (index < 0 && delta < 0)) index = 0
        play(list[Math.floorMod(index + delta, list.size)])
    }

    /** Favorites when the current station is one of them, otherwise every station. */
    fun skipList(): List<Station> {
        val s = _state.value
        val all = order(s)
        return if (s.current?.key in s.favorites) all.filter { it.key in s.favorites } else all
    }

    fun toggleFavorite(station: Station) {
        _state.update {
            val favorites = if (station.key in it.favorites) it.favorites - station.key else it.favorites + station.key
            it.copy(favorites = favorites)
        }
        persist()
    }

    /** Scans the whole band. Interrupts playback, because there is only one tuner. */
    fun fullScan() {
        job?.cancel()
        _state.update { it.copy(playing = false, reception = null, scanMode = ScanMode.FULL) }
        job = scope.launch {
            channels.forEach { scanOne(it) }
            _state.update { it.copy(scanMode = ScanMode.NONE, scanChannel = null) }
            goIdle()
        }
    }

    fun stopScan() {
        if (_state.value.scanMode != ScanMode.NONE) goIdle()
    }

    private fun goIdle() {
        job?.cancel()
        _state.update { it.copy(playing = false, reception = null, scanMode = ScanMode.NONE, scanChannel = null) }
        if (!idleRefresh) return
        job = scope.launch {
            delay(idleDelayMs)
            while (true) {
                _state.update { it.copy(scanMode = ScanMode.IDLE) }
                channels.forEach { scanOne(it) }
                _state.update { it.copy(scanMode = ScanMode.NONE, scanChannel = null) }
                delay(idleIntervalMs)
            }
        }
    }

    private suspend fun scanOne(channel: Channel) {
        _state.update { it.copy(scanChannel = channel.name) }
        val found = tuner.scan(channel)
        // Nothing heard usually means bad reception (a tunnel, a garage), so keep what we had.
        if (found.isEmpty()) return
        _state.update { s ->
            val merged = s.stations.filterNot { it.channel == channel.name } + found.distinctBy { it.key }
            s.copy(
                stations = merged,
                current = s.current?.let { c -> merged.find { it.key == c.key } ?: c },
            )
        }
        persist()
    }

    private fun persist() {
        val s = _state.value
        store.save(SavedState(s.stations, s.favorites, s.current?.key))
    }
}
