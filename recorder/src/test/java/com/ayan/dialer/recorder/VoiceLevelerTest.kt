package com.ayan.dialer.recorder

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceLevelerTest {
    private val rate = 16_000
    private val block = rate / 50 // 20 ms

    private fun tone(amplitude: Double, blocks: Int, start: Int = 0): List<ShortArray> = (0 until blocks).map { b ->
        ShortArray(block) { i -> (amplitude * sin(2 * PI * 440 * (start + b * block + i) / rate)).toInt().toShort() }
    }
    private fun rms(a: ShortArray) = sqrt(a.sumOf { it.toDouble() * it } / a.size)
    private fun peak(a: ShortArray) = a.maxOf { abs(it.toInt()) }

    @Test fun quietVoiceIsRaisedTowardsTheTarget() {
        val l = VoiceLeveler(rate)
        val out = tone(1_000.0, 150).onEach { l.process(it) } // 3 s at about -33 dBFS
        assertTrue("raised: ${rms(out.last())}", rms(out.last()) > 2_500)
    }

    @Test fun riseIsGradual() {
        val l = VoiceLeveler(rate)
        tone(1_000.0, 5).forEach { l.process(it) } // 100 ms
        assertTrue("gain ${l.gain}", l.gain < 1.3)
    }

    @Test fun loudVoiceIsNotRaisedOrClipped() {
        val l = VoiceLeveler(rate)
        val out = tone(30_000.0, 50).onEach { l.process(it) }
        assertEquals(1.0, l.gain, 1e-9)
        assertTrue(out.all { peak(it) <= 31_000 })
    }

    @Test fun quietThenLoudNeverClips() {
        val l = VoiceLeveler(rate)
        tone(1_000.0, 150).forEach { l.process(it) }
        val loud = tone(20_000.0, 10).onEach { l.process(it) }
        assertTrue(loud.all { peak(it) <= 31_000 })
        assertTrue("gain drops at once: ${l.gain}", l.gain < 1.6)
    }

    @Test fun pausesAreNotPumpedUp() {
        val l = VoiceLeveler(rate)
        val hiss = tone(100.0, 150).onEach { l.process(it) }
        assertEquals(1.0, l.gain, 1e-9)
        assertTrue(rms(hiss.last()) < 100)
    }

    @Test fun twoSpeakersEndUpCloser() {
        val l = VoiceLeveler(rate)
        // You at -30 dBFS, then the other person at -16 dBFS, taking turns (2 s each), twice.
        val turns = listOf(1_400.0, 7_000.0, 1_400.0, 7_000.0)
        val levels = turns.mapIndexed { n, a -> tone(a, 100, n * 100 * block).onEach { l.process(it) }.takeLast(25).map(::rms).average() }
        val before = 7_000.0 / 1_400.0
        val after = levels[3] / levels[2]
        assertTrue("ratio $before -> $after", after < before / 2)
    }
}
