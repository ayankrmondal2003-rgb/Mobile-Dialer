package com.ayan.dialer.domain

import com.ayan.dialer.model.CallDirection
import com.ayan.dialer.model.CallLogEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RecordingMatchTest {
    private val minute = 60_000L
    private fun call(id: Long, at: Long, seconds: Long, direction: CallDirection = CallDirection.Outgoing) =
        CallLogEntry(id, "+917000000000", null, direction, at, seconds)

    @Test fun recordingBelongsToTheCallGoingOn() {
        val calls = listOf(call(2, 60 * minute, 300), call(1, 10 * minute, 120))
        assertEquals(2L, RecordingMatch.callFor(61 * minute, calls)?.id)
        assertEquals(1L, RecordingMatch.callFor(11 * minute, calls)?.id)
    }

    @Test fun ringingTimeBeforeTheTalkIsAllowed() {
        // Rang for 40 s, then talked for 60 s; recording started near the end.
        val calls = listOf(call(1, 0, 60, CallDirection.Incoming))
        assertEquals(1L, RecordingMatch.callFor(95_000, calls)?.id)
    }

    @Test fun nameRoundedToTheSecondStillMatches() {
        assertEquals(1L, RecordingMatch.callFor(9_000, listOf(call(1, 10_000, 30)))?.id)
    }

    @Test fun missedCallsDuringACallAreSkipped() {
        val calls = listOf(call(2, 2 * minute, 0, CallDirection.Missed), call(1, 0, 600, CallDirection.Incoming))
        assertEquals(1L, RecordingMatch.callFor(3 * minute, calls)?.id)
    }

    @Test fun noCallMeansNoMatch() {
        assertNull(RecordingMatch.callFor(5 * minute, emptyList()))
        // Long after the only call ended (e.g. a pretend call).
        assertNull(RecordingMatch.callFor(60 * minute, listOf(call(1, 0, 60))))
        // Before any call started.
        assertNull(RecordingMatch.callFor(0, listOf(call(1, 10 * minute, 60))))
    }

    @Test fun recordedCallsCollectsIds() {
        val calls = listOf(call(3, 100 * minute, 60), call(2, 60 * minute, 300), call(1, 10 * minute, 120))
        assertEquals(setOf(1L, 2L), RecordingMatch.recordedCalls(listOf(11 * minute, 61 * minute, 62 * minute, 500 * minute), calls))
    }
}
