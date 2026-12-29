package com.ayan.dialer.domain

/** Numbers that arrive from outside (a tel: link) before they go on the dialpad. */
object DialString {
    const val MAX_LENGTH = 32
    private const val ALLOWED = "0123456789+*#,;"

    /** Keeps only what can be dialled ("tel:+91 98100-44218" → "+919810044218"). */
    fun sanitize(raw: String?): String = raw.orEmpty().filter { it in ALLOWED }.take(MAX_LENGTH)
}
