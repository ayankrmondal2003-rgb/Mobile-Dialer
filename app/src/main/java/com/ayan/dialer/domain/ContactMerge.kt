package com.ayan.dialer.domain

import com.ayan.dialer.model.Contact
import com.ayan.dialer.model.PhoneNumber

/**
 * Turns ContactsContract phone rows (one per number, possibly from several linked accounts)
 * into one [Contact] per person. Kept free of Android types so it can be unit-tested.
 */
object ContactMerge {
    data class Row(
        val contactId: Long,
        val name: String?,
        val number: String?,
        val label: String,
        val photoUri: String?,
        val starred: Boolean,
        /** The number the person marked as default. */
        val isDefault: Boolean,
        /** The name with the last name first. */
        val altName: String? = null,
    )

    fun merge(rows: List<Row>): List<Contact> =
        rows.filter { !it.number.isNullOrBlank() }
            .groupBy { it.contactId }
            .map { (id, group) ->
                // Default number first; the same number saved twice (SIM + Google) shows once.
                val numbers = group.sortedByDescending { it.isDefault }
                    .distinctBy { NumberKey.of(it.number!!) }
                    .map { PhoneNumber(it.number!!.trim(), it.label) }
                val name = group.firstNotNullOfOrNull { r -> r.name?.trim()?.takeIf { it.isNotEmpty() } }
                Contact(
                    id = id,
                    name = name ?: numbers.first().number,
                    numbers = numbers,
                    photoUri = group.firstNotNullOfOrNull { it.photoUri },
                    starred = group.any { it.starred },
                    nameLastFirst = if (name == null) null else group.firstNotNullOfOrNull { r -> r.altName?.trim()?.takeIf { it.isNotEmpty() } },
                )
            }
}
