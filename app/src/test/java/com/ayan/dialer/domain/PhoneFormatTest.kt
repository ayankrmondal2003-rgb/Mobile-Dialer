package com.ayan.dialer.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class PhoneFormatTest {
    @Test fun indianMobileSplitsFiveAndFive() {
        assertEquals("98765 43210", PhoneFormat.forDisplay("9876543210"))
    }

    @Test fun countryCodeKeepsPlus() {
        assertEquals("+91 98765 43210", PhoneFormat.forDisplay("+919876543210"))
    }

    @Test fun groupsWhileTyping() {
        assertEquals("98765", PhoneFormat.forDisplay("98765"))
        assertEquals("98765 4", PhoneFormat.forDisplay("987654"))
        assertEquals("+91 987", PhoneFormat.forDisplay("+91987"))
    }

    @Test fun leadingZeroTrunkPrefix() {
        assertEquals("098765 43210", PhoneFormat.forDisplay("09876543210"))
    }

    @Test fun shortCodesAndServiceNumbersUntouched() {
        assertEquals("112", PhoneFormat.forDisplay("112"))
        assertEquals("1800", PhoneFormat.forDisplay("1800"))
        assertEquals("*121#", PhoneFormat.forDisplay("*121#"))
    }

    @Test fun otherCountriesShownAsTyped() {
        assertEquals("+4420794600", PhoneFormat.forDisplay("+4420794600"))
    }

    @Test fun landlineStartingLowIsUntouched() {
        // Kolkata landline with trunk 0: not a mobile, so not split 5 + 5.
        assertEquals("03322334455", PhoneFormat.forDisplay("03322334455"))
        assertEquals("2233445566", PhoneFormat.forDisplay("2233445566"))
    }
}
