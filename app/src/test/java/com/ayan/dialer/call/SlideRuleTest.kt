package com.ayan.dialer.call

import org.junit.Assert.assertEquals
import org.junit.Test

class SlideRuleTest {
    @Test fun aTapOrAShortBrushDoesNothing() {
        listOf(0f, 10f, -10f, 60f, -60f, 69f, -69f).forEach { assertEquals(SlideChoice.None, SlideRule.choice(it, 100f)) }
    }

    @Test fun aLongSlideRightAnswers() {
        assertEquals(SlideChoice.Answer, SlideRule.choice(70f, 100f))
        assertEquals(SlideChoice.Answer, SlideRule.choice(100f, 100f))
    }

    @Test fun aLongSlideLeftDeclines() {
        assertEquals(SlideChoice.Decline, SlideRule.choice(-70f, 100f))
        assertEquals(SlideChoice.Decline, SlideRule.choice(-100f, 100f))
    }

    @Test fun nothingBeforeTheBarHasASize() = assertEquals(SlideChoice.None, SlideRule.choice(50f, 0f))
}
