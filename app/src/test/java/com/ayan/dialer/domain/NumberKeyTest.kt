package com.ayan.dialer.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class NumberKeyTest {
    @Test fun sameMobileInEveryFormatGivesOneKey() {
        val key = NumberKey.of("9810044218")
        assertEquals(key, NumberKey.of("+91 98100 44218"))
        assertEquals(key, NumberKey.of("098100-44218"))
        assertEquals(key, NumberKey.of("(+91) 98100 44218"))
    }

    @Test fun shortCodesStayWhole() = assertEquals("121", NumberKey.of("121"))

    @Test fun differentNumbersDiffer() = assertNotEquals(NumberKey.of("+919810044218"), NumberKey.of("+919810044219"))
}
