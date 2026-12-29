package app.dabdrive.radio

import android.content.SharedPreferences
import app.dabdrive.tuner.Station
import org.json.JSONArray
import org.json.JSONObject

data class SavedState(
    val stations: List<Station> = emptyList(),
    val favorites: Set<String> = emptySet(),
    val lastKey: String? = null,
)

interface StationStore {
    fun load(): SavedState
    fun save(state: SavedState)
}

class PrefsStationStore(private val prefs: SharedPreferences) : StationStore {
    override fun load(): SavedState {
        val array = JSONArray(prefs.getString("stations", "[]"))
        val stations = (0 until array.length()).map {
            val o = array.getJSONObject(it)
            Station(o.getLong("id"), o.getString("name"), o.getString("ensemble"), o.getString("channel"))
        }
        return SavedState(
            stations,
            prefs.getStringSet("favorites", emptySet())!!.toSet(),
            prefs.getString("last", null),
        )
    }

    override fun save(state: SavedState) {
        val array = JSONArray()
        state.stations.forEach {
            array.put(
                JSONObject().put("id", it.serviceId).put("name", it.name)
                    .put("ensemble", it.ensemble).put("channel", it.channel),
            )
        }
        prefs.edit()
            .putString("stations", array.toString())
            .putStringSet("favorites", state.favorites)
            .putString("last", state.lastKey)
            .apply()
    }
}
