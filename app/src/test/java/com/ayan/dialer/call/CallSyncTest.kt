package com.ayan.dialer.call

import com.ayan.dialer.model.HiddenNumber
import com.ayan.dialer.call.CallReducer.reduce
import com.ayan.dialer.call.CallSnapshot.Phase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

/** Telecom reports ([CallEvent.Sync]) turned into the screen's [CallState]. */
class CallSyncTest {
    private val meera = CallParty("+919810044218", "Meera Sen", "Mobile")
    private val other = CallParty("+917000012345")
    private val audio = AudioSnapshot()

    private fun sync(call: CallSnapshot?, a: AudioSnapshot = audio) = CallEvent.Sync(call, a)
    private fun run(vararg events: CallEvent): CallState = events.fold(CallState.Idle as CallState, ::reduce)

    @Test fun ringingThenAnsweredThenEndedByCaller() {
        val ringing = sync(CallSnapshot(meera, Phase.Ringing))
        assertEquals(CallState.Ringing(meera), run(ringing))
        val active = sync(CallSnapshot(meera, Phase.Active, connectedAt = 500, canHold = true))
        assertEquals(CallState.Active(meera, 500, canHold = true), run(ringing, active))
        val ended = sync(CallSnapshot(meera, Phase.Ended, connectedAt = 500, endCause = EndCause.Remote))
        assertEquals(CallState.Ended(meera, EndReason.RemoteHangup, true), run(ringing, active, ended))
    }

    @Test fun decliningARingingCall() {
        val ringing = sync(CallSnapshot(meera, Phase.Ringing))
        assertEquals(CallState.Ended(meera, EndReason.Declined, false), run(ringing, sync(CallSnapshot(meera, Phase.Ended, endCause = EndCause.Local))))
        assertEquals(CallState.Ended(meera, EndReason.Declined, false), run(ringing, sync(CallSnapshot(meera, Phase.Ended, endCause = EndCause.Rejected))))
    }

    @Test fun callerGivesUpWhileRingingIsMissed() {
        val ringing = sync(CallSnapshot(meera, Phase.Ringing))
        assertEquals(CallState.Ended(meera, EndReason.Missed, false), run(ringing, sync(CallSnapshot(meera, Phase.Ended, endCause = EndCause.Missed))))
        assertEquals(CallState.Ended(meera, EndReason.Missed, false), run(ringing, sync(null)))
    }

    @Test fun outgoingBusyFails() {
        val dialing = sync(CallSnapshot(meera, Phase.Dialing))
        assertEquals(CallState.Dialing(meera), run(dialing))
        assertEquals(CallState.Ended(meera, EndReason.Failed, false), run(dialing, sync(CallSnapshot(meera, Phase.Ended, endCause = EndCause.Busy))))
    }

    @Test fun choosingASimShowsTheChoices() {
        val sims = listOf(SimChoice("0", "Jio"), SimChoice("1", "Airtel"))
        assertEquals(CallState.Dialing(meera, sims), run(sync(CallSnapshot(meera, Phase.ChoosingSim, simChoices = sims))))
    }

    @Test fun audioAndHoldComeFromTelecom() {
        val a = AudioSnapshot(muted = true, route = AudioRoute.Bluetooth, routes = setOf(AudioRoute.Earpiece, AudioRoute.Speaker, AudioRoute.Bluetooth))
        val state = run(sync(CallSnapshot(meera, Phase.Holding, connectedAt = 9, canHold = true), a))
        assertEquals(CallState.Active(meera, 9, muted = true, route = AudioRoute.Bluetooth, routes = a.routes, onHold = true, canHold = true), state)
    }

    @Test fun connectTimeIsKeptWhenAReportHasNone() {
        val first = sync(CallSnapshot(meera, Phase.Active, connectedAt = 700))
        val second = sync(CallSnapshot(meera, Phase.Active, connectedAt = 0))
        assertEquals(700L, (run(first, second) as CallState.Active).connectedAt)
    }

    @Test fun activeCallThatVanishesIsEndedAndConnected() {
        val active = sync(CallSnapshot(meera, Phase.Active, connectedAt = 5))
        assertEquals(CallState.Ended(meera, EndReason.Hangup, true), run(active, sync(null)))
    }

    @Test fun nothingToShowWhenIdleStaysIdle() {
        assertSame(CallState.Idle, run(sync(null)))
    }

    @Test fun clearAfterEnded() {
        val active = sync(CallSnapshot(meera, Phase.Active, connectedAt = 5))
        assertSame(CallState.Idle, run(active, sync(null), CallEvent.Clear))
    }

    @Test fun ringingCallIsShownOverTheLiveOne() {
        val calls = listOf(CallSnapshot(meera, Phase.Active, 5), CallSnapshot(other, Phase.Ringing), CallSnapshot(meera, Phase.Ended))
        assertEquals(other, CallReducer.pickForeground(calls) { it.phase }?.party)
    }

    @Test fun heldCallIsShownAfterTheOtherEnds() {
        val calls = listOf(CallSnapshot(other, Phase.Ended), CallSnapshot(meera, Phase.Holding, 5))
        assertEquals(Phase.Holding, CallReducer.pickForeground(calls) { it.phase }?.phase)
        assertEquals(null, CallReducer.pickForeground(emptyList<CallSnapshot>()) { it.phase })
    }

