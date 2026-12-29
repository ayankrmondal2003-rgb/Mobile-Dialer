package com.ayan.dialer.call

import android.os.SystemClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * DEBUG BUILDS ONLY (long-press the "Keypad" title). Pretends to be the phone so the call screens
 * can be tried without a real call: it never places, answers or ends one. Real calls come from
 * [DialerInCallService], which feeds the same [CallStateHolder] and always takes precedence.
 */
class SampleCallDriver(private val holder: CallStateHolder, private val scope: CoroutineScope) : CallActions {
    private var job: Job? = null

    fun dial(party: CallParty) {
        holder.dispatch(CallEvent.Dial(party))
        job?.cancel()
        // The "other person" picks up after a moment.
        job = scope.launch {
            delay(3_000)
            holder.dispatch(CallEvent.Connected(SystemClock.elapsedRealtime()))
        }
    }

    fun simulateIncoming(party: CallParty) = holder.dispatch(CallEvent.IncomingRinging(party))

    override fun answer() = holder.dispatch(CallEvent.Answer(SystemClock.elapsedRealtime()))
    override fun decline() = finish(CallEvent.Decline)
    override fun hangUp() = finish(CallEvent.Hangup)
    override fun toggleMute() = holder.dispatch(CallEvent.ToggleMute)
    override fun setRoute(route: AudioRoute) = holder.dispatch(CallEvent.SelectRoute(route))
    override fun toggleHold() = Unit
    override fun silence() = Unit
    override fun playDtmf(digit: Char) = Unit
    override fun chooseSim(id: String) = Unit
    override fun declineWithMessage(text: String) = decline()
    override fun blockAndDecline() = decline()
    override fun swap() = Unit
    override fun endAndAnswer() = answer()
    override fun merge() = Unit

    private fun finish(event: CallEvent) {
        job?.cancel()
        holder.dispatch(event)
        job = scope.launch {
            delay(600)
            holder.dispatch(CallEvent.Clear)
        }
    }
}
