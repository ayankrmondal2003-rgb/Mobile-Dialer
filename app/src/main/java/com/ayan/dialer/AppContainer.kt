package com.ayan.dialer

import android.app.Application
import android.content.Context
import com.ayan.dialer.call.BuzzRule
import com.ayan.dialer.call.CallActions
import com.ayan.dialer.call.CallActionsRouter
import com.ayan.dialer.call.CallLauncher
import com.ayan.dialer.call.DialerInCallService
import com.ayan.dialer.call.PhoneCallLauncher
import com.ayan.dialer.call.CallState
import com.ayan.dialer.call.CallStateHolder
import com.ayan.dialer.call.CallVibrator
import com.ayan.dialer.call.SampleCallDriver
import com.ayan.dialer.call.SystemDialerHandoff
import com.ayan.dialer.data.AppPermissions
import com.ayan.dialer.data.AppPrefs
import com.ayan.dialer.data.CallLogRepository
import com.ayan.dialer.data.ContactsRepository
import com.ayan.dialer.data.android.AndroidCallLogRepository
import com.ayan.dialer.data.android.AndroidContactsRepository
import com.ayan.dialer.data.android.BlockedNumbers
import com.ayan.dialer.data.android.Sims
import com.ayan.dialer.data.itemsOrEmpty
import com.ayan.dialer.domain.SimPreference
import com.ayan.dialer.recorder.CallRecorder
import com.ayan.dialer.ui.island.CallIsland
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch

/** Manual dependency wiring: one instance of each, shared by the whole app. */
class AppContainer(context: Context) {
    val appScope: CoroutineScope = MainScope()
    val prefs = AppPrefs(context)
    val permissions = AppPermissions(context)

    val sims = Sims(context)
    val blocked = BlockedNumbers(context)

    val contacts: ContactsRepository = AndroidContactsRepository(context, permissions.contacts, appScope)
    val callLog: CallLogRepository = AndroidCallLogRepository(context, permissions.callLog, appScope)

    /** Places calls through Telecom as the default phone app, or hands them to the system phone app. */
    val callLauncher: CallLauncher = PhoneCallLauncher(context, SystemDialerHandoff(context), sims::videoHandle) { number ->
        SimPreference.contactFor(number, contacts.contacts.value.itemsOrEmpty())
            ?.let { prefs.simFor(it.id) }
            ?.let(sims::handleFor)
    }

    /** One buzz when a call connects, two when it ends. */
    private val buzzRule = BuzzRule()
    private val callVibrator = CallVibrator(context)

    /** The one call state, fed by [DialerInCallService] (and the pretend phone in debug builds). */
    val callState = CallStateHolder(appScope, onChange = { before, after -> buzzRule.onChange(before, after)?.takeIf { prefs.settings.value.callVibration }?.let(callVibrator::play) })

    /** Debug builds only: the pretend phone that drives the call screens for testing. */
    val sampleCalls = SampleCallDriver(callState, appScope)

    /** The bound InCallService while it has calls; set and cleared by the service itself. */
    @Volatile var inCall: CallActions? = null

    /** Where the call screens' buttons go: the real calls, or the pretend one in debug builds. */
    val callActions: CallActions = CallActionsRouter({ inCall }, sampleCalls.takeIf { BuildConfig.DEBUG })

    /** The pill around the camera hole during a call (Settings > Call island). */
    val island = CallIsland(context, callState.state, prefs.settings, callActions, appScope)

    /** An ACTION_DIAL the app was opened with, waiting for the dialpad to show it. */
    val pendingDial = MutableStateFlow<DialRequest?>(null)

    /** Call recorder (the :recorder module). Records only when Record is pressed on the call screen. */
    val recorder = CallRecorder(context)

    /** Saved recordings, newest first; read again whenever one is saved or deleted. */
    val recordings: StateFlow<List<CallRecorder.Recording>> = recorder.changes
        .map { withContext(Dispatchers.IO) { if (BuildConfig.RECORDING) recorder.recordings() else emptyList() } }
        .stateIn(appScope, SharingStarted.Lazily, emptyList())

    /** Deletes recordings older than "Keep recordings" (nothing with Forever). Called on resume. */
    fun cleanUpRecordings() {
        // The version without recording never touches recordings the full version left behind.
        if (!BuildConfig.RECORDING) return
        appScope.launch(Dispatchers.IO) { recorder.deleteExpired() }
    }

    init {
        island.start()
        // A recording never outlives its call.
        appScope.launch {
            callState.state.collect { if (it is CallState.Idle || it is CallState.Ended) recorder.stop() }
        }
    }
}

/** "Open the dialpad", with the number from a tel: link if there was one. */
class DialRequest(val number: String?)

class DialerApp : Application(), CallRecorder.Owner {
    val container by lazy { AppContainer(this) }
    override val callRecorder: CallRecorder get() = container.recorder
}
