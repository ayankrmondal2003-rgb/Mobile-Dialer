package com.ayan.dialer.domain

import com.ayan.dialer.model.CallDirection
import com.ayan.dialer.model.CallLogEntry
import com.ayan.dialer.model.Contact
import com.ayan.dialer.model.PhoneNumber
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CallerLookupTest {
    private val meera = Contact(6, "Meera Sen", listOf(PhoneNumber("+91 98100 44218", "Mobile"), PhoneNumber("022 2345 6789", "Home")), photoUri = "content://meera")
    private fun call(number: String, name: String? = null) = CallLogEntry(1, number, name, CallDirection.Incoming, 0, 0)

    @Test fun unnamedCallGetsContactNameLabelAndPhoto() {
        val e = CallerLookup.fill(listOf(call("09810044218")), listOf(meera)).single()
        assertEquals("Meera Sen", e.name)
        assertEquals("Mobile", e.label)
        assertEquals("content://meera", e.photoUri)
    }

    @Test fun matchesAnyOfTheContactsNumbers() =
        assertEquals("Home", CallerLookup.fill(listOf(call("02223456789")), listOf(meera)).single().label)

    @Test fun callLogNameIsKept() =
        assertEquals("Mum", CallerLookup.fill(listOf(call("9810044218", "Mum")), listOf(meera)).single().name)

    @Test fun unknownAndPrivateNumbersStayUnnamed() {
        val out = CallerLookup.fill(listOf(call("9999999999"), call("")), listOf(meera))
        assertNull(out[0].name)
        assertNull(out[1].name)
    }
}
