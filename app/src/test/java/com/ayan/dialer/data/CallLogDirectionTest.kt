package com.ayan.dialer.data

import com.ayan.dialer.model.HiddenNumber
import android.provider.CallLog.Calls
import com.ayan.dialer.data.android.AndroidCallLogRepository
import com.ayan.dialer.model.CallDirection
import org.junit.Assert.assertEquals
import org.junit.Test

class CallLogDirectionTest {
    private fun dir(type: Int) = AndroidCallLogRepository.directionOf(type)

    @Test fun mapsEveryCallLogType() {
        assertEquals(CallDirection.Incoming, dir(Calls.INCOMING_TYPE))
        assertEquals(CallDirection.Outgoing, dir(Calls.OUTGOING_TYPE))
        assertEquals(CallDirection.Missed, dir(Calls.MISSED_TYPE))
        assertEquals(CallDirection.Rejected, dir(Calls.REJECTED_TYPE))
        assertEquals(CallDirection.Blocked, dir(Calls.BLOCKED_TYPE))
        assertEquals(CallDirection.Incoming, dir(Calls.VOICEMAIL_TYPE))
        assertEquals(CallDirection.Incoming, dir(Calls.ANSWERED_EXTERNALLY_TYPE))
    }

    @Test fun withheldNumbersSayWhy() {
        assertEquals(null, AndroidCallLogRepository.hiddenOf(Calls.PRESENTATION_ALLOWED))
        assertEquals(HiddenNumber.Private, AndroidCallLogRepository.hiddenOf(Calls.PRESENTATION_RESTRICTED))
        assertEquals(HiddenNumber.Payphone, AndroidCallLogRepository.hiddenOf(Calls.PRESENTATION_PAYPHONE))
        assertEquals(HiddenNumber.Unknown, AndroidCallLogRepository.hiddenOf(Calls.PRESENTATION_UNKNOWN))
    }
}
