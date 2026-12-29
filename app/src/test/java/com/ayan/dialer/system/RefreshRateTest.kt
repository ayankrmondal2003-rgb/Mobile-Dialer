package com.ayan.dialer.system

import com.ayan.dialer.system.RefreshRate.Mode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RefreshRateTest {
    @Test fun picksTheFastestRate() {
        val modes = listOf(60f, 120f, 90f).map { Mode(1080, 2400, it) }
        assertEquals(120f, RefreshRate.best(modes[0], modes))
        assertEquals(120f, RefreshRate.best(modes[1], modes))
    }

    @Test fun neverChangesTheResolution() {
        val now = Mode(1440, 3200, 60f)
        assertEquals(90f, RefreshRate.best(now, listOf(now, Mode(1440, 3200, 90f), Mode(1080, 2400, 120f))))
        assertNull(RefreshRate.best(now, listOf(now, Mode(1080, 2400, 120f))))
    }

    @Test fun asksForNothingOnA60HzScreen() {
        val only = Mode(1080, 2400, 60.000004f)
        assertNull(RefreshRate.best(only, listOf(only)))
        assertNull(RefreshRate.best(only, emptyList()))
    }
}
