package com.ayan.dialer.call

import com.ayan.dialer.call.CallReducer.reduce
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class CallReducerTest {
    private val meera = CallParty("+919810044218", "Meera Sen", "Mobile")
    private val other = CallParty("+919000000000")

    private fun run(vararg events: CallEvent): CallState = events.fold(CallState.Idle as CallState, ::reduce)

    @Test fun outgoingCallConnectsThenEnds() {
        assertEquals(CallState.Dialing(meera), run(CallEvent.Dial(meera)))
        assertEquals(CallState.Active(meera, 100), run(CallEvent.Dial(meera), CallEvent.Connected(100)))
        assertEquals(
            CallState.Ended(meera, EndReason.Hangup, wasConnected = true),
            run(CallEvent.Dial(meera), CallEvent.Connected(100), CallEvent.Hangup),
        )
    }

    @Test fun cancellingBeforeAnswerIsNotConnected() {
        assertEquals(CallState.Ended(meera, EndReason.Hangup, wasConnected = false), run(CallEvent.Dial(meera), CallEvent.Hangup))
    }

    @Test fun incomingAnswerAndDecline() {
        assertEquals(CallState.Active(meera, 5), run(CallEvent.IncomingRinging(meera), CallEvent.Answer(5)))
        assertEquals(CallState.Ended(meera, EndReason.Declined, false), run(CallEvent.IncomingRinging(meera), CallEvent.Decline))
    }

    @Test fun callerHangsUpWhileRingingIsMissed() {
        assertEquals(CallState.Ended(meera, EndReason.Missed, false), run(CallEvent.IncomingRinging(meera), CallEvent.RemoteHangup))
    }

    @Test fun remoteHangupDuringCall() {
        assertEquals(
            CallState.Ended(meera, EndReason.RemoteHangup, true),
            run(CallEvent.IncomingRinging(meera), CallEvent.Answer(1), CallEvent.RemoteHangup),
        )
    }

    @Test fun muteAndSpeakerToggleOnlyDuringCall() {
        val active = run(CallEvent.Dial(meera), CallEvent.Connected(1), CallEvent.ToggleMute, CallEvent.ToggleSpeaker)
        assertEquals(CallState.Active(meera, 1, muted = true, route = AudioRoute.Speaker), active)
        assertEquals(CallState.Active(meera, 1, muted = false, route = AudioRoute.Speaker), reduce(active, CallEvent.ToggleMute))
        // Not while it rings. While calling they do work: DialingAudioTest.
        val ringing = run(CallEvent.IncomingRinging(meera))
        assertSame(ringing, reduce(ringing, CallEvent.ToggleMute))
    }

    @Test fun secondCallIsIgnoredWhileBusy() {
        // Two calls at once is phase 5; for now a new call never replaces the current one.
        val active = run(CallEvent.Dial(meera), CallEvent.Connected(1))
        assertSame(active, reduce(active, CallEvent.IncomingRinging(other)))
        assertSame(active, reduce(active, CallEvent.Dial(other)))
    }

    @Test fun eventsOutOfOrderAreIgnored() {
        assertEquals(CallState.Idle, run(CallEvent.Answer(1)))
        assertEquals(CallState.Idle, run(CallEvent.Connected(1)))
        assertEquals(CallState.Idle, run(CallEvent.Hangup))
        val ringing = run(CallEvent.IncomingRinging(meera))
        assertSame(ringing, reduce(ringing, CallEvent.Connected(1)))
    }

    @Test fun clearReturnsToIdleOnlyAfterEnd() {
        assertEquals(CallState.Idle, run(CallEvent.Dial(meera), CallEvent.Hangup, CallEvent.Clear))
        val active = run(CallEvent.Dial(meera), CallEvent.Connected(1))
        assertSame(active, reduce(active, CallEvent.Clear))
    }

    @Test fun newCallCanStartStraightAfterEnd() {
        assertEquals(CallState.Dialing(other), run(CallEvent.Dial(meera), CallEvent.Hangup, CallEvent.Dial(other)))
    }

    @Test fun durationFormat() {
        assertEquals("00:00", CallReducer.formatDuration(0))
        assertEquals("02:36", CallReducer.formatDuration(156))
        assertEquals("59:59", CallReducer.formatDuration(3599))
        assertEquals("1:00:00", CallReducer.formatDuration(3600))
        assertEquals("00:00", CallReducer.formatDuration(-5))
    }

    @Test fun holderAppliesEvents() {
        val holder = CallStateHolder()
        holder.dispatch(CallEvent.IncomingRinging(meera))
        holder.dispatch(CallEvent.Answer(9))
        assertEquals(CallState.Active(meera, 9), holder.state.value)
    }
}
