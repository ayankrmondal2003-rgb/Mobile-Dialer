package com.ayan.dialer.system

import android.app.Activity
import kotlin.math.abs

/** Picks the refresh rate to ask for; pure, so it is unit-tested. */
object RefreshRate {
    data class Mode(val width: Int, val height: Int, val rate: Float)

    /**
     * The fastest rate the screen offers at its [current] resolution, or null when it is already
     * the only one (a 60 Hz phone), so nothing needs asking. Never a rate that needs a resolution change.
     */
    fun best(current: Mode, supported: List<Mode>): Float? {
        val same = supported.filter { it.width == current.width && it.height == current.height }
        val best = same.maxOfOrNull { it.rate } ?: return null
        return best.takeIf { same.any { mode -> abs(mode.rate - best) > 1f } }
    }
}

/**
 * Asks for the screen's fastest refresh rate (90, 120, 144 Hz…) for this window. Some phones hold
 * apps at 60 Hz unless they ask. It's a preference, set once: Android still decides, and lowers it
 * in battery saver or when the phone's own setting is "Standard".
 */
fun Activity.preferFastestRefreshRate() {
    val screen = display ?: return
    fun android.view.Display.Mode.plain() = RefreshRate.Mode(physicalWidth, physicalHeight, refreshRate)
    val best = RefreshRate.best(screen.mode.plain(), screen.supportedModes.map { it.plain() }) ?: return
    window.attributes = window.attributes.apply { preferredRefreshRate = best }
}
