package com.ayan.dialer.call

import com.ayan.dialer.model.HiddenNumber

/**
 * Who is on the other end. [name] is the contact's name, null for numbers not in contacts.
 * [number] is blank when the caller's number is [hidden], and for a conference.
 */
data class CallParty(
    val number: String,
    val name: String? = null,
    val label: String? = null,
    val photoUri: String? = null,
    val hidden: HiddenNumber? = null,
    /** The caller's name as the network sends it (caller ID name), for numbers not in contacts. */
    val networkName: String? = null,
    /** Null when this isn't a conference call; else how many people are in it (0 if not known). */
    val conferenceSize: Int? = null,
) {
    val isConference: Boolean get() = conferenceSize != null

    /** The name on screen is the network's, not one from the owner's contacts, and is labelled so. */
    val isNamedByNetwork: Boolean get() = !isConference && name == null && networkName != null

    /**
     * Takes the caller name the network reports now, which can arrive after the call started
     * ringing. An empty report keeps the name already known; one that may not be shown
     * ([allowed] false) removes it; a bare number isn't a name.
     */
    fun withNetworkName(reported: String?, allowed: Boolean): CallParty {
        val text = reported?.trim().orEmpty()
        return when {
            text.isEmpty() -> this
            !allowed -> copy(networkName = null)
            text.none { it.isLetter() } -> this
            else -> copy(networkName = text)
        }
    }
}

/** Where call audio is playing. */
enum class AudioRoute { Earpiece, Speaker, Wired, Bluetooth }

/** A SIM the user can place a call with, when Android asks which one to use. */
data class SimChoice(val id: String, val label: String)

/**
 * The one call state the whole app observes. [DialerInCallService] turns what Telecom reports into
 * [CallEvent.Sync] events for [CallStateHolder]; the UI only reads the state and sends user actions.
 */
sealed interface CallState {
    data object Idle : CallState
    data class Ringing(
        val party: CallParty,
        val sim: String? = null,
        /** The call you're already on, when this one is call waiting. */
        val other: CallParty? = null,
        /** The caller offers video. */
        val video: Boolean = false,
    ) : CallState
    data class Dialing(
        val party: CallParty,
        /** Not empty while Android waits for the user to pick a SIM for this call. */
        val simChoices: List<SimChoice> = emptyList(),
        val sim: String? = null,
        val video: Boolean = false,
        /** Mute and speaker can be set before the other side picks up. */
        val audio: AudioSnapshot = AudioSnapshot(),
    ) : CallState
    data class Active(
        val party: CallParty,
        /** SystemClock.elapsedRealtime() when the call connected. */
        val connectedAt: Long,
        val muted: Boolean = false,
        val route: AudioRoute = AudioRoute.Earpiece,
        val routes: Set<AudioRoute> = setOf(AudioRoute.Earpiece, AudioRoute.Speaker),
        val onHold: Boolean = false,
        val canHold: Boolean = false,
        /** The SIM this call uses ("SIM 1"), when known. */
        val sim: String? = null,
        val canAddCall: Boolean = false,
        /** A second call in the background (usually on hold), which "Swap" brings back. */
        val other: CallParty? = null,
        /** The two calls can be joined into a conference. */
        val canMerge: Boolean = false,
        val video: CallVideo = CallVideo(),
    ) : CallState {
        val speaker: Boolean get() = route == AudioRoute.Speaker
    }
    data class Ended(val party: CallParty, val reason: EndReason, val wasConnected: Boolean) : CallState
}

val CallState.party: CallParty?
    get() = when (this) {
        CallState.Idle -> null
        is CallState.Ringing -> party
        is CallState.Dialing -> party
        is CallState.Active -> party
        is CallState.Ended -> party
    }

/** Mute and audio route while a call is being placed or going on; null when there is nothing to set. */
val CallState.audio: AudioSnapshot?
    get() = when (this) {
        is CallState.Dialing -> audio
        is CallState.Active -> AudioSnapshot(muted, route, routes)
        else -> null
    }

/**
 * Whether the screen turns off while the proximity sensor is covered. Earpiece calls: a cheek can't
 * press buttons (but not on video calls, which are looked at). Ringing (pocket mode): a pocket can't answer or decline; it keeps ringing.
 */
val CallState.screenOffWhenCovered: Boolean
    get() = when (this) {
        is CallState.Ringing -> true
        is CallState.Dialing -> simChoices.isEmpty() && !video && audio.route == AudioRoute.Earpiece
        is CallState.Active -> route == AudioRoute.Earpiece && !video.on
        CallState.Idle, is CallState.Ended -> false
    }

