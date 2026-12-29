package com.ayan.dialer.domain

import com.ayan.dialer.model.Contact

/** Which contact's "Calling preference" (SIM 1 / SIM 2) applies to a call. */
object SimPreference {
    /**
     * The contact that has [number] among its numbers, or null. Short numbers (service codes,
     * emergency numbers) never match, so a saved SIM choice can't attach to them.
     */
    fun contactFor(number: String, contacts: List<Contact>): Contact? {
        val key = NumberKey.of(number)
        if (key.length < MIN_DIGITS) return null
        return contacts.firstOrNull { c -> c.numbers.any { NumberKey.of(it.number) == key } }
    }

    private const val MIN_DIGITS = 7
}
