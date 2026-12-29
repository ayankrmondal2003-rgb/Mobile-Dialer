package com.ayan.dialer.domain

import com.ayan.dialer.model.Contact

/** The Contacts list in the order and name format chosen in Settings > Display options. */
object NameOrder {
    fun groups(contacts: List<Contact>, sortByLast: Boolean, lastFirst: Boolean): List<Pair<Char, List<Contact>>> =
        Grouping.byLetter(contacts) { key(it, sortByLast) }.map { (letter, group) -> letter to group.map { shown(it, lastFirst) } }

    fun sorted(contacts: List<Contact>, sortByLast: Boolean, lastFirst: Boolean): List<Contact> =
        contacts.sortedBy { key(it, sortByLast).lowercase() }.map { shown(it, lastFirst) }

    private fun key(c: Contact, byLast: Boolean) = if (byLast) c.nameLastFirst ?: c.name else c.name
    private fun shown(c: Contact, lastFirst: Boolean) = if (lastFirst && c.nameLastFirst != null) c.copy(name = c.nameLastFirst) else c
}
