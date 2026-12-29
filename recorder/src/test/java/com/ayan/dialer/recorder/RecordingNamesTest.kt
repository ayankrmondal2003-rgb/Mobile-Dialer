package com.ayan.dialer.recorder

import java.time.LocalDateTime
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RecordingNamesTest {
    private val at = LocalDateTime.of(2026, 12, 28, 10, 15, 3)
    private val millis = at.toInstant(ZoneOffset.UTC).toEpochMilli()

    @Test fun namesHoldOnlyTimeAndInput() {
        assertEquals("call_2026-12-28_10-15-03_vr.m4a", RecordingNames.fileName(millis, ZoneOffset.UTC, RecordingSource.VoiceRecognition))
    }

    @Test fun namesReadBack() {
        RecordingSource.entries.forEach { source ->
            val name = RecordingNames.fileName(millis, ZoneOffset.UTC, source)
            assertEquals(at to source, RecordingNames.parse(name))
        }
    }

    @Test fun otherFilesAreIgnored() {
        assertNull(RecordingNames.parse("call_2026-12-28_10-15-03_xx.m4a"))
        assertNull(RecordingNames.parse("+919810044218.m4a"))
        assertNull(RecordingNames.parse("call_2026-12-28_10-15-03_vr.m4a.tmp"))
    }

    @Test fun everyInputHasItsOwnKey() {
        assertEquals(RecordingSource.entries.size, RecordingSource.entries.map { it.key }.toSet().size)
        RecordingSource.entries.forEach { assertEquals(it, RecordingSource.fromKey(it.key)) }
    }
}
