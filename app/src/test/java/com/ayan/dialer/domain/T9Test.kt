package com.ayan.dialer.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class T9Test {
    private data class P(val name: String, val number: String)

    private val people = listOf(
        P("Meera Sen", "+91 98100 44218"),
        P("Arjun Rao", "+91 98100 44203"),
        P("Aditi Mehta", "+91 98100 44201"),
        P("Isha Banerjee", "+91 98100 44204"),
        P("Kabir Shah", "+91 98100 44205"),
        P("Zoë D'Souza", "+91 90000 11111"),
        P("অমিত রায়", "+91 99999 22222"),
    )

    private fun kinds(q: String) = T9.search(q, people, { it.name }, { it.number }).map { it.item.name to it.kind }

    @Test fun wordsBecomeDigits() {
        assertEquals(listOf("63372", "736"), T9.wordsToDigits("Meera Sen"))
        assertEquals(listOf("963", "3", "76892"), T9.wordsToDigits("Zoë D'Souza"))
    }

    @Test fun firstWordPrefixRanksFirst() {
        // 6337 = "meer"
        assertEquals(listOf("Meera Sen" to T9.Kind.NameStart), kinds("6337"))
    }

    @Test fun laterWordPrefixMatches() {
        // 736 = "sen"; 634 = "meh(ta)"
        assertEquals(listOf("Meera Sen" to T9.Kind.WordStart), kinds("736"))
        assertEquals(T9.Kind.WordStart, T9.matchKind("634", "Aditi Mehta", ""))
    }

    @Test fun wholeNameWithoutSpaceMatches() {
        // "meerasen" typed through: 63372736
        assertEquals(T9.Kind.NameStart, T9.matchKind("63372736", "Meera Sen", ""))
    }

    @Test fun initialsMatchFromTwoDigits() {
        // K S = 5 7
        assertEquals(T9.Kind.Initials, T9.matchKind("57", "Kabir Shah", ""))
        assertEquals(T9.Kind.Initials, T9.matchKind("627", "Meera Arjun Sen", ""))
    }

    @Test fun accentsAreIgnored() {
        assertEquals(T9.Kind.NameStart, T9.matchKind("96", "Zoë D'Souza", ""))
        assertEquals(T9.Kind.WordStart, T9.matchKind("768", "Zoë D'Souza", ""))
    }

    @Test fun numberContainsQuery() {
        assertEquals(listOf("Meera Sen" to T9.Kind.Number), kinds("44218"))
    }

    @Test fun nonLatinNameFoundByNumberOnly() {
        assertEquals(listOf("অমিত রায়" to T9.Kind.Number), kinds("22222"))
    }

    @Test fun nameMatchesRankAboveNumberMatches() {
        // 2758 = "arju": a name match, and inside no number.
        val result = kinds("2758")
        assertEquals("Arjun Rao", result.first().first)
        assertEquals(T9.Kind.NameStart, result.first().second)
    }

    @Test fun emptyOrNonDigitQueryMatchesNothing() {
        assertEquals(emptyList<Any>(), kinds(""))
        assertNull(T9.matchKind("6*", "Meera Sen", "+91 98100 44218"))
    }

    @Test fun sortedByKindThenName() {
        // "2" = A…: Aditi and Arjun start with it (name), "Isha Banerjee" has a word starting with B.
        val result = kinds("2")
        assertEquals(listOf("Aditi Mehta", "Arjun Rao", "Isha Banerjee"), result.map { it.first })
    }
}
