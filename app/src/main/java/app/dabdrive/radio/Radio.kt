package app.dabdrive.radio

import app.dabdrive.tuner.Station
import kotlinx.coroutines.flow.StateFlow

/** What the screen and the media service drive: the USB stick, or the demo. */
interface Radio {
    val state: StateFlow<RadioState>

    /** The user's chosen station order; set by the app. */
    var order: (RadioState) -> List<Station>

    val tunerDescription: String

    fun play(station: Station? = state.value.current ?: skipList().firstOrNull())
    fun pause()
    fun togglePlay() = if (state.value.playing) pause() else play()
    fun toggleFavorite(station: Station)
    fun fullScan()
    fun stopScan()
    fun setIdleRefresh(enabled: Boolean)

    /** Whether the car's sound is muted right now. */
    fun setMuted(muted: Boolean) {}
    fun setMutedRefresh(enabled: Boolean) {}

    /** Favorites when the current station is one of them, otherwise every station. */
    fun skipList(): List<Station> {
        val s = state.value
        val all = order(s)
        return if (s.current?.key in s.favorites) all.filter { it.key in s.favorites } else all
    }

    /** Moves [delta] places through the list, wrapping around. */
    fun skip(delta: Int) {
        val list = skipList()
        if (list.isEmpty()) return
        val current = state.value.current
        var index = list.indexOfFirst { it.key == current?.key }
        // With nothing chosen the car screen shows the first entry. A station hidden from the
        // list sits before it, so "next" goes to the first entry and "previous" to the last.
        if (current == null || (index < 0 && delta < 0)) index = 0
        play(list[Math.floorMod(index + delta, list.size)])
    }
}
