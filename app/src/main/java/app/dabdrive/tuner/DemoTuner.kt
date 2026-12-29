package app.dabdrive.tuner

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/** Made-up stations so the app can be used without hardware. Produces no audio. */
class DemoTuner(
    private val lockDelayMs: Long = 600,
    private val emptyDelayMs: Long = 80,
) : Tuner {
    override val description = "Demo (made-up stations, no sound)"

    private val ensembles = mapOf(
        "5C" to ("Demo National" to listOf("North FM", "Pulse", "Classic Drive", "News 24", "Retro Gold")),
        "8B" to ("Demo Regional" to listOf("Valley Radio", "Coast Hits", "Jazz Corner")),
        "11A" to ("Demo City" to listOf("Metro Beats", "Rock Road", "Kids Club", "Night Talk")),
    )

    override suspend fun scan(channel: Channel): List<Station> {
        val (ensemble, names) = ensembles[channel.name] ?: run {
            delay(emptyDelayMs)
            return emptyList()
        }
        delay(lockDelayMs)
        return names.mapIndexed { i, name ->
            Station(channel.frequencyKhz * 10L + i, name, ensemble, channel.name)
        }
    }

    override fun play(station: Station): Flow<Reception> = flow {
        delay(lockDelayMs)
        val texts = listOf(
            "You are listening to ${station.name}",
            "Demo Artist - Demo Song",
            "Traffic: all roads clear",
        )
        var i = 0
        while (true) {
            emit(Reception(70 + (i * 7) % 30, texts[i % texts.size]))
            i++
            delay(8_000)
        }
    }
}
