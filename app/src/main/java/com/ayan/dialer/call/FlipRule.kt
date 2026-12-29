package com.ayan.dialer.call

/**
 * "Flip to silence", decided from the accelerometer's z axis (about +9.8 lying face up, -9.8 face
 * down). Pure, so it is unit-tested. The phone must be seen some other way up first, so one that
 * already lay face down keeps ringing, and must stay face down for a moment, so a shake doesn't count.
 */
class FlipRule {
    private var seenUp = false
    private var downSince: Long? = null
    private var done = false

    /** True once, when the phone has been turned face down. */
    fun onSample(z: Float, nowMillis: Long): Boolean {
        if (done) return false
        if (z > DOWN) {
            downSince = null
            if (z > NOT_DOWN) seenUp = true
            return false
        }
        if (!seenUp) return false
        val since = downSince ?: nowMillis.also { downSince = it }
        done = nowMillis - since >= HOLD_MILLIS
        return done
    }

    private companion object {
        const val DOWN = -8f
        const val NOT_DOWN = -4f
        const val HOLD_MILLIS = 300L
    }
}
