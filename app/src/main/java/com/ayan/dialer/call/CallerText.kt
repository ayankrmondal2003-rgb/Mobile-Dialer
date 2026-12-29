package com.ayan.dialer.call

import android.content.res.Resources
import com.ayan.dialer.R
import com.ayan.dialer.domain.PhoneFormat
import com.ayan.dialer.model.HiddenNumber

/** How a caller is named on screen, in notifications and in Recents. */
object CallerText {
    /**
     * The big name on the call screens. A number that isn't in contacts reads "Unknown", with the
     * number on the line below ([detail]), as in Figma.
     */
    fun title(res: Resources, party: CallParty): String =
        named(res, party) ?: res.getString(if (party.number.isBlank()) hiddenText(party.hidden) else R.string.call_unknown)

    /** The line under [title]: the number, how many people are in a conference, or nothing. */
    fun detail(res: Resources, party: CallParty): String? = when {
        party.isConference -> party.conferenceSize?.takeIf { it >= 2 }?.let { res.getQuantityString(R.plurals.caller_conference_size, it, it) }
        party.number.isNotBlank() -> PhoneFormat.forDisplay(party.number)
        else -> null
    }

    /** One line for small places (notification, "Return to call"): the name, else the number. */
    fun label(res: Resources, party: CallParty): String =
        named(res, party)
            ?: party.number.takeIf { it.isNotBlank() }?.let(PhoneFormat::forDisplay)
            ?: res.getString(hiddenText(party.hidden))

    /** For reading aloud: the name, or the number digit by digit. */
    fun spoken(res: Resources, party: CallParty): String =
        named(res, party)
            ?: party.number.filter { it.isDigit() }.takeIf { it.isNotEmpty() }?.toList()?.joinToString(" ")
            ?: label(res, party)

    /** A call log row's name: the cached name, else the number, else why there is none. */
    fun label(res: Resources, name: String?, number: String, hidden: HiddenNumber?): String =
        name ?: number.takeIf { it.isNotBlank() }?.let(PhoneFormat::forDisplay) ?: res.getString(hiddenText(hidden))

    private fun named(res: Resources, party: CallParty): String? = when {
        party.isConference -> res.getString(R.string.caller_conference)
        else -> party.name ?: party.networkName
    }

    private fun hiddenText(hidden: HiddenNumber?) = when (hidden) {
        HiddenNumber.Unknown -> R.string.caller_unknown_number
        HiddenNumber.Payphone -> R.string.caller_payphone
        HiddenNumber.Private, null -> R.string.private_number
    }
}
