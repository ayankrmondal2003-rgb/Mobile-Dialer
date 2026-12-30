package com.ayan.dialer.call

/** Where the island sits, in pixels: the middle of it, and the [gap] its content leaves for the camera hole. */
data class IslandPlace(val centerX: Int, val gap: Int)

/** When and where the call island (the pill around the camera hole) shows. Pure, so it can be tested. */
object IslandRule {
    /**
     * A call being placed or going on. Not while it rings (the incoming-call banner and its slider do
     * that), and not while Android waits for a SIM to be chosen, which needs the call screen.
     */
    fun shows(state: CallState): Boolean = when (state) {
        is CallState.Dialing -> state.simChoices.isEmpty()
        is CallState.Active -> true
        CallState.Idle, is CallState.Ringing, is CallState.Ended -> false
    }

    /**
     * Around a hole near the middle of the screen. A hole in a corner, a wide notch or no hole at all
     * gets a plain pill in the middle: the clock and the icons are in the corners.
     */
    fun place(screenWidth: Int, holeLeft: Int, holeRight: Int): IslandPlace {
        val width = holeRight - holeLeft
        val center = (holeLeft + holeRight) / 2
        val around = width > 0 && width <= screenWidth / 4 && center in screenWidth / 3..screenWidth * 2 / 3
        return if (around) IslandPlace(center, width) else IslandPlace(screenWidth / 2, 0)
    }

    /** The pill's top edge, so that its middle is the hole's, but never off the screen. */
    fun pillTop(holeCenterY: Int, height: Int): Int = (holeCenterY - height / 2).coerceAtLeast(0)

    /** The opened island's width: centred on the same point, [margin] from the nearer edge, at most [max]. */
    fun cardWidth(screenWidth: Int, centerX: Int, margin: Int, max: Int): Int =
        (2 * (minOf(centerX, screenWidth - centerX) - margin)).coerceIn(0, max)

    /** What the island's Speaker button switches to: the speaker, or back to a headset or the earpiece. */
    fun speakerTarget(route: AudioRoute, routes: Set<AudioRoute>): AudioRoute = when {
        route != AudioRoute.Speaker -> AudioRoute.Speaker
        AudioRoute.Bluetooth in routes -> AudioRoute.Bluetooth
        AudioRoute.Wired in routes -> AudioRoute.Wired
        else -> AudioRoute.Earpiece
    }
}
