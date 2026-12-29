package com.ayan.dialer.domain

import com.ayan.dialer.model.Contact
import com.ayan.dialer.model.PhoneNumber
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SimPreferenceTest {
    private val meera = Contact(1, "Meera Sen", listOf(PhoneNumber("+91 98100 44218", "Mobile"), PhoneNumber("080 4123 4567", "Work")))
    private val desk = Contact(2, "Help desk", listOf(PhoneNumber("112", "Other")))

    @Test fun matchesAnyOfTheContactsNumbersInAnyFormat() {
        assertEquals(meera, SimPreference.contactFor("09810044218", listOf(desk, meera)))
        assertEquals(meera, SimPreference.contactFor("08041234567", listOf(desk, meera)))
    }

    @Test fun shortNumbersNeverMatch() {
        assertNull(SimPreference.contactFor("112", listOf(desk, meera)))
    }

    @Test fun unknownNumbersDontMatch() {
        assertNull(SimPreference.contactFor("+91 70000 12345", listOf(desk, meera)))
    }
}
