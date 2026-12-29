package com.ayan.dialer.domain

import java.text.Normalizer
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Section headings for lists. */
object Grouping {
    sealed interface Day {
        data object Today : Day
        data object Yesterday : Day
        data class Date(val date: LocalDate) : Day
    }

    fun dayOf(timestampMillis: Long, now: Long, zone: ZoneId): Day {
        val date = Instant.ofEpochMilli(timestampMillis).atZone(zone).toLocalDate()
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        return when (date) {
            today -> Day.Today
            today.minusDays(1) -> Day.Yesterday
            else -> Day.Date(date)
        }
    }

    /** Groups items (already newest first) into consecutive days. */
    fun <T> byDay(items: List<T>, now: Long, zone: ZoneId, time: (T) -> Long): List<Pair<Day, List<T>>> {
        val out = mutableListOf<Pair<Day, MutableList<T>>>()
        for (item in items) {
            val day = dayOf(time(item), now, zone)
            if (out.lastOrNull()?.first == day) out.last().second += item else out += day to mutableListOf(item)
        }
        return out
    }

    /** "Aditi" → 'A', "élan" → 'E', "9 Taxi" or "অমিত" → '#'. */
    fun indexLetter(name: String): Char {
        val first = Normalizer.normalize(name.trim(), Normalizer.Form.NFD)
            .firstOrNull { !Character.getType(it).let { t -> t == Character.NON_SPACING_MARK.toInt() } }
            ?: return '#'
        val upper = first.uppercaseChar()
        return if (upper in 'A'..'Z') upper else '#'
    }

    /** Groups contacts by index letter, A–Z then '#', each group sorted by name. */
    fun <T> byLetter(items: List<T>, name: (T) -> String): List<Pair<Char, List<T>>> =
        items.groupBy { indexLetter(name(it)) }
            .toSortedMap(compareBy<Char> { if (it == '#') 1 else 0 }.thenBy { it })
            .map { (letter, group) -> letter to group.sortedBy { name(it).lowercase() } }
}
