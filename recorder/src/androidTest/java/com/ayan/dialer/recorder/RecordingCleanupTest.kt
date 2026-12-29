package com.ayan.dialer.recorder

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.time.ZoneId
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * "Keep recordings" deletes only recordings older than the period, and never other files.
 * Throwaway files in the test app's own storage, never a real recording.
 */
@RunWith(AndroidJUnit4::class)
class RecordingCleanupTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val folder = File(context.filesDir, "recordings").apply { mkdirs() }
    private val recorder = CallRecorder(context)
    private val day = 24L * 60 * 60 * 1000
    private val now = System.currentTimeMillis()

    private fun recordingFrom(daysAgo: Int) = File(folder, RecordingNames.fileName(now - daysAgo * day, ZoneId.systemDefault(), CallRecorder.SOURCE)).apply { writeBytes(byteArrayOf(1)) }

    @After fun cleanUp() {
        folder.listFiles()?.forEach { it.delete() }
        recorder.keepRecordings = KeepRecordings.Forever
    }

    @Test fun foreverDeletesNothing() {
        val old = recordingFrom(400)
        recorder.keepRecordings = KeepRecordings.Forever
        assertEquals(0, recorder.deleteExpired(now))
        assertTrue(old.exists())
    }

    @Test fun deletesOnlyOlderRecordings() {
        val old = recordingFrom(45)
        val recent = recordingFrom(10)
        val today = recordingFrom(0)
        val other = File(folder, "notes.txt").apply { writeBytes(byteArrayOf(1)) }
        recorder.keepRecordings = KeepRecordings.Days30
        assertEquals(listOf(old), recorder.expired(KeepRecordings.Days30, now))

        val before = recorder.changes.value
        assertEquals(1, recorder.deleteExpired(now))
        assertFalse(old.exists())
        assertTrue(recent.exists() && today.exists() && other.exists())
        assertEquals(before + 1, recorder.changes.value) // lists reload
        assertEquals(0, recorder.deleteExpired(now))
    }

    @Test fun theChoiceIsSaved() {
        recorder.keepRecordings = KeepRecordings.Days90
        assertEquals(KeepRecordings.Days90, CallRecorder(context).keepRecordings)
    }
}
