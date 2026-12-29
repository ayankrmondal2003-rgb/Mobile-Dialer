package com.ayan.dialer.domain

import com.ayan.dialer.model.Contact
import com.ayan.dialer.model.PhoneNumber
import org.junit.Assert.assertEquals
import org.junit.Test

class NameOrderTest {
    private fun person(id: Long, name: String, last: String?) = Contact(id, name, listOf(PhoneNumber("1", "Mobile")), nameLastFirst = last)
    private val people = listOf(person(1, "Meera Sen", "Sen, Meera"), person(2, "Zoya Ali", "Ali, Zoya"), person(3, "Bakery", null))

    private fun names(byLast: Boolean, lastFirst: Boolean) =
        NameOrder.groups(people, byLast, lastFirst).map { (l, g) -> l to g.map { it.name } }

    @Test fun firstNameByDefault() =
        assertEquals(listOf('B' to listOf("Bakery"), 'M' to listOf("Meera Sen"), 'Z' to listOf("Zoya Ali")), names(byLast = false, lastFirst = false))

    @Test fun sortedByLastNameButShownFirstNameFirst() =
        assertEquals(listOf('A' to listOf("Zoya Ali"), 'B' to listOf("Bakery"), 'S' to listOf("Meera Sen")), names(byLast = true, lastFirst = false))

    @Test fun shownLastNameFirst() =
        assertEquals(listOf("Ali, Zoya", "Bakery", "Sen, Meera"), NameOrder.sorted(people, sortByLast = true, lastFirst = true).map { it.name })
}
