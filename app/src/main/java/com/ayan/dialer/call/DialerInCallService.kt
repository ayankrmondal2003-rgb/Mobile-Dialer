package com.ayan.dialer.call

import com.ayan.dialer.data.Announce
import com.ayan.dialer.data.IslandStyle
import android.view.Surface
import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.os.Build
import android.os.OutcomeReceiver
import android.os.SystemClock
import android.provider.ContactsContract
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.CallEndpoint
import android.telecom.CallEndpointException
import android.telecom.DisconnectCause
import android.telecom.InCallService
import android.telecom.PhoneAccountHandle
import android.telecom.PhoneAccountSuggestion
import android.telecom.TelecomManager
import android.telecom.VideoProfile
import androidx.annotation.RequiresApi
import com.ayan.dialer.DialerApp
import com.ayan.dialer.R
import com.ayan.dialer.model.HiddenNumber
import com.ayan.dialer.ui.call.CallActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Telecom binds this service while Dialer is the default phone app and there is a call. It is the
 * only place real calls are seen: it turns them into [CallEvent.Sync] for [CallStateHolder], keeps
 * the call notification up to date, and carries out [CallActions] from the screens.
 *
 * It never ends, rejects, reroutes or holds back a call on its own; emergency calls are shown like
 * any other and only the user's own taps act on them. Telecom plays the ringtone (this service
 * does not declare IN_CALL_SERVICE_RINGING). Nothing about a call is logged.
 */
class DialerInCallService : InCallService(), CallActions {
    private val container get() = (application as DialerApp).container
    private val scope = MainScope()
    private lateinit var notifications: CallNotifications
    private lateinit var flip: FlipToSilence
    private lateinit var announcer: CallAnnouncer
    /** The ringing call the caller announcement was started (or skipped) for. */
    private var announced: Call? = null

    private val calls = mutableListOf<Call>()
    private val parties = mutableMapOf<Call, CallParty>()
    private val connectedAt = mutableMapOf<Call, Long>()
    private val simHandles = mutableMapOf<Call, List<PhoneAccountHandle>>()
    private val simLabels = mutableMapOf<Call, Pair<PhoneAccountHandle?, String?>>()
    private val videos = mutableMapOf<Call, VideoLink>()
    /** Calls whose video has already moved the sound to the loudspeaker. */
    private val loudForVideo = mutableSetOf<Call>()
    private var videoScreen = VideoScreen()
    private var foreground: Call? = null
    private var background: Call? = null
    /** "End call and answer": the ringing call to answer once the current one has ended. */
    private var answerWhenFree: Call? = null

    // Android 14+: audio comes from call endpoints. Older versions use CallAudioState.
    private var endpoint: CallEndpoint? = null
    private var endpoints: List<CallEndpoint> = emptyList()
    private var muted = false

    private val callback = object : Call.Callback() {
        override fun onStateChanged(call: Call, state: Int) = publish()
        override fun onDetailsChanged(call: Call, details: Call.Details) {
            // The network's caller name can come after the call was added.
            parties[call]?.let { parties[call] = it.withNetworkName(details) }
            publish()
        }
        override fun onVideoCallChanged(call: Call, videoCall: VideoCall?) = publish()
        override fun onParentChanged(call: Call, parent: Call?) = publish()
        override fun onChildrenChanged(call: Call, children: List<Call>) = publish()
        override fun onConferenceableCallsChanged(call: Call, conferenceableCalls: List<Call>) = publish()
    }

    override fun onCreate() {
        super.onCreate()
        notifications = CallNotifications(this) { container.prefs.settings.value.island == IslandStyle.Chip }
        flip = FlipToSilence(this, ::silence)
        announcer = CallAnnouncer(this)
    }

    override fun onDestroy() {
        // Telecom let go: no calls are left, or another app became the phone app mid-call. Either
        // way this app no longer has a call to show.
        videos.values.forEach { it.release() }
        videos.clear()
        container.inCall = null
        container.callState.dispatch(CallEvent.Reset)
        notifications.cancel()
        flip.stop()
        announcer.stop()
        scope.cancel()
        super.onDestroy()
    }

