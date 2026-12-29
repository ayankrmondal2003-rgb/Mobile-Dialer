package com.ayan.dialer.recorder

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KeepRecordingsTest {
    private val day = 24L * 60 * 60 * 1000
    private val now = 1_800_000_000_000L

    @Test fun foreverKeepsEverything() {
        assertFalse(KeepRecordings.Forever.expired(0, now))
        assertFalse(KeepRecordings.Forever.expired(now - 10_000 * day, now))
    }

    @Test fun olderThanThePeriodIsExpired() {
        assertTrue(KeepRecordings.Days30.expired(now - 31 * day, now))
        assertTrue(KeepRecordings.Days90.expired(now - 91 * day, now))
        assertTrue(KeepRecordings.Year.expired(now - 366 * day, now))
    }

    @Test fun withinThePeriodIsKept() {
        assertFalse(KeepRecordings.Days30.expired(now - 29 * day, now))
        assertFalse(KeepRecordings.Days30.expired(now - 30 * day, now)) // exactly 30 days: still kept
        assertFalse(KeepRecordings.Days90.expired(now - 31 * day, now))
        assertFalse(KeepRecordings.Year.expired(now - 364 * day, now))
    }

    @Test fun aRecordingJustMadeIsNeverExpired() {
        KeepRecordings.entries.forEach { assertFalse(it.expired(now, now)) }
    }

    @Test fun aStartInTheFutureIsKept() {
        KeepRecordings.entries.forEach { assertFalse(it.expired(now + 5 * day, now)) }
    }

    @Test fun storedValuesReadBack() {
        KeepRecordings.entries.forEach { assertEquals(it, KeepRecordings.fromDays(it.days)) }
        assertEquals(KeepRecordings.Forever, KeepRecordings.fromDays(7))
        assertEquals(KeepRecordings.Forever, KeepRecordings.fromDays(-1))
    }
}
