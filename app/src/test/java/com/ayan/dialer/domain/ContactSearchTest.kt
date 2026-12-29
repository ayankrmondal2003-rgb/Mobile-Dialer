package com.ayan.dialer.domain

import com.ayan.dialer.model.Contact
import com.ayan.dialer.model.PhoneNumber
import org.junit.Assert.assertEquals
import org.junit.Test

class ContactSearchTest {
    private fun c(id: Long, name: String, number: String) = Contact(id, name, listOf(PhoneNumber(number, "Mobile")))
    private val people = listOf(c(1, "Meera Sen", "+919810044218"), c(2, "Arjun Rao", "+919810044203"), c(3, "Zoë Fernandes", "+919812300000"))

    private fun names(q: String) = ContactSearch.filter(people, q).map { it.name }

    @Test fun emptyQueryShowsEveryone() = assertEquals(3, ContactSearch.filter(people, "  ").size)
    @Test fun matchesTheStartOfAnyWord() = assertEquals(listOf("Meera Sen"), names("sen"))
    @Test fun everyWordMustMatch() = assertEquals(listOf("Meera Sen"), names("me se"))
    @Test fun middleOfAWordDoesNotMatch() = assertEquals(emptyList<String>(), names("era"))
    @Test fun accentsAreIgnored() = assertEquals(listOf("Zoë Fernandes"), names("zoe"))
    @Test fun threeOrMoreDigitsSearchNumbers() = assertEquals(listOf("Arjun Rao"), names("44203"))
    @Test fun twoDigitsAreNotANumberSearch() = assertEquals(emptyList<String>(), names("98"))
}