    override fun onCallAdded(call: Call) {
        calls += call
        call.registerCallback(callback)
        val party = partyOf(call)
        parties[call] = party
        videos[call] = VideoLink(this, call, { party.number.isNotBlank() && isEmergency(party.number) }, ::publish)
        container.inCall = this
        if (Build.VERSION.SDK_INT >= 34) readAudio()
        lookUpContact(call, party.number)
        publish()
        // A call inside a conference shows as part of it, not on its own.
        if (call.parent != null) return
        // Incoming calls show through the full-screen notification: as a banner while the phone is
        // in use, full screen when it's locked or asleep. Everything else opens the call screen.
        // This also runs for calls already going on when Telecom binds again after the app restarted.
        if (call.details.state != Call.STATE_RINGING || !notifications.canRingThrough()) CallActivity.start(this)
    }

    /** Telecom asks for the call screen (for example from the system's own "return to call"). */
    override fun onBringToForeground(showDialpad: Boolean) = CallActivity.start(this)

    override fun onCallRemoved(call: Call) {
        call.unregisterCallback(callback)
        calls -= call
        parties -= call
        connectedAt -= call
        simHandles -= call
        simLabels -= call
        videos.remove(call)?.release()
        loudForVideo -= call
        publish()
        if (calls.isEmpty()) container.inCall = null
    }

    // ---------------------------------------------------------------- state

    private fun publish() {
        answerWhenFreeIfReady()
        // Calls inside a conference are shown through the conference call.
        val snapshots = calls.filter { it.parent == null }.map { it to snapshot(it) }
        val shown = CallReducer.pickForeground(snapshots) { it.second.phase }
        foreground = shown?.first
        val behind = CallReducer.pickForeground(snapshots.filter { it !== shown && it.second.phase != CallSnapshot.Phase.Ended }) { it.second.phase }
        background = behind?.first
        val call = shown?.second
        // An ended call shows its "ended" moment; CallStateHolder then goes back to no call.
        container.callState.dispatch(CallEvent.Sync(call, audio(), behind?.second))
        notifications.show(call)
        videos.forEach { (which, link) -> link.show(which === foreground, videoScreen) }
        useSpeakerForVideo(call)
        helpWhileRinging(call, onAnotherCall = behind != null)
    }

    /** "Flip to silence" and "Caller ID announcement" (Settings), only while a call rings. */
    private fun helpWhileRinging(shown: CallSnapshot?, onAnotherCall: Boolean) {
        val call = foreground
        if (call == null || shown?.phase != CallSnapshot.Phase.Ringing) {
            flip.stop()
            announcer.stop()
            announced = null
            return
        }
        val settings = container.prefs.settings.value
        if (settings.flipToSilence) flip.start()
        if (announced === call) return
        announcer.stop()
        announced = call
        if (onAnotherCall || settings.announce == Announce.Never) return
        scope.launch {
            // Time for the contact, or the network's name, to be found.
            delay(ANNOUNCE_AFTER_MILLIS)
            if (announced !== call || foreground !== call) return@launch
            parties[call]?.let { announcer.start(CallerText.spoken(resources, it), settings.announce) }
        }
    }

    /** A video call is held away from the ear, so its sound moves to the loudspeaker once. */
    private fun useSpeakerForVideo(shown: CallSnapshot?) {
        val call = foreground ?: return
        if (shown?.phase != CallSnapshot.Phase.Active) return
        if (!shown.video.on) loudForVideo -= call
        else if (loudForVideo.add(call) && audio().route == AudioRoute.Earpiece) setRoute(AudioRoute.Speaker)
    }

