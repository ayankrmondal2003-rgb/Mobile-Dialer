package com.ayan.dialer.model

/** One of a contact's numbers with its type label as Android gives it ("Mobile", "Work"). */
data class PhoneNumber(val number: String, val label: String)

/** A person with at least one phone number, from ContactsContract. */
data class Contact(
    val id: Long,
    val name: String,
    /** The default number first, then the rest; never empty. Duplicates are already removed. */
    val numbers: List<PhoneNumber>,
    /** content:// URI of the contact's thumbnail photo, or null. Never a bundled image. */
    val photoUri: String? = null,
    val starred: Boolean = false,
    /** "Sen, Meera", as the phone stores it; null when it has no other form. */
    val nameLastFirst: String? = null,
) {
    /** The number a plain "call" uses. Choosing another number comes with contact details. */
    val number: String get() = numbers.first().number
    val label: String get() = numbers.first().label
}

enum class CallDirection { Incoming, Outgoing, Missed, Rejected, Blocked }

/** Why a call has no number to show: the caller withheld it, the network didn't send it, or a payphone. */
enum class HiddenNumber { Private, Unknown, Payphone }

/** One row of call history, from CallLog.Calls. */
data class CallLogEntry(
    val id: Long,
    /** Empty for private / withheld / unknown numbers. */
    val number: String,
    /** Cached name from the call log or the contact; null for unknown numbers. */
    val name: String?,
    val direction: CallDirection,
    val timestampMillis: Long,
    val durationSeconds: Long,
    /** Number type as the call log cached it ("Mobile", "Work"), or null. */
    val label: String? = null,
    val photoUri: String? = null,
    /** Set when [number] is empty: why it is. */
    val hidden: HiddenNumber? = null,
)
