package com.ayan.dialer.recorder

import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The share sheet gets one readable recording through [RecordingFileProvider], named by time only.
 * Uses a throwaway file in the test app's own storage, never a real recording.
 */
@RunWith(AndroidJUnit4::class)
class RecordingShareTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val file = File(File(context.filesDir, "recordings").apply { mkdirs() }, "call_2026-01-02_03-04-05_vr.m4a")

    @After fun cleanUp() {
        file.delete()
    }

    @Test fun sharesTheFileReadOnly() {
        val bytes = byteArrayOf(1, 2, 3, 4, 5)
        file.writeBytes(bytes)
        val chooser = CallRecorder(context).shareIntent(CallRecorder.Recording(file, 0, 0), "Share")
        assertEquals(Intent.ACTION_CHOOSER, chooser.action)
        val send = chooser.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)!!
        assertEquals(Intent.ACTION_SEND, send.action)
        assertEquals("audio/mp4", send.type)
        assertTrue(send.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
        assertEquals(0, send.flags and Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        val uri = send.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)!!
        assertEquals("content", uri.scheme)
        assertEquals(context.packageName + ".recordings", uri.authority)
        assertEquals(uri, send.clipData!!.getItemAt(0).uri)

        assertArrayEquals(bytes, context.contentResolver.openInputStream(uri)!!.use { it.readBytes() })
        val name = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)!!.use {
            assertTrue(it.moveToFirst()); it.getString(0)
        }
        assertEquals(file.name, name)
        assertNotNull(context.contentResolver.getType(uri))
    }

    @Test(expected = IllegalArgumentException::class)
    fun refusesFilesOutsideRecordings() {
        val other = File(context.filesDir, "other.m4a")
        CallRecorder(context).shareIntent(CallRecorder.Recording(other, 0, 0), "Share")
    }
}
