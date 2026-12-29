package com.ayan.dialer.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class DialStringTest {
    @Test fun keepsOnlyDiallableCharacters() = assertEquals("+919810044218", DialString.sanitize("+91 (98100)-44218"))
    @Test fun keepsCodesAndPauses() = assertEquals("*123#,1;2", DialString.sanitize("*123#,1;2"))
    @Test fun nullIsEmpty() = assertEquals("", DialString.sanitize(null))
    @Test fun longInputIsCut() = assertEquals(DialString.MAX_LENGTH, DialString.sanitize("1".repeat(100)).length)
}