    private fun snapshot(call: Call): CallSnapshot {
        val details = call.details
        val phase = when (details.state) {
            Call.STATE_RINGING, Call.STATE_SIMULATED_RINGING -> CallSnapshot.Phase.Ringing
            Call.STATE_SELECT_PHONE_ACCOUNT -> CallSnapshot.Phase.ChoosingSim
            Call.STATE_ACTIVE, Call.STATE_AUDIO_PROCESSING -> CallSnapshot.Phase.Active
            Call.STATE_HOLDING -> CallSnapshot.Phase.Holding
            Call.STATE_DISCONNECTING, Call.STATE_DISCONNECTED -> CallSnapshot.Phase.Ended
            else -> CallSnapshot.Phase.Dialing // NEW, DIALING, CONNECTING, PULLING_CALL
        }
        val live = phase == CallSnapshot.Phase.Active || phase == CallSnapshot.Phase.Holding
        val since = if (live) connectedAt.getOrPut(call) { elapsedFromWall(details.connectTimeMillis) } else connectedAt[call] ?: 0L
        val conference = details.hasProperty(Call.Details.PROPERTY_CONFERENCE)
        return CallSnapshot(
            party = if (conference) CallParty("", conferenceSize = call.children.size) else parties[call] ?: partyOf(call),
            phase = phase,
            connectedAt = since,
            canHold = details.can(Call.Details.CAPABILITY_HOLD) || phase == CallSnapshot.Phase.Holding,
            simChoices = if (phase == CallSnapshot.Phase.ChoosingSim) simChoices(call) else emptyList(),
            endCause = if (details.state == Call.STATE_DISCONNECTED) endCause(details.disconnectCause) else EndCause.Local.takeIf { phase == CallSnapshot.Phase.Ended },
            sim = simLabel(call),
            canAddCall = live && canAddCall(),
            canMerge = phase == CallSnapshot.Phase.Active &&
                (call.conferenceableCalls.isNotEmpty() || details.can(Call.Details.CAPABILITY_MERGE_CONFERENCE)),
            video = if (conference) CallVideo() else videos[call]?.snapshot() ?: CallVideo(),
        )
    }

    /** "SIM 1" when the phone has two SIMs; looked up again only when the call's account changes. */
    private fun simLabel(call: Call): String? {
        val handle = call.details.accountHandle
        simLabels[call]?.let { (known, label) -> if (known == handle) return label }
        return container.sims.labelFor(handle).also { simLabels[call] = handle to it }
    }

    /** Telecom's connect time is wall-clock; the screens count from SystemClock.elapsedRealtime(). */
    private fun elapsedFromWall(wallMillis: Long): Long {
        val now = SystemClock.elapsedRealtime()
        if (wallMillis <= 0) return now
        return (now - (System.currentTimeMillis() - wallMillis)).coerceIn(1, now)
    }

    private fun endCause(cause: DisconnectCause?) = when (cause?.code) {
        DisconnectCause.LOCAL -> EndCause.Local
        DisconnectCause.REMOTE -> EndCause.Remote
        DisconnectCause.REJECTED -> EndCause.Rejected
        DisconnectCause.MISSED -> EndCause.Missed
        DisconnectCause.BUSY -> EndCause.Busy
        DisconnectCause.ERROR -> EndCause.Error
        else -> EndCause.Other
    }

    /**
     * The number and Telecom's contact name, straight away; [lookUpContact] adds the photo and
     * label. A withheld number stays blank, and says why ([CallParty.hidden]).
     */
    private fun partyOf(call: Call): CallParty {
        val details = call.details
        val hidden = when (details.handlePresentation) {
            TelecomManager.PRESENTATION_ALLOWED -> null
            TelecomManager.PRESENTATION_RESTRICTED -> HiddenNumber.Private
            TelecomManager.PRESENTATION_PAYPHONE -> HiddenNumber.Payphone
            else -> HiddenNumber.Unknown // UNKNOWN, UNAVAILABLE
        }
        val number = if (hidden == null) details.handle?.schemeSpecificPart.orEmpty() else ""
        return CallParty(
            number,
            details.contactDisplayName?.takeIf { it.isNotBlank() },
            hidden = if (number.isBlank()) hidden ?: HiddenNumber.Unknown else null,
        ).withNetworkName(details)
    }

