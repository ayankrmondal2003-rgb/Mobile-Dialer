package com.ayan.dialer.domain

import java.text.Normalizer

/**
 * T9 search: digits typed on the dialpad match contact names and numbers.
 *
 * A name matches when the digits are the start of any word ("63" → "Meera *Se*n"), the start of
 * the whole name without spaces ("6337" → "Meer…"), or the start of its initials ("67" → "M S").
 * A number matches when its digits contain the query. Accents are ignored ("é" counts as "e").
 * Names in scripts without Latin letters can still be found by number.
 */
object T9 {
    enum class Kind { NameStart, WordStart, Initials, Number }

    data class Match<T>(val item: T, val kind: Kind)

    private val keyFor: Map<Char, Char> = buildMap {
        listOf("2" to "abc", "3" to "def", "4" to "ghi", "5" to "jkl", "6" to "mno", "7" to "pqrs", "8" to "tuv", "9" to "wxyz")
            .forEach { (digit, letters) -> letters.forEach { put(it, digit[0]) } }
    }

    /** "Meera Sen" → "63372 736"-style digits, one entry per word; letters without a key are dropped. */
    fun wordsToDigits(name: String): List<String> =
        normalize(name).split(Regex("[^a-z0-9]+")).filter { it.isNotEmpty() }.map { word ->
            word.mapNotNull { c -> if (c.isDigit()) c else keyFor[c] }.joinToString("")
        }.filter { it.isNotEmpty() }

    fun digitsOnly(number: String): String = number.filter { it.isDigit() }

    /** The best way [name] / [number] matches [query], or null. [query] may contain only 0–9. */
    fun matchKind(query: String, name: String, number: String): Kind? {
        if (query.isEmpty() || query.any { !it.isDigit() }) return null
        val words = wordsToDigits(name)
        if (words.isNotEmpty()) {
            if (words.joinToString("").startsWith(query)) return Kind.NameStart
            if (words.drop(1).any { it.startsWith(query) }) return Kind.WordStart
            val initials = words.joinToString("") { it.take(1) }
            if (query.length >= 2 && initials.startsWith(query)) return Kind.Initials
        }
        if (query.length >= 2 && digitsOnly(number).contains(query)) return Kind.Number
        return null
    }

    /** Matches sorted best first, then by name. */
    fun <T> search(query: String, items: List<T>, name: (T) -> String, number: (T) -> String): List<Match<T>> =
        items.mapNotNull { item -> matchKind(query, name(item), number(item))?.let { Match(item, it) } }
            .sortedWith(compareBy<Match<T>> { it.kind.ordinal }.thenBy { name(it.item).lowercase() })

    private fun normalize(s: String): String =
        Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").lowercase()
}
