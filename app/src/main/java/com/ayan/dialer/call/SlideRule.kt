package com.ayan.dialer.call

import kotlin.math.abs

/** What letting go of the incoming-call slider does. */
enum class SlideChoice { None, Answer, Decline }

/** Pure, so it is unit-tested: only a long, deliberate slide counts, never a tap or a quick brush. */
object SlideRule {
    /** How much of the way to the end the handle has to go. */
    const val TRIGGER = 0.7f

    /** [offset] is how far the handle is from the middle (right is positive), [travel] how far it can go. */
    fun choice(offset: Float, travel: Float): SlideChoice = when {
        travel <= 0f || abs(offset) < travel * TRIGGER -> SlideChoice.None
        offset > 0f -> SlideChoice.Answer
        else -> SlideChoice.Decline
    }
}
