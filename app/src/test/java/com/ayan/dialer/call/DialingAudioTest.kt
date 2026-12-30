package com.ayan.dialer.call

import com.ayan.dialer.call.CallSnapshot.Phase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Mute and speaker while the other side hasn't picked up yet. */
class DialingAudioTest {
    private val meera = CallParty("+919810044218", "Meera Sen")
    private val loud = AudioSnapshot(muted = true, route = AudioRoute.Speaker)

    private fun run(vararg events: CallEvent) = events.fold(CallState.Idle as CallState, CallReducer::reduce)

    @Test fun showsWhatTelecomReports() {
        assertEquals(loud, run(CallEvent.Sync(CallSnapshot(meera, Phase.Dialing), loud)).audio)
    }

    @Test fun muteAndSpeakerSwitchOnAndOff() {
        val on = run(CallEvent.Dial(meera), CallEvent.ToggleMute, CallEvent.SelectRoute(AudioRoute.Speaker))
        assertEquals(loud, on.audio)
        val off = CallReducer.reduce(CallReducer.reduce(on, CallEvent.ToggleMute), CallEvent.SelectRoute(AudioRoute.Earpiece))
        assertEquals(AudioSnapshot(), off.audio)
    }

    @Test fun aRouteThePhoneDoesNotHaveIsIgnored() {
        assertEquals(AudioSnapshot(), run(CallEvent.Dial(meera), CallEvent.SelectRoute(AudioRoute.Bluetooth)).audio)
    }

    @Test fun theyStayAsTheyAreWhenTheCallConnects() {
        val call = run(CallEvent.Dial(meera), CallEvent.ToggleMute, CallEvent.SelectRoute(AudioRoute.Speaker), CallEvent.Connected(5))
        assertTrue(call is CallState.Active)
        assertEquals(loud, call.audio)
    }

    @Test fun theScreenStaysOnWithTheSpeaker() {
        assertTrue(CallState.Dialing(meera).screenOffWhenCovered)
        assertFalse(CallState.Dialing(meera, audio = loud).screenOffWhenCovered)
    }

    @Test fun nothingToSetWithoutACallOrWhileItRings() {
        assertNull(CallState.Idle.audio)
        assertNull(CallState.Ringing(meera).audio)
    }
}
