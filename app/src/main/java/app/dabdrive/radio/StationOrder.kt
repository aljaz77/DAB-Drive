package app.dabdrive.radio

import app.dabdrive.settings.SortOrder
import app.dabdrive.tuner.Station

/** The stations in the order the user chose; used on screen, for next/previous and in Android Auto. */
fun orderStations(state: RadioState, sort: SortOrder, favoritesOnly: Boolean): List<Station> {
    val byName = compareBy<Station> { it.name.lowercase() }
    val order = when (sort) {
        SortOrder.NAME -> byName
        SortOrder.ENSEMBLE -> compareBy<Station> { it.ensemble.lowercase() }.then(byName)
        SortOrder.FAVORITES_FIRST -> compareBy<Station> { it.key !in state.favorites }.then(byName)
    }
    return state.stations
        .filter { !favoritesOnly || it.key in state.favorites }
        .sortedWith(order)
}

/** A chosen list entry by [id], or a spoken request ("play Pulse") by [query]. */
fun findStation(state: RadioState, id: String, query: String?): Station? {
    state.stations.find { it.key == id }?.let { return it }
    if (query == null) return null
    val wanted = query.trim()
    if (wanted.isEmpty()) return state.current ?: state.stations.firstOrNull()
    return state.stations.find { it.name.equals(wanted, ignoreCase = true) }
        ?: state.stations.find { it.name.contains(wanted, ignoreCase = true) }
}
