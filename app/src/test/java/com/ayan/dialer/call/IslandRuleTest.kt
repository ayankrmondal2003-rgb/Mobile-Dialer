package com.ayan.dialer.call

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IslandRuleTest {
    private val party = CallParty("+919810044218", "Meera Sen")

    @Test fun showsWhileCallingAndOnACall() {
        assertTrue(IslandRule.shows(CallState.Dialing(party)))
        assertTrue(IslandRule.shows(CallState.Active(party, 1L)))
        assertTrue(IslandRule.shows(CallState.Active(party, 1L, onHold = true)))
    }

    @Test fun staysAwayWhenThereIsNothingToShowOrTheCallNeedsItsScreen() {
        assertFalse(IslandRule.shows(CallState.Idle))
        assertFalse(IslandRule.shows(CallState.Ringing(party)))
        assertFalse(IslandRule.shows(CallState.Dialing(party, listOf(SimChoice("0", "SIM 1")))))
        assertFalse(IslandRule.shows(CallState.Ended(party, EndReason.Hangup, true)))
    }

    @Test fun sitsAroundAHoleInTheMiddle() {
        // The Galaxy F62's own numbers.
        assertEquals(IslandPlace(540, 124), IslandRule.place(1080, 478, 602))
        assertEquals(IslandPlace(560, 100), IslandRule.place(1080, 510, 610))
    }

    @Test fun isAPlainPillForACornerHoleAWideNotchOrNoHole() {
        val plain = IslandPlace(540, 0)
        assertEquals(plain, IslandRule.place(1080, 40, 140))
        assertEquals(plain, IslandRule.place(1080, 940, 1040))
        assertEquals(plain, IslandRule.place(1080, 300, 780))
        assertEquals(plain, IslandRule.place(1080, 0, 0))
    }

    @Test fun thePillIsLevelWithTheHole() {
        assertEquals(4, IslandRule.pillTop(46, 84))
        assertEquals(0, IslandRule.pillTop(30, 84))
    }

    @Test fun theOpenedCardStaysOnTheScreen() {
        assertEquals(1020, IslandRule.cardWidth(1080, 540, 30, 1200))
        assertEquals(980, IslandRule.cardWidth(1080, 560, 30, 1200))
        assertEquals(1100, IslandRule.cardWidth(2000, 1000, 30, 1100))
    }

    @Test fun speakerGoesBackToTheHeadsetWhenThereIsOne() {
        val all = AudioRoute.entries.toSet()
        assertEquals(AudioRoute.Speaker, IslandRule.speakerTarget(AudioRoute.Earpiece, all))
        assertEquals(AudioRoute.Speaker, IslandRule.speakerTarget(AudioRoute.Bluetooth, all))
        assertEquals(AudioRoute.Bluetooth, IslandRule.speakerTarget(AudioRoute.Speaker, all))
        assertEquals(AudioRoute.Wired, IslandRule.speakerTarget(AudioRoute.Speaker, setOf(AudioRoute.Speaker, AudioRoute.Wired)))
        assertEquals(AudioRoute.Earpiece, IslandRule.speakerTarget(AudioRoute.Speaker, setOf(AudioRoute.Speaker, AudioRoute.Earpiece)))
    }
}
