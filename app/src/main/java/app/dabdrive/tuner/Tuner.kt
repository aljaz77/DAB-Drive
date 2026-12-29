package app.dabdrive.tuner

import kotlinx.coroutines.flow.Flow

/** One DAB Band III frequency block. */
data class Channel(val name: String, val frequencyKhz: Int)

object BandIII {
    val channels: List<Channel> = listOf(
        "5A" to 174928, "5B" to 176640, "5C" to 178352, "5D" to 180064,
        "6A" to 181936, "6B" to 183648, "6C" to 185360, "6D" to 187072,
        "7A" to 188928, "7B" to 190640, "7C" to 192352, "7D" to 194064,
        "8A" to 195936, "8B" to 197648, "8C" to 199360, "8D" to 201072,
        "9A" to 202928, "9B" to 204640, "9C" to 206352, "9D" to 208064,
        "10A" to 209936, "10B" to 211648, "10C" to 213360, "10D" to 215072,
        "11A" to 216928, "11B" to 218640, "11C" to 220352, "11D" to 222064,
        "12A" to 223936, "12B" to 225648, "12C" to 227360, "12D" to 229072,
        "13A" to 230784, "13B" to 232496, "13C" to 234208, "13D" to 235776,
        "13E" to 237488, "13F" to 239200,
    ).map { Channel(it.first, it.second) }
}

data class Station(
    val serviceId: Long,
    val name: String,
    val ensemble: String,
    val channel: String,
) {
    /** A service can be on several ensembles, so the channel is part of the identity. */
    val key: String get() = "$channel:$serviceId"
}

data class Reception(val signalPercent: Int, val radioText: String)

/**
 * Everything the app needs from a receiver. A receiver has ONE front end:
 * calling [scan] takes it away from whatever [play] was receiving.
 */
interface Tuner {
    val description: String

    /** Tunes [channel] and lists its stations; empty if nothing is received there. */
    suspend fun scan(channel: Channel): List<Station>

    /** Plays [station] until the collector is cancelled. */
    fun play(station: Station): Flow<Reception>
}
