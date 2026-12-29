package com.ayan.dialer.domain

/**
 * Display formatting for numbers as they are typed. Indian numbers get the familiar
 * "98765 43210" / "+91 98765 43210" grouping; anything else is shown as typed.
 * Dialling always uses the raw digits, never this text.
 */
object PhoneFormat {
    fun forDisplay(raw: String): String {
        if (raw.any { it == '*' || it == '#' || it == ',' || it == ';' }) return raw
        val plus = raw.startsWith("+")
        val digits = raw.filter { it.isDigit() }
        return when {
            plus && digits.startsWith("91") && digits.length > 2 -> "+91 " + groupMobile(digits.drop(2))
            plus -> raw
            digits.length == 11 && digits[0] == '0' && digits[1] in '6'..'9' -> "0" + groupMobile(digits.drop(1))
            digits.length in 6..10 && digits.first() in '6'..'9' -> groupMobile(digits)
            else -> raw
        }
    }

    /** 10-digit Indian mobile: split 5 + 5. Shorter input is grouped as it grows. */
    private fun groupMobile(d: String): String =
        if (d.length <= 5) d else d.take(5) + " " + d.drop(5).take(5) + d.drop(10)
}
