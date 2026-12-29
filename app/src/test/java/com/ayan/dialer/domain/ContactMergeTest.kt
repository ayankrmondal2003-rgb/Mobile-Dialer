package com.ayan.dialer.domain

import com.ayan.dialer.domain.ContactMerge.Row
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ContactMergeTest {
    private fun row(id: Long, name: String?, number: String?, label: String = "Mobile", default: Boolean = false, photo: String? = null, starred: Boolean = false) =
        Row(id, name, number, label, photo, starred, default)

    @Test fun oneContactPerPersonWithAllNumbers() {
        val people = ContactMerge.merge(listOf(row(1, "Meera Sen", "+919810044218"), row(1, "Meera Sen", "02223456789", "Home")))
        assertEquals(1, people.size)
        assertEquals(listOf("+919810044218", "02223456789"), people[0].numbers.map { it.number })
    }

    @Test fun defaultNumberComesFirst() {
        val c = ContactMerge.merge(listOf(row(1, "Kabir", "111 222 3333", "Work"), row(1, "Kabir", "9810044205", default = true))).single()
        assertEquals("9810044205", c.number)
        assertEquals("Mobile", c.label)
    }

    @Test fun sameNumberSavedTwiceShowsOnce() {
        val c = ContactMerge.merge(listOf(row(1, "Isha", "+91 98100 44204"), row(1, "Isha", "09810044204"))).single()
        assertEquals(1, c.numbers.size)
    }

    @Test fun rowsWithoutNumbersAreDropped() {
        assertTrue(ContactMerge.merge(listOf(row(1, "No number", null), row(2, "Blank", "  "))).isEmpty())
    }

    @Test fun nameFallsBackToNumberAndPhotoAndStarCarryOver() {
        val c = ContactMerge.merge(listOf(row(5, null, "9810044218"), row(5, "", "9810044219", photo = "content://p", starred = true))).single()
        assertEquals("9810044218", c.name)
        assertEquals("content://p", c.photoUri)
        assertTrue(c.starred)
    }
}