enum class EndReason { Hangup, Declined, RemoteHangup, Missed, Failed }

/** Why Telecom says a call ended (android.telecom.DisconnectCause, without the Android types). */
enum class EndCause { Local, Remote, Rejected, Missed, Busy, Error, Other }

/** What Telecom reports about one call, in plain values. Built by the InCallService. */
data class CallSnapshot(
    val party: CallParty,
    val phase: Phase,
    /** SystemClock.elapsedRealtime() when it connected, or 0 if it never did. */
    val connectedAt: Long = 0L,
    val canHold: Boolean = false,
    val simChoices: List<SimChoice> = emptyList(),
    val endCause: EndCause? = null,
    val sim: String? = null,
    val canAddCall: Boolean = false,
    val canMerge: Boolean = false,
    val video: CallVideo = CallVideo(),
) {
    enum class Phase { Ringing, ChoosingSim, Dialing, Active, Holding, Ended }
}

/** Mute and audio route, the same for every call. */
data class AudioSnapshot(
    val muted: Boolean = false,
    val route: AudioRoute = AudioRoute.Earpiece,
    val routes: Set<AudioRoute> = setOf(AudioRoute.Earpiece, AudioRoute.Speaker),
)

/**
 * Android 14+ reports the sound in two ways. The list of places it can go ([endpointRoutes]) only
 * comes when it changes, so on a received call it can be missing for the whole call. Until it comes,
 * the older report ([state]), which is always sent, decides.
 */
fun audioFrom(endpointRoute: AudioRoute?, endpointRoutes: Set<AudioRoute>, muted: Boolean, state: AudioSnapshot): AudioSnapshot =
    if (endpointRoutes.isEmpty()) state else AudioSnapshot(muted, endpointRoute ?: state.route, endpointRoutes)

sealed interface CallEvent {
    /**
     * Telecom's view: [call] is the call to show (see [CallReducer.pickForeground]), null when there
     * is none; [background] is another live call, if there is one.
     */
    data class Sync(val call: CallSnapshot?, val audio: AudioSnapshot, val background: CallSnapshot? = null) : CallEvent

    // The pretend phone in debug builds (SampleCallDriver) uses these.
    data class IncomingRinging(val party: CallParty) : CallEvent
    data class Dial(val party: CallParty) : CallEvent
    data class Connected(val at: Long) : CallEvent
    data class Answer(val at: Long) : CallEvent
    data object Decline : CallEvent
    data object Hangup : CallEvent
    data object RemoteHangup : CallEvent
    data object ToggleMute : CallEvent
    data object ToggleSpeaker : CallEvent
    data class SelectRoute(val route: AudioRoute) : CallEvent

    /** After the "ended" moment has been shown. */
    data object Clear : CallEvent

    /** Telecom let go of Dialer (another app became the phone app, or no calls are left). */
    data object Reset : CallEvent
}

/** Pure state machine; events that make no sense in the current state are ignored. */
object CallReducer {
    fun reduce(state: CallState, event: CallEvent): CallState = when (event) {
        is CallEvent.Sync -> sync(state, event.call, event.audio, event.background)
        is CallEvent.IncomingRinging -> if (state is CallState.Idle || state is CallState.Ended) CallState.Ringing(event.party) else state
        is CallEvent.Dial -> if (state is CallState.Idle || state is CallState.Ended) CallState.Dialing(event.party) else state
        is CallEvent.Connected -> if (state is CallState.Dialing) CallState.Active(state.party, event.at, state.audio.muted, state.audio.route, state.audio.routes) else state
        is CallEvent.Answer -> if (state is CallState.Ringing) CallState.Active(state.party, event.at) else state
        CallEvent.Decline -> if (state is CallState.Ringing) CallState.Ended(state.party, EndReason.Declined, false) else state
        CallEvent.Hangup -> when (state) {
            is CallState.Dialing -> CallState.Ended(state.party, EndReason.Hangup, false)
            is CallState.Active -> CallState.Ended(state.party, EndReason.Hangup, true)
            is CallState.Ringing -> CallState.Ended(state.party, EndReason.Declined, false)
            else -> state
        }
        CallEvent.RemoteHangup -> when (state) {
            is CallState.Dialing -> CallState.Ended(state.party, EndReason.Failed, false)
            is CallState.Active -> CallState.Ended(state.party, EndReason.RemoteHangup, true)
            is CallState.Ringing -> CallState.Ended(state.party, EndReason.Missed, false)
            else -> state
        }
        CallEvent.ToggleMute -> when (state) {
            is CallState.Dialing -> state.copy(audio = state.audio.copy(muted = !state.audio.muted))
            is CallState.Active -> state.copy(muted = !state.muted)
            else -> state
        }
        CallEvent.ToggleSpeaker -> if (state is CallState.Active) {
            state.copy(route = if (state.speaker) AudioRoute.Earpiece else AudioRoute.Speaker)
        } else state
        is CallEvent.SelectRoute -> when {
            state is CallState.Dialing && event.route in state.audio.routes -> state.copy(audio = state.audio.copy(route = event.route))
            state is CallState.Active && event.route in state.routes -> state.copy(route = event.route)
            else -> state
        }
        CallEvent.Clear -> if (state is CallState.Ended) CallState.Idle else state
        // An ended call keeps its "ended" moment; anything else can't go on without Telecom.
        CallEvent.Reset -> if (state is CallState.Ended) state else CallState.Idle
    }

