package com.ayan.dialer.domain

import com.ayan.dialer.model.CallLogEntry
import com.ayan.dialer.model.Contact

/**
 * Fills in names and photos the call log doesn't have from the contacts list (the call log's
 * cached name can be missing, for example for calls logged before a contact was saved).
 */
object CallerLookup {
    fun fill(entries: List<CallLogEntry>, contacts: List<Contact>): List<CallLogEntry> {
        if (contacts.isEmpty()) return entries
        val byKey = HashMap<String, Pair<Contact, String>>()
        for (c in contacts) for (n in c.numbers) {
            val key = NumberKey.of(n.number)
            if (key.isNotEmpty()) byKey.putIfAbsent(key, c to n.label)
        }
        return entries.map { e ->
            if (e.number.isBlank() || (e.name != null && e.photoUri != null)) return@map e
            val (contact, label) = byKey[NumberKey.of(e.number)] ?: return@map e
            e.copy(
                name = e.name ?: contact.name,
                label = e.label ?: label,
                photoUri = e.photoUri ?: contact.photoUri,
            )
        }
    }
}
