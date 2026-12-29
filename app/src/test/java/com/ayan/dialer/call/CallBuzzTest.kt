package com.ayan.dialer.call

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CallBuzzTest {
    private val meera = CallParty("+919810044218", "Meera Sen")
    private val other = CallParty("+919810044219")
    private val rule = BuzzRule()
    private fun ended(reason: EndReason, connected: Boolean) = CallState.Ended(meera, reason, connected)

    @Test fun buzzesOnceWhenACallConnects() {
        val active = CallState.Active(meera, 100)
        assertNull(rule.onChange(CallState.Idle, CallState.Ringing(meera)))
        assertEquals(Buzz.Connected, rule.onChange(CallState.Ringing(meera), active))
        assertNull(rule.onChange(active, active.copy(muted = true)))
        assertEquals(Buzz.Connected, rule.onChange(CallState.Dialing(other), CallState.Active(other, 200)))
    }

    @Test fun goingBackToACallIsNotANewOne() {
        val first = CallState.Active(meera, 100)
        rule.onChange(CallState.Dialing(meera), first)
        assertNull(rule.onChange(first, CallState.Ringing(other, other = meera)))
        assertNull(rule.onChange(CallState.Ringing(other, other = meera), first))
        // Answering the second one is.
        val second = CallState.Active(other, 200, other = meera)
        assertEquals(Buzz.Connected, rule.onChange(CallState.Ringing(other, other = meera), second))
        assertNull(rule.onChange(second, first)) // swap
    }

    @Test fun aCallAlreadyGoingOnAfterARestartIsQuiet() =
        assertNull(rule.onChange(CallState.Idle, CallState.Active(meera, 100)))

    @Test fun buzzesOnceWhenACallEnds() {
        val active = CallState.Active(meera, 100)
        assertEquals(Buzz.Ended, rule.onChange(active, ended(EndReason.Hangup, true)))
        assertEquals(Buzz.Ended, rule.onChange(active, ended(EndReason.RemoteHangup, true)))
        assertEquals(Buzz.Ended, rule.onChange(CallState.Dialing(meera), ended(EndReason.Failed, false)))
        assertEquals(Buzz.Ended, rule.onChange(CallState.Ringing(meera), ended(EndReason.Declined, false)))
        assertNull(rule.onChange(ended(EndReason.Hangup, true), ended(EndReason.RemoteHangup, true)))
        assertNull(rule.onChange(ended(EndReason.Hangup, true), CallState.Idle))
    }

    @Test fun aMissedCallIsQuiet() =
        assertNull(rule.onChange(CallState.Ringing(meera), ended(EndReason.Missed, false)))

    @Test fun theHolderReportsEachChangeOnce() {
        val seen = mutableListOf<Buzz>()
        val holder = CallStateHolder(onChange = { before, after -> rule.onChange(before, after)?.let(seen::add) })
        holder.dispatch(CallEvent.IncomingRinging(meera))
        holder.dispatch(CallEvent.Answer(100))
        holder.dispatch(CallEvent.ToggleMute)
        holder.dispatch(CallEvent.RemoteHangup)
        holder.dispatch(CallEvent.Clear)
        assertEquals(listOf(Buzz.Connected, Buzz.Ended), seen)
    }

    @Test fun screenGoesOffWhenCovered() {
        assertTrue(CallState.Ringing(meera).screenOffWhenCovered)
        assertTrue(CallState.Dialing(meera).screenOffWhenCovered)
        assertTrue(CallState.Active(meera, 1).screenOffWhenCovered)
        assertFalse(CallState.Dialing(meera, listOf(SimChoice("1", "SIM 1"))).screenOffWhenCovered)
        assertFalse(CallState.Active(meera, 1, route = AudioRoute.Speaker).screenOffWhenCovered)
        assertFalse(CallState.Active(meera, 1, route = AudioRoute.Bluetooth).screenOffWhenCovered)
        assertFalse(ended(EndReason.Missed, false).screenOffWhenCovered)
        assertFalse(CallState.Idle.screenOffWhenCovered)
    }
}
