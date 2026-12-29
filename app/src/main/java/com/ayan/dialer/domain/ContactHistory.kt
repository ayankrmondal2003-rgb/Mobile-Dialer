package com.ayan.dialer.domain

import com.ayan.dialer.model.CallLogEntry
import com.ayan.dialer.model.Contact

/** A contact's own calls, for "Recent calls" on contact details. */
object ContactHistory {
    /** The newest [limit] calls with any of [contact]'s numbers (matched by [NumberKey]). */
    fun callsFor(contact: Contact, calls: List<CallLogEntry>, limit: Int = 5): List<CallLogEntry> {
        val keys = contact.numbers.map { NumberKey.of(it.number) }.filter { it.isNotEmpty() }.toSet()
        if (keys.isEmpty()) return emptyList()
        return calls.asSequence()
            .filter { it.number.isNotBlank() && NumberKey.of(it.number) in keys }
            .sortedByDescending { it.timestampMillis }
            .take(limit)
            .toList()
    }

    /**
     * The newest [limit] calls with [number], for "Number details". A number without digits (a
     * network or service name) only matches itself; withheld numbers (blank) match nothing.
     */
    fun callsForNumber(number: String, calls: List<CallLogEntry>, limit: Int = 5): List<CallLogEntry> {
        if (number.isBlank()) return emptyList()
        val key = NumberKey.of(number)
        val same: (String) -> Boolean =
            if (key.isEmpty()) { other -> other.trim().equals(number.trim(), ignoreCase = true) }
            else { other -> NumberKey.of(other) == key }
        return calls.asSequence()
            .filter { it.number.isNotBlank() && same(it.number) }
            .sortedByDescending { it.timestampMillis }
            .take(limit)
            .toList()
    }
}
