package com.ayan.dialer.call

import com.ayan.dialer.call.CallReducer.reduce
import com.ayan.dialer.call.CallSnapshot.Phase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The caller name the network sends (CNAP), which can arrive after the phone starts ringing. */
class NetworkNameTest {
    private val unknown = CallParty("+917000012345")

    @Test fun nameArrivingLateShowsOnTheRingingCall() {
        val ringing = reduce(CallState.Idle, CallEvent.Sync(CallSnapshot(unknown, Phase.Ringing), AudioSnapshot()))
        val named = unknown.withNetworkName(" RAVI KUMAR ", allowed = true)
        val after = reduce(ringing, CallEvent.Sync(CallSnapshot(named, Phase.Ringing), AudioSnapshot()))
        assertEquals("RAVI KUMAR", (after as CallState.Ringing).party.networkName)
        assertTrue(after.party.isNamedByNetwork)
    }

    @Test fun anEmptyReportKeepsTheNameAlreadyKnown() {
        val named = unknown.withNetworkName("RAVI KUMAR", allowed = true)
        assertEquals(named, named.withNetworkName(null, allowed = false))
        assertEquals(named, named.withNetworkName("  ", allowed = true))
    }

    @Test fun aWithheldNameIsNotShown() {
        assertNull(unknown.withNetworkName("RAVI KUMAR", allowed = false).networkName)
        assertNull(unknown.withNetworkName("RAVI KUMAR", allowed = true).withNetworkName("RAVI KUMAR", allowed = false).networkName)
    }

    @Test fun aNumberIsNotAName() = assertNull(unknown.withNetworkName("+91 70000 12345", allowed = true).networkName)

    @Test fun namesInOtherScriptsCount() = assertEquals("রবি কুমার", unknown.withNetworkName("রবি কুমার", allowed = true).networkName)

    @Test fun aSavedContactIsNeverLabelledAsFromTheNetwork() {
        val saved = unknown.copy(name = "Ravi").withNetworkName("RAVI KUMAR", allowed = true)
        assertEquals("Ravi", saved.name)
        assertFalse(saved.isNamedByNetwork)
        assertFalse(unknown.isNamedByNetwork)
    }
}
