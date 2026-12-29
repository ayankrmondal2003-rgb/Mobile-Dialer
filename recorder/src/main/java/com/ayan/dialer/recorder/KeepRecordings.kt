package com.ayan.dialer.recorder

/**
 * How long recordings are kept ("Keep recordings" on the Call recording screen). [Forever] is the
 * default: nothing is deleted until the owner picks a period.
 */
enum class KeepRecordings(val days: Int) {
    Forever(0),
    Year(365),
    Days90(90),
    Days30(30);

    /**
     * True if a recording that started at [startMillis] is older than this period at [nowMillis].
     * A start in the future (the clock was changed) never counts as old.
     */
    fun expired(startMillis: Long, nowMillis: Long): Boolean =
        this != Forever && nowMillis - startMillis > days * DAY_MILLIS

    companion object {
        private const val DAY_MILLIS = 24L * 60 * 60 * 1000

        /** The stored value back; anything unknown keeps everything. */
        fun fromDays(days: Int): KeepRecordings = entries.firstOrNull { it.days == days } ?: Forever
    }
}
