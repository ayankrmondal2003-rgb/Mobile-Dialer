package com.ayan.dialer.domain

import com.ayan.dialer.model.CallDirection
import com.ayan.dialer.model.CallLogEntry

/**
 * Which call a recording was made during, found by time alone: recordings store only when they
 * started, never a number, and the call log says which call was going on then.
 */
object RecordingMatch {
    /** Recording files are named to the second, so the start may be up to this early. */
    private const val EARLY_MILLIS = 5_000L
    /** The call log's time is when the call started ringing or dialling; the talk time comes after. */
    private const val RING_MILLIS = 120_000L

    /**
     * The answered call that was going on at [startMillis]: of the calls that had started by then,
     * the latest one, if it had not ended long before. Null when there is none (call log off, the
     * call deleted from it, or a pretend call).
     */
    fun callFor(startMillis: Long, calls: List<CallLogEntry>): CallLogEntry? =
        calls.asSequence()
            .filter { it.direction == CallDirection.Incoming || it.direction == CallDirection.Outgoing }
            .filter { it.durationSeconds > 0 && it.timestampMillis <= startMillis + EARLY_MILLIS }
            .maxByOrNull { it.timestampMillis }
            ?.takeIf { startMillis <= it.timestampMillis + it.durationSeconds * 1_000 + RING_MILLIS }

    /** The ids of the calls that have at least one of the recordings started at [starts]. */
    fun recordedCalls(starts: List<Long>, calls: List<CallLogEntry>): Set<Long> =
        starts.mapNotNullTo(HashSet()) { callFor(it, calls)?.id }
}
