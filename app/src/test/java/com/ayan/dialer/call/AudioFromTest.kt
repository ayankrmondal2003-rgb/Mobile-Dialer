package com.ayan.dialer.call

import org.junit.Assert.assertEquals
import org.junit.Test

/** Which of Telecom's two sound reports counts on Android 14+. */
class AudioFromTest {
    private val both = setOf(AudioRoute.Earpiece, AudioRoute.Speaker)
    private val all = AudioRoute.entries.toSet()

    @Test fun aReceivedCallWithoutTheListUsesTheOlderReport() {
        val state = AudioSnapshot(muted = true, route = AudioRoute.Speaker, routes = all)
        assertEquals(state, audioFrom(null, emptySet(), false, state))
        // Telecom does send where the sound was at the start; it must not hide a later change.
        assertEquals(state, audioFrom(AudioRoute.Earpiece, emptySet(), false, state))
    }

    @Test fun onceTheListIsThereItDecides() {
        assertEquals(
            AudioSnapshot(muted = true, route = AudioRoute.Speaker, routes = both),
            audioFrom(AudioRoute.Speaker, both, true, AudioSnapshot(routes = all)),
        )
    }

    @Test fun theListWithoutACurrentPlaceTakesThePlaceFromTheOlderReport() {
        assertEquals(AudioRoute.Speaker, audioFrom(null, both, false, AudioSnapshot(route = AudioRoute.Speaker)).route)
    }
}
