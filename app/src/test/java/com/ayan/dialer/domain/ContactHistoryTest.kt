package com.ayan.dialer.domain

import com.ayan.dialer.model.CallDirection
import com.ayan.dialer.model.CallLogEntry
import com.ayan.dialer.model.Contact
import com.ayan.dialer.model.PhoneNumber
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ContactHistoryTest {
    private val meera = Contact(6, "Meera Sen", listOf(PhoneNumber("+91 98100 44218", "Mobile"), PhoneNumber("022 2345 6789", "Home")))
    private fun call(id: Long, number: String, at: Long) = CallLogEntry(id, number, null, CallDirection.Incoming, at, 0)

    @Test fun matchesAnyNumberWhateverItsFormat() {
        val calls = listOf(call(1, "09810044218", 10), call(2, "02223456789", 20), call(3, "9999999999", 30))
        assertEquals(listOf(2L, 1L), ContactHistory.callsFor(meera, calls).map { it.id })
    }

    @Test fun newestFirstAndLimited() {
        val calls = (1L..8L).map { call(it, "9810044218", it * 100) }
        assertEquals(listOf(8L, 7L, 6L), ContactHistory.callsFor(meera, calls, limit = 3).map { it.id })
    }

    @Test fun privateNumbersNeverMatch() {
        val noNumber = Contact(1, "Nobody", listOf(PhoneNumber("", "Mobile")))
        assertTrue(ContactHistory.callsFor(noNumber, listOf(call(1, "", 1))).isEmpty())
    }

    @Test fun numberDetailsMatchTheNumberInAnyFormat() {
        val calls = listOf(call(1, "09810044218", 10), call(2, "", 20), call(3, "+91 98100 44218", 30), call(4, "121", 40))
        assertEquals(listOf(3L, 1L), ContactHistory.callsForNumber("9810044218", calls).map { it.id })
    }

    @Test fun numbersWithoutDigitsOnlyMatchThemselves() {
        val calls = listOf(call(1, "VK-AIRTEL", 10), call(2, "", 20), call(3, "JIO", 30))
        assertEquals(listOf(1L), ContactHistory.callsForNumber("vk-airtel", calls).map { it.id })
        assertTrue(ContactHistory.callsForNumber("", calls).isEmpty())
    }
}