    private fun CallParty.withNetworkName(details: Call.Details) =
        withNetworkName(details.callerDisplayName.takeIf { container.prefs.settings.value.networkNames }, details.callerDisplayNamePresentation == TelecomManager.PRESENTATION_ALLOWED)

    private fun lookUpContact(call: Call, number: String) {
        if (number.isBlank() || checkSelfPermission(Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) return
        scope.launch {
            val found = withContext(Dispatchers.IO) { findContact(number) } ?: return@launch
            if (call in calls) {
                parties[call] = found.copy(networkName = parties[call]?.networkName)
                publish()
            }
        }
    }

    private fun findContact(number: String): CallParty? {
        val uri = ContactsContract.PhoneLookup.CONTENT_FILTER_URI.buildUpon().appendPath(number).build()
        val projection = arrayOf(
            ContactsContract.PhoneLookup.DISPLAY_NAME,
            ContactsContract.PhoneLookup.PHOTO_URI,
            ContactsContract.PhoneLookup.TYPE,
            ContactsContract.PhoneLookup.LABEL,
        )
        return try {
            contentResolver.query(uri, projection, null, null, null)?.use { c ->
                if (!c.moveToFirst()) return null
                val label = ContactsContract.CommonDataKinds.Phone.getTypeLabel(resources, c.getInt(2), c.getString(3)).toString()
                CallParty(number, c.getString(0), label, c.getString(1))
            }
        } catch (_: SecurityException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    private fun simChoices(call: Call): List<SimChoice> {
        val extras = call.details.extras
        val suggested = extras?.getParcelableArrayList(Call.EXTRA_SUGGESTED_PHONE_ACCOUNTS, PhoneAccountSuggestion::class.java)
            ?.map { it.phoneAccountHandle }
        @Suppress("DEPRECATION") // Fallback for an older Telecom that only sends the plain list.
        val handles = suggested ?: extras?.getParcelableArrayList(Call.AVAILABLE_PHONE_ACCOUNTS, PhoneAccountHandle::class.java).orEmpty()
        simHandles[call] = handles
        val telecom = getSystemService(TelecomManager::class.java)
        return handles.mapIndexed { i, handle ->
            val label = try {
                telecom.getPhoneAccount(handle)?.label?.toString()
            } catch (_: SecurityException) {
                null
            }
            SimChoice(i.toString(), label?.takeIf { it.isNotBlank() } ?: getString(R.string.call_sim_number, i + 1))
        }
    }

    // ---------------------------------------------------------------- audio

    private fun audio(): AudioSnapshot = if (Build.VERSION.SDK_INT >= 34) endpointAudio() else legacyAudio()

    @RequiresApi(34)
    private fun endpointAudio(): AudioSnapshot =
        audioFrom(endpoint?.let { routeOf(it) }, endpoints.mapNotNull { routeOf(it) }.toSet(), muted, legacyAudio())

    @RequiresApi(34)
    private fun routeOf(e: CallEndpoint) = when (e.endpointType) {
        CallEndpoint.TYPE_EARPIECE -> AudioRoute.Earpiece
        CallEndpoint.TYPE_SPEAKER -> AudioRoute.Speaker
        CallEndpoint.TYPE_WIRED_HEADSET -> AudioRoute.Wired
        CallEndpoint.TYPE_BLUETOOTH -> AudioRoute.Bluetooth
        else -> null
    }

    @Suppress("DEPRECATION") // The only audio API before Android 14, and the fallback after it: see audioFrom().
    private fun legacyAudio(): AudioSnapshot {
        val state = callAudioState ?: return AudioSnapshot()
        val mask = state.supportedRouteMask
        val routes = buildSet {
            if (mask and CallAudioState.ROUTE_EARPIECE != 0) add(AudioRoute.Earpiece)
            if (mask and CallAudioState.ROUTE_SPEAKER != 0) add(AudioRoute.Speaker)
            if (mask and CallAudioState.ROUTE_WIRED_HEADSET != 0) add(AudioRoute.Wired)
            if (mask and CallAudioState.ROUTE_BLUETOOTH != 0) add(AudioRoute.Bluetooth)
        }
        val route = when (state.route) {
            CallAudioState.ROUTE_SPEAKER -> AudioRoute.Speaker
            CallAudioState.ROUTE_WIRED_HEADSET -> AudioRoute.Wired
            CallAudioState.ROUTE_BLUETOOTH -> AudioRoute.Bluetooth
            else -> AudioRoute.Earpiece
        }
        return AudioSnapshot(state.isMuted, route, routes)
    }

    /**
     * Android 14+: the endpoint callbacks only report changes, so read where the audio is now when
     * a call arrives (this matters when Telecom binds again after the app restarted mid-call).
     */
    @RequiresApi(34)
    private fun readAudio() {
        if (endpoint == null) {
            endpoint = try {
                currentCallEndpoint
            } catch (_: RuntimeException) {
                null
            }
        }
        @Suppress("DEPRECATION") // The only way to read the mute state now rather than on change.
        callAudioState?.let { muted = it.isMuted }
    }

    @Deprecated("Newer versions also use the endpoint callbacks below, but those can be missing: see audioFrom().")
    override fun onCallAudioStateChanged(audioState: CallAudioState?) = publish()

    @RequiresApi(34)
    override fun onCallEndpointChanged(callEndpoint: CallEndpoint) {
        endpoint = callEndpoint
        publish()
    }

    @RequiresApi(34)
    override fun onAvailableCallEndpointsChanged(availableEndpoints: List<CallEndpoint>) {
        endpoints = availableEndpoints
        publish()
    }

    override fun onMuteStateChanged(isMuted: Boolean) {
        muted = isMuted
        publish()
    }

    // ---------------------------------------------------------------- actions

    private fun ringing() = calls.firstOrNull { it.details.state == Call.STATE_RINGING }

    override fun answer() {
        ringing()?.answer(VideoProfile.STATE_AUDIO_ONLY)
    }

    override fun answerWithVideo() {
        ringing()?.answer(VideoProfile.STATE_BIDIRECTIONAL)
    }

    private fun shownVideo() = foreground?.let { videos[it] }

    override fun startVideo() { shownVideo()?.start() }
    override fun stopVideo() { shownVideo()?.stop() }
    override fun acceptVideo() { shownVideo()?.accept() }
    override fun refuseVideo() { shownVideo()?.refuse() }
    override fun switchCamera() { shownVideo()?.switchCamera() }

    override fun videoSurface(which: VideoSurface, surface: Surface, alive: Boolean) {
        // A new screen can bring its surface before the old one takes its own away.
        fun next(now: Surface?) = if (alive) surface else now.takeIf { it !== surface }
        videoScreen = when (which) {
            VideoSurface.Remote -> videoScreen.copy(remote = next(videoScreen.remote))
            VideoSurface.Preview -> videoScreen.copy(preview = next(videoScreen.preview))
        }
        publish()
    }

    override fun videoScreen(visible: Boolean, rotation: Int) {
        videoScreen = videoScreen.copy(visible = visible, rotation = rotation)
        publish()
    }

    override fun decline() {
        ringing()?.reject(Call.REJECT_REASON_DECLINED)
    }

    override fun hangUp() {
        val call = foreground ?: return
        if (call.details.state == Call.STATE_RINGING) call.reject(Call.REJECT_REASON_DECLINED) else call.disconnect()
    }

    override fun toggleMute() = setMuted(!audio().muted)

    override fun setRoute(route: AudioRoute) {
        if (Build.VERSION.SDK_INT >= 34) {
            // On a received call Telecom may never have sent the list: ask the older way instead.
            val target = endpoints.firstOrNull { routeOf(it) == route } ?: return setLegacyRoute(route)
            requestCallEndpointChange(target, mainExecutor, object : OutcomeReceiver<Void, CallEndpointException> {
                override fun onResult(result: Void?) = Unit
                override fun onError(error: CallEndpointException) {
                    if (error.code == CallEndpointException.ERROR_ENDPOINT_DOES_NOT_EXIST) setLegacyRoute(route)
                }
            })
        } else {
            setLegacyRoute(route)
        }
    }

    @Suppress("DEPRECATION") // See legacyAudio().
    private fun setLegacyRoute(route: AudioRoute) = setAudioRoute(
        when (route) {
            AudioRoute.Earpiece -> CallAudioState.ROUTE_EARPIECE
            AudioRoute.Speaker -> CallAudioState.ROUTE_SPEAKER
            AudioRoute.Wired -> CallAudioState.ROUTE_WIRED_HEADSET
            AudioRoute.Bluetooth -> CallAudioState.ROUTE_BLUETOOTH
        },
    )

    override fun toggleHold() {
        val call = foreground ?: return
        when (call.details.state) {
            Call.STATE_HOLDING -> call.unhold()
            Call.STATE_ACTIVE -> if (call.details.can(Call.Details.CAPABILITY_HOLD)) call.hold()
            else -> Unit // Only a live or held call can change.
        }
    }

    // Lint only knows the MODIFY_PHONE_STATE route; the TelecomManager docs also allow the app that
    // holds the dialer role, which is the only time this service is bound.
    @SuppressLint("MissingPermission")
    override fun silence() {
        announcer.stop()
        try {
            getSystemService(TelecomManager::class.java).silenceRinger()
        } catch (_: SecurityException) {
            // Not the default phone app any more: nothing to silence.
        }
    }

    override fun playDtmf(digit: Char) {
        val call = foreground?.takeIf { it.details.state == Call.STATE_ACTIVE } ?: return
        call.playDtmfTone(digit)
        scope.launch {
            delay(150)
            call.stopDtmfTone()
        }
    }

    override fun declineWithMessage(text: String) {
        ringing()?.reject(true, text)
    }

    override fun blockAndDecline() {
        val call = ringing() ?: return
        val number = parties[call]?.number.orEmpty()
        call.reject(Call.REJECT_REASON_UNWANTED)
        if (number.isNotBlank()) scope.launch(Dispatchers.IO) { container.blocked.block(number) }
    }

    override fun swap() {
        val call = background ?: return
        if (call.details.state == Call.STATE_HOLDING) call.unhold()
    }

    override fun endAndAnswer() {
        val ringing = ringing() ?: return
        val current = calls.firstOrNull { it !== ringing && it.parent == null && it.details.state in BUSY }
        if (current == null) {
            ringing.answer(VideoProfile.STATE_AUDIO_ONLY)
            return
        }
        // Answer only once the current call has really ended, so the network never sees two
        // live calls (it would hold the first one instead).
        answerWhenFree = ringing
        current.disconnect()
    }

    private fun answerWhenFreeIfReady() {
        val ringing = answerWhenFree ?: return
        if (ringing !in calls || ringing.details.state != Call.STATE_RINGING) {
            answerWhenFree = null
        } else if (calls.none { it !== ringing && it.parent == null && it.details.state in BUSY }) {
            answerWhenFree = null
            ringing.answer(VideoProfile.STATE_AUDIO_ONLY)
        }
    }

    override fun merge() {
        val call = foreground ?: return
        val other = background
        when {
            other != null && other in call.conferenceableCalls -> call.conference(other)
            call.details.can(Call.Details.CAPABILITY_MERGE_CONFERENCE) -> call.mergeConference()
        }
    }

    override fun chooseSim(id: String) {
        val call = foreground ?: return
        val handle = simHandles[call]?.getOrNull(id.toIntOrNull() ?: return) ?: return
        call.phoneAccountSelected(handle, false)
    }

    private companion object {
        const val ANNOUNCE_AFTER_MILLIS = 1_200L
        /** States in which a call still holds the line. */
        val BUSY = setOf(Call.STATE_ACTIVE, Call.STATE_DIALING, Call.STATE_CONNECTING, Call.STATE_DISCONNECTING)
    }
}
