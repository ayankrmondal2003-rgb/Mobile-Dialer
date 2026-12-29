package com.ayan.dialer.recorder

import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import kotlin.math.PI
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Encodes a made-up tone (no microphone) and checks the .m4a plays back with the right length. */
@RunWith(AndroidJUnit4::class)
class AacFileWriterTest {
    private val dir = InstrumentationRegistry.getInstrumentation().targetContext.cacheDir

    @Test fun threeSecondsOfLeveledToneBecomeAPlayableFile() {
        val rate = 44_100
        val file = File(dir, "tone.m4a").apply { delete() }
        val writer = AacFileWriter(file, rate, 96_000)
        val leveler = VoiceLeveler(rate)
        val block = ShortArray(rate / 50)
        var t = 0
        repeat(150) { // 3 s in 20 ms blocks, quiet so the leveller works
            for (i in block.indices) block[i] = (1_500 * sin(2 * PI * 440 * t++ / rate)).toInt().toShort()
            leveler.process(block)
            writer.write(block, block.size)
        }
        assertTrue(writer.finish())
        assertTrue(leveler.gain > 1.5)

        val ms = MediaMetadataRetriever().use { it.setDataSource(file.path); it.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)!!.toLong() }
        assertEquals(3_000.0, ms.toDouble(), 150.0)
        val format = MediaExtractor().run {
            setDataSource(file.path)
            getTrackFormat(0).also { release() }
        }
        assertEquals(MediaFormat.MIMETYPE_AUDIO_AAC, format.getString(MediaFormat.KEY_MIME))
        assertEquals(1, format.getInteger(MediaFormat.KEY_CHANNEL_COUNT))
        file.delete()
    }

    @Test fun nothingWrittenMeansNoFile() {
        val file = File(dir, "empty.m4a").apply { delete() }
        assertFalse(AacFileWriter(file, 44_100, 96_000).finish())
        file.delete()
    }
}
