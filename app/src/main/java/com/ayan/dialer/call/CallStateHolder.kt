package com.ayan.dialer.call

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * The single place call state lives. The InCallService and the UI both use this one instance
 * from [com.ayan.dialer.AppContainer]. When a call ends, the "ended" moment shows for
 * [endedMillis] and then the state goes back to [CallState.Idle]; the timer lives here (on the
 * app's [scope]) so it still runs when Telecom unbinds the service straight after the last call.
 */
class CallStateHolder(
    private val scope: CoroutineScope? = null,
    private val endedMillis: Long = 1_200,
    /** Told of every change (before, after), in order; none are skipped, unlike collecting [state]. */
    private val onChange: (CallState, CallState) -> Unit = { _, _ -> },
) {
    private val _state = MutableStateFlow<CallState>(CallState.Idle)
    val state: StateFlow<CallState> = _state.asStateFlow()
    private var clearJob: Job? = null

    @Synchronized
    fun dispatch(event: CallEvent) {
        val before = _state.value
        val after = CallReducer.reduce(before, event)
        _state.value = after
        if (after != before) onChange(before, after)
        if (after is CallState.Ended && after != before) {
            clearJob?.cancel()
            clearJob = scope?.launch {
                delay(endedMillis)
                dispatch(CallEvent.Clear)
            }
        }
    }
}
