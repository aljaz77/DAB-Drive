package io.github.jvspier.dabplay.audio

import kotlin.math.abs
import kotlin.math.sign
import kotlin.math.tanh

private const val KNEE = 0.8f

/** One sample made [gain] times louder; peaks bend towards full scale instead of being cut off. */
fun boosted(sample: Short, gain: Float): Short {
    val x = sample / 32768f * gain
    val y = if (abs(x) <= KNEE) x else sign(x) * (KNEE + (1 - KNEE) * tanh((abs(x) - KNEE) / (1 - KNEE)))
    return (y * 32767f).toInt().toShort()
}

internal fun boost(samples: ShortArray, count: Int, gain: Float) {
    if (gain <= 1f) return
    for (i in 0 until count) samples[i] = boosted(samples[i], gain)
}

/** The same for 16-bit little-endian PCM in bytes. */
internal fun boost(pcm: ByteArray, count: Int, gain: Float) {
    if (gain <= 1f) return
    for (i in 0 until count - 1 step 2) {
        val s = ((pcm[i].toInt() and 0xff) or (pcm[i + 1].toInt() shl 8)).toShort()
        val b = boosted(s, gain).toInt()
        pcm[i] = b.toByte()
        pcm[i + 1] = (b shr 8).toByte()
    }
}
