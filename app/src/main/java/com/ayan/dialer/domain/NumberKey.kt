package com.ayan.dialer.domain

/**
 * A key for "is this the same phone number?" that ignores formatting and the country or trunk
 * prefix: "+91 98100 44218", "098100 44218" and "9810044218" all give "9810044218".
 * Indian numbers have 10 digits after the prefix; shorter numbers (service codes) are kept whole.
 */
object NumberKey {
    fun of(number: String): String {
        val digits = number.filter { it.isDigit() }
        return if (digits.length > 10) digits.takeLast(10) else digits
    }
}
