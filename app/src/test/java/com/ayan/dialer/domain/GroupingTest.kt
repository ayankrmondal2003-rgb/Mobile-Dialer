package com.ayan.dialer.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class GroupingTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private fun t(y: Int, m: Int, d: Int, h: Int, min: Int = 0) =
        LocalDateTime.of(y, m, d, h, min).atZone(zone).toInstant().toEpochMilli()

    private val now = t(2026, 12, 28, 18, 30)

    @Test fun todayYesterdayAndOlder() {
        assertEquals(Grouping.Day.Today, Grouping.dayOf(t(2026, 12, 28, 0, 1), now, zone))
        assertEquals(Grouping.Day.Yesterday, Grouping.dayOf(t(2026, 12, 27, 23, 59), now, zone))
        assertEquals(Grouping.Day.Date(LocalDate.of(2026, 12, 26)), Grouping.dayOf(t(2026, 12, 26, 12), now, zone))
    }

    @Test fun midnightBoundaryUsesLocalZone() {
        // 23:30 IST on the 27th is 18:00 UTC: still "yesterday" in India.
        assertEquals(Grouping.Day.Yesterday, Grouping.dayOf(t(2026, 12, 27, 23, 30), now, zone))
    }

    @Test fun byDayKeepsOrderAndSplitsOnChange() {
        val times = listOf(t(2026, 12, 28, 9), t(2026, 12, 28, 8), t(2026, 12, 27, 18), t(2026, 12, 20, 10))
        val groups = Grouping.byDay(times, now, zone) { it }
        assertEquals(
            listOf(Grouping.Day.Today, Grouping.Day.Yesterday, Grouping.Day.Date(LocalDate.of(2026, 12, 20))),
            groups.map { it.first },
        )
        assertEquals(listOf(2, 1, 1), groups.map { it.second.size })
    }

    @Test fun indexLetters() {
        assertEquals('A', Grouping.indexLetter("aditi"))
        assertEquals('E', Grouping.indexLetter("Élan"))
        assertEquals('#', Grouping.indexLetter("9 Taxi"))
        assertEquals('#', Grouping.indexLetter("অমিত"))
        assertEquals('#', Grouping.indexLetter("   "))
    }

    @Test fun byLetterSortsAToZThenHash() {
        val groups = Grouping.byLetter(listOf("meera", "Aditi", "123", "arjun", "Kabir")) { it }
        assertEquals(listOf('A', 'K', 'M', '#'), groups.map { it.first })
        assertEquals(listOf("Aditi", "arjun"), groups.first().second)
    }
}