    @Test fun pretendSpeakerAndRoutes() {
        val active = run(CallEvent.Dial(meera), CallEvent.Connected(1))
        assertEquals(AudioRoute.Speaker, (reduce(active, CallEvent.ToggleSpeaker) as CallState.Active).route)
        // A route that isn't available is ignored.
        assertSame(active, reduce(active, CallEvent.SelectRoute(AudioRoute.Bluetooth)))
    }

    @Test fun simAndSecondCallComeThrough() {
        assertEquals(CallState.Ringing(meera, "SIM 2"), run(sync(CallSnapshot(meera, Phase.Ringing, sim = "SIM 2"))))
        assertEquals(CallState.Dialing(meera, sim = "SIM 1"), run(sync(CallSnapshot(meera, Phase.Dialing, sim = "SIM 1"))))
        val held = CallSnapshot(other, Phase.Holding, connectedAt = 3)
        val live = CallEvent.Sync(CallSnapshot(meera, Phase.Active, connectedAt = 9, sim = "SIM 1", canAddCall = true), audio, background = held)
        assertEquals(CallState.Active(meera, 9, sim = "SIM 1", canAddCall = true, other = other), run(live))
        // A background call that has ended isn't offered for swapping.
        val gone = CallEvent.Sync(CallSnapshot(meera, Phase.Active, connectedAt = 9), audio, background = CallSnapshot(other, Phase.Ended))
        assertEquals(null, (run(gone) as CallState.Active).other)
    }

    @Test fun endReasons() {
        assertEquals(EndReason.Hangup, CallReducer.endReason(EndCause.Local, wasRinging = false, wasConnected = true))
        assertEquals(EndReason.Hangup, CallReducer.endReason(EndCause.Other, wasRinging = false, wasConnected = true))
        assertEquals(EndReason.Failed, CallReducer.endReason(EndCause.Error, wasRinging = false, wasConnected = false))
        assertEquals(EndReason.Missed, CallReducer.endReason(null, wasRinging = true, wasConnected = false))
    }

    // ---------------------------------------------------------------- phase 5: edge cases

    @Test fun callWaitingShowsTheRingingCallAndWhoYoureOnWith() {
        val active = CallSnapshot(meera, Phase.Active, connectedAt = 100)
        val waiting = CallEvent.Sync(CallSnapshot(other, Phase.Ringing), audio, background = active)
        assertEquals(CallState.Ringing(other, other = meera), run(sync(active), waiting))
    }

    @Test fun answeringCallWaitingPutsTheFirstCallBehind() {
        val held = CallSnapshot(meera, Phase.Holding, connectedAt = 100)
        val answered = CallEvent.Sync(CallSnapshot(other, Phase.Active, connectedAt = 900, canMerge = true), audio, background = held)
        val state = run(sync(CallSnapshot(meera, Phase.Active, connectedAt = 100)), answered) as CallState.Active
        assertEquals(other, state.party)
        assertEquals(meera, state.other)
        assertEquals(true, state.canMerge)
    }

    @Test fun mergeNeedsASecondCall() {
        val alone = run(sync(CallSnapshot(meera, Phase.Active, connectedAt = 100, canMerge = true))) as CallState.Active
        assertEquals(false, alone.canMerge)
    }

    @Test fun endingOneOfTwoCallsShowsTheOneLeft() {
        val two = CallEvent.Sync(CallSnapshot(other, Phase.Active, connectedAt = 900), audio, background = CallSnapshot(meera, Phase.Holding, connectedAt = 100))
        val oneLeft = sync(CallSnapshot(meera, Phase.Holding, connectedAt = 100))
        assertEquals(CallState.Active(meera, 100, onHold = true), run(two, oneLeft))
    }

    @Test fun aConferenceShowsAsOneCall() {
        val conference = CallParty("", conferenceSize = 3)
        val state = run(sync(CallSnapshot(conference, Phase.Active, connectedAt = 100))) as CallState.Active
        assertEquals(true, state.party.isConference)
        assertEquals(null, state.other)
    }

    @Test fun withheldNumbersKeepWhy() {
        val hidden = CallParty("", hidden = HiddenNumber.Private)
        assertEquals(CallState.Ringing(hidden), run(sync(CallSnapshot(hidden, Phase.Ringing))))
    }

    @Test fun restartMidCallPicksUpTheLiveCallWithItsTimer() {
        // Telecom binds again after the app restarted: the first thing seen is a call already live.
        val state = run(sync(CallSnapshot(meera, Phase.Active, connectedAt = 12_345), AudioSnapshot(muted = true, route = AudioRoute.Speaker)))
        assertEquals(CallState.Active(meera, 12_345, muted = true, route = AudioRoute.Speaker), state)
    }

    @Test fun losingTelecomMidCallGoesIdleButAnEndedCallFinishes() {
        val active = sync(CallSnapshot(meera, Phase.Active, connectedAt = 100))
        assertEquals(CallState.Idle, run(active, CallEvent.Reset))
        val ended = sync(CallSnapshot(meera, Phase.Ended, connectedAt = 100, endCause = EndCause.Local))
        assertEquals(CallState.Ended(meera, EndReason.Hangup, true), run(active, ended, CallEvent.Reset))
    }
}
