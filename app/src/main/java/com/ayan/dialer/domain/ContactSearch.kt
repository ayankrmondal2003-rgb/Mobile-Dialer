package com.ayan.dialer.domain

import com.ayan.dialer.model.Contact
import java.text.Normalizer

/**
 * The Contacts search box: every word typed must start a word of the name ("meer sen", "sen"),
 * accents ignored; or, with 3+ digits typed, any of the person's numbers contains them.
 */
object ContactSearch {
    fun filter(contacts: List<Contact>, query: String): List<Contact> {
        val q = query.trim()
        if (q.isEmpty()) return contacts
        val terms = fold(q).split(Regex("\\s+")).filter { it.isNotEmpty() }
        val digits = q.filter { it.isDigit() }
        val byNumber = digits.length >= 3 && q.all { it.isDigit() || it in " +-()" }
        return contacts.filter { c ->
            val words = fold(c.name).split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }
            terms.all { t -> words.any { it.startsWith(t) } } ||
                (byNumber && c.numbers.any { it.number.filter(Char::isDigit).contains(digits) })
        }
    }

    private fun fold(s: String) = Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").lowercase()
}
