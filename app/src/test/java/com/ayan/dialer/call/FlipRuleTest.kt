package com.ayan.dialer.call

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FlipRuleTest {
    private val rule = FlipRule()

    @Test fun turningItFaceDownSilencesOnce() {
        assertFalse(rule.onSample(9.8f, 0))
        assertFalse(rule.onSample(-9.8f, 100))
        assertTrue(rule.onSample(-9.8f, 400))
        assertFalse(rule.onSample(-9.8f, 500))
    }

    @Test fun alreadyFaceDownKeepsRinging() {
        for (t in 0L..5_000L step 100) assertFalse(rule.onSample(-9.8f, t))
    }

    @Test fun aShakeDoesNotCount() {
        rule.onSample(9.8f, 0)
        assertFalse(rule.onSample(-12f, 100))
        assertFalse(rule.onSample(5f, 200))
        assertFalse(rule.onSample(-12f, 450))
    }

    @Test fun pickedUpFromATableAndPutBackSilences() {
        rule.onSample(-9.8f, 0)
        rule.onSample(0f, 500)
        rule.onSample(-9.8f, 1_000)
        assertTrue(rule.onSample(-9.8f, 1_300))
    }
}
