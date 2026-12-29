package com.ayan.dialer.recorder

import kotlin.math.abs
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Evens out the two voices of a call recording. The microphone recording has both people in one
 * track, usually at different levels; they mostly take turns, so raising whatever is quiet and
 * holding back what is loud brings them close together.
 *
 * Works on 16-bit mono PCM in blocks (any size; 20 ms is typical): it measures each block's
 * loudness (RMS), moves the gain towards [targetRms] (up slowly, at most [riseDbPerSecond]; down
 * at once), never above [maxGain], and leaves the gain alone in pauses (below [gateRms]) so silence
 * and line hiss aren't pumped up. A block is never made louder than [peakLimit] (no clipping).
 * The gain glides across each block, so it never clicks.
 */
class VoiceLeveler(
    private val sampleRate: Int,
    private val targetRms: Double = 3_300.0, // about -20 dBFS
    private val maxGain: Double = 6.0, // +15.6 dB at most
    private val gateRms: Double = 220.0, // about -43 dBFS: quieter than this is a pause
    riseDbPerSecond: Double = 18.0,
    private val peakLimit: Double = 31_000.0,
) {
    private val risePerSecond = 10.0.pow(riseDbPerSecond / 20.0)

    /** The gain now (1.0 = unchanged). */
    var gain: Double = 1.0
        private set

    /** Levels the first [count] samples of [pcm] in place. */
    fun process(pcm: ShortArray, count: Int = pcm.size) {
        if (count <= 0) return
        var sum = 0.0
        var peak = 0
        for (i in 0 until count) {
            val v = pcm[i].toInt()
            sum += v.toDouble() * v
            peak = maxOf(peak, abs(v))
        }
        val rms = sqrt(sum / count)
        var next = gain
        if (rms >= gateRms) {
            val wanted = (targetRms / rms).coerceIn(1.0, maxGain)
            next = if (wanted < gain) wanted else min(wanted, gain * risePerSecond.pow(count.toDouble() / sampleRate))
        }
        // Never louder than the limit, whatever the level says.
        if (peak > 0) next = min(next, maxOf(1.0, peakLimit / peak))
        val start = if (peak > 0) min(gain, maxOf(1.0, peakLimit / peak)) else gain
        for (i in 0 until count) {
            val g = start + (next - start) * (i + 1) / count
            pcm[i] = (pcm[i] * g).coerceIn(-32_768.0, 32_767.0).toInt().toShort()
        }
        gain = next
    }
}
