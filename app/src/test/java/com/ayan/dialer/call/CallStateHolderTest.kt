package com.ayan.dialer.call

import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class CallStateHolderTest {
    private val meera = CallParty("+919810044218", "Meera Sen")
    private fun ended() = CallEvent.Sync(CallSnapshot(meera, CallSnapshot.Phase.Ended, endCause = EndCause.Local), AudioSnapshot())

    @Test fun anEndedCallClearsByItself() = runBlocking {
        val holder = CallStateHolder(this, endedMillis = 20)
        holder.dispatch(CallEvent.Sync(CallSnapshot(meera, CallSnapshot.Phase.Dialing), AudioSnapshot()))
        holder.dispatch(ended())
        assertEquals(CallState.Ended(meera, EndReason.Hangup, false), holder.state.value)
        delay(100)
        assertEquals(CallState.Idle, holder.state.value)
    }

    @Test fun aNewCallIsNotClearedByTheOldTimer() = runBlocking {
        val holder = CallStateHolder(this, endedMillis = 50)
        holder.dispatch(CallEvent.Sync(CallSnapshot(meera, CallSnapshot.Phase.Dialing), AudioSnapshot()))
        holder.dispatch(ended())
        holder.dispatch(CallEvent.Sync(CallSnapshot(meera, CallSnapshot.Phase.Ringing), AudioSnapshot()))
        delay(120)
        assertEquals(CallState.Ringing(meera), holder.state.value)
    }
}