    private fun sync(state: CallState, call: CallSnapshot?, audio: AudioSnapshot, background: CallSnapshot?): CallState {
        if (call == null) {
            // The call went away without a "disconnected" report: show it as ended.
            val party = state.party ?: return state
            return when (state) {
                is CallState.Ended -> state
                is CallState.Ringing -> CallState.Ended(party, EndReason.Missed, false)
                is CallState.Active -> CallState.Ended(party, EndReason.Hangup, true)
                else -> CallState.Ended(party, EndReason.Hangup, false)
            }
        }
        return when (call.phase) {
            CallSnapshot.Phase.Ringing -> CallState.Ringing(call.party, call.sim, background?.takeIf { it.phase != CallSnapshot.Phase.Ended }?.party, call.video.on)
            CallSnapshot.Phase.Dialing -> CallState.Dialing(call.party, sim = call.sim, video = call.video.on, audio = audio)
            CallSnapshot.Phase.ChoosingSim -> CallState.Dialing(call.party, call.simChoices, call.sim, call.video.on, audio)
            CallSnapshot.Phase.Active, CallSnapshot.Phase.Holding -> CallState.Active(
                party = call.party,
                connectedAt = call.connectedAt.takeIf { it > 0 } ?: (state as? CallState.Active)?.connectedAt ?: 0L,
                muted = audio.muted,
                route = audio.route,
                routes = audio.routes,
                onHold = call.phase == CallSnapshot.Phase.Holding,
                canHold = call.canHold,
                sim = call.sim,
                canAddCall = call.canAddCall,
                other = background?.takeIf { it.phase != CallSnapshot.Phase.Ended }?.party,
                canMerge = call.canMerge && background != null,
                video = call.video,
            )
            CallSnapshot.Phase.Ended -> {
                val wasConnected = call.connectedAt > 0 || state is CallState.Active
                CallState.Ended(call.party, endReason(call.endCause, wasRinging = state is CallState.Ringing, wasConnected), wasConnected)
            }
        }
    }

    /** How the screens and Recents navigation read a Telecom disconnect cause. */
    fun endReason(cause: EndCause?, wasRinging: Boolean, wasConnected: Boolean): EndReason = when (cause) {
        EndCause.Rejected -> EndReason.Declined
        EndCause.Missed -> EndReason.Missed
        EndCause.Local -> if (wasRinging) EndReason.Declined else EndReason.Hangup
        EndCause.Remote -> when {
            wasConnected -> EndReason.RemoteHangup
            wasRinging -> EndReason.Missed
            else -> EndReason.Failed
        }
        EndCause.Busy, EndCause.Error -> if (wasConnected) EndReason.RemoteHangup else EndReason.Failed
        EndCause.Other, null -> if (wasConnected) EndReason.Hangup else if (wasRinging) EndReason.Missed else EndReason.Failed
    }

    /**
     * Which of several calls the screen shows: one that needs an answer first, then one being
     * placed, then the live call, then a held one. Ended calls only when nothing else is left.
     */
    fun <T> pickForeground(calls: List<T>, phase: (T) -> CallSnapshot.Phase): T? =
        calls.minByOrNull { PRIORITY.indexOf(phase(it)) }

    private val PRIORITY = listOf(
        CallSnapshot.Phase.Ringing,
        CallSnapshot.Phase.ChoosingSim,
        CallSnapshot.Phase.Dialing,
        CallSnapshot.Phase.Active,
        CallSnapshot.Phase.Holding,
        CallSnapshot.Phase.Ended,
    )

    /** "02:36", or "1:02:36" after an hour. */
    fun formatDuration(seconds: Long): String {
        val s = seconds.coerceAtLeast(0)
        val h = s / 3600
        val m = (s % 3600) / 60
        val sec = s % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%02d:%02d".format(m, sec)
    }
}
