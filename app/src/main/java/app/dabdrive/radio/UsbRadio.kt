package app.dabdrive.radio

import android.content.SharedPreferences
import app.dabdrive.tuner.Reception
import app.dabdrive.tuner.Station
import io.github.jvspier.dabplay.data.ServiceKey
import io.github.jvspier.dabplay.engine.DabEngine
import io.github.jvspier.dabplay.engine.EngineState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import io.github.jvspier.dabplay.core.Reception as SignalState
import io.github.jvspier.dabplay.data.Station as EngineStation
import io.github.jvspier.dabplay.data.StationStore as EngineStore

private fun EngineStation.toUi() =
    Station(key.sid, label.trim(), ensemble.label.trim(), ensemble.channel, key.toString())

/**
 * The USB stick. The engine works on its own thread, so a chosen station or a pause is shown
 * here at once and held until the engine reports it; the car screen relies on that.
 */
class UsbRadio(
    private val engine: DabEngine,
    private val store: EngineStore,
    private val prefs: SharedPreferences,
    private val scope: CoroutineScope,
    private val idleDelayMs: Long = 10_000,
    private val mutedIntervalMs: Long = 5 * 60_000,
    private val clock: () -> Long = { System.nanoTime() / 1_000_000 },
) : Radio {
    override val tunerDescription = "USB DAB+ stick"
    override var order: (RadioState) -> List<Station> = { s -> s.stations.sortedBy { it.name.lowercase() } }

    private val favorites = MutableStateFlow(prefs.getStringSet("favorites", emptySet())!!.toSet())
    private val idleRefresh = MutableStateFlow(false)
    private var chosen: Station? = null
    private var pausing = false
    private var idleScan = false

    private val muted = MutableStateFlow(false)
    private val mutedRefresh = MutableStateFlow(false)
    /** The station to go back to while a scan borrows the receiver from a muted radio. */
    private var resume: Station? = null
    private var resumeSent = false
    private var resumeScanSeen = false
    private var lastMutedScan: Long? = null

    private val _state = MutableStateFlow(map(engine.state.value))
    override val state: StateFlow<RadioState> = _state.asStateFlow()

    init {
        scope.launch {
            combine(muted, mutedRefresh, engine.state) { muted, enabled, e ->
                muted && enabled && e.dongle && e.playing && e.scan == null
            }.distinctUntilChanged().collectLatest { quiet ->
                if (!quiet) return@collectLatest
                delay(idleDelayMs)
                val last = lastMutedScan
                // People mute often; a scan every time would be pointless.
                if (resume == null && (last == null || clock() - last >= mutedIntervalMs)) startMutedScan()
            }
        }
        scope.launch {
            combine(engine.state, store.state, favorites) { e, _, _ -> e }.collect { publish(it) }
        }
        scope.launch {
            // One refresh per pause: repeating it in a garage would age every station out of the list.
            var refreshed = false
            combine(engine.state, idleRefresh) { e, enabled ->
                val playing = e.playing || e.tuning
                Triple(playing, enabled && e.dongle && !playing, e.scan != null)
            }.distinctUntilChanged().collectLatest { (playing, quiet, scanning) ->
                if (playing) refreshed = false
                // A scan that just ran (the first one, or by hand) counts as this pause's refresh.
                if (scanning) refreshed = true
                if (quiet && !scanning && !refreshed) {
                    delay(idleDelayMs)
                    refreshed = true
                    idleScan = true
                    engine.scan()
                }
            }
        }
    }

    private fun startMutedScan() {
        resume = _state.value.current ?: return
        resumeSent = false
        resumeScanSeen = false
        lastMutedScan = clock()
        engine.scan()
        _state.value = map(engine.state.value)
    }

    /** Ends a muted scan (the engine stops scanning for a play command) and goes back to the station. */
    private fun resumeNow() {
        val station = resume ?: return
        if (resumeSent) return
        val key = store.state.value.stations.firstOrNull { it.key.toString() == station.key }?.key
        if (key == null) {
            resume = null
            return
        }
        resumeSent = true
        engine.play(key)
    }

    private fun publish(e: EngineState) {
        if (!e.dongle) {
            chosen = null
            pausing = false
            resume = null
        }
        if (resume != null) {
            when {
                e.scan != null -> resumeScanSeen = true
                !resumeSent && resumeScanSeen -> resumeNow() // finished while still muted
                resumeSent && (e.playing || e.tuning || e.problem != null) -> resume = null
            }
        }
        if (chosen?.key == e.current?.key?.toString()) chosen = null
        if (!e.playing && !e.tuning) pausing = false
        if (e.scan == null && e.playing) idleScan = false
        _state.value = map(e)
    }

    private fun map(e: EngineState): RadioState {
        val pending = chosen
        val borrowed = resume != null
        val playing = borrowed || pending != null || (!pausing && (e.playing || e.tuning))
        val scanning = e.scan != null
        val text = when {
            borrowed -> "Updating the station list"
            pending != null || e.tuning -> null
            e.problem != null -> e.problem
            e.reception == SignalState.LOST -> "No signal"
            else -> e.nowPlaying?.display.orEmpty()
        }
        return RadioState(
            stations = store.state.value.stations.map { it.toUi() },
            favorites = favorites.value,
            current = pending ?: e.current?.toUi(),
            playing = playing,
            reception = if (playing && text != null) Reception(e.signalBars * 25, text) else null,
            slide = if (pending == null) e.slide else null,
            status = when {
                e.unsupportedDongle -> "This USB device is not supported"
                e.notResponding -> "Stick not responding, reconnecting…"
                !e.dongle -> "Connect the DAB stick"
                else -> e.problem
            },
            scanMode = when {
                !scanning -> ScanMode.NONE
                borrowed -> ScanMode.MUTED
                idleScan -> ScanMode.IDLE
                else -> ScanMode.FULL
            },
            scanChannel = e.scan?.channel,
        )
    }

    override fun play(station: Station?) {
        val wanted = station ?: return
        val key = store.state.value.stations.firstOrNull { it.key.toString() == wanted.key }?.key ?: return
        if (!engine.state.value.dongle) return
        resume = null
        pausing = false
        chosen = wanted
        _state.update { it.copy(current = wanted, playing = true, reception = null, slide = null) }
        engine.play(key)
    }

    override fun pause() {
        resume = null
        chosen = null
        pausing = true
        _state.update { it.copy(playing = false, reception = null) }
        engine.pause()
    }

    override fun toggleFavorite(station: Station) {
        val now = favorites.value
        favorites.value = if (station.key in now) now - station.key else now + station.key
        prefs.edit().putStringSet("favorites", favorites.value).apply()
        _state.update { it.copy(favorites = favorites.value) }
    }

    override fun fullScan() {
        resume = null
        idleScan = false
        engine.scan()
    }

    // The engine ends a band scan when a pause is queued.
    override fun stopScan() {
        if (resume != null) resumeNow() else engine.pause()
    }

    override fun setMuted(muted: Boolean) {
        this.muted.value = muted
        if (!muted) resumeNow()
    }

    override fun setMutedRefresh(enabled: Boolean) {
        mutedRefresh.value = enabled
    }

    override fun setIdleRefresh(enabled: Boolean) {
        idleRefresh.value = enabled
    }
}
