package com.ayan.dialer.call

import android.view.Surface

/** The two pictures of a video call. */
enum class VideoSurface { Remote, Preview }

/** What the call screens and notifications can ask of the call that is showing. */
interface CallActions {
    fun answer()
    fun decline()
    fun hangUp()
    fun toggleMute()
    fun setRoute(route: AudioRoute)
    fun toggleHold()
    /** Stops the ringtone; the call keeps ringing silently. */
    fun silence()
    fun playDtmf(digit: Char)
    fun chooseSim(id: String)
    /** Declines the ringing call and texts [text] back through the SMS app ("Quick reply"). */
    fun declineWithMessage(text: String)
    /** Adds the ringing number to Android's blocked list and declines it as unwanted. */
    fun blockAndDecline()
    /** Brings the call in the background back; Telecom holds the current one. */
    fun swap()
    /** Call waiting: ends the call you're on, then answers the ringing one. */
    fun endAndAnswer()
    /** Joins the current call and the one in the background into a conference. */
    fun merge()

    // Operator video calls (ViLTE).
    /** Answers with both videos on; [answer] always answers with voice only. */
    fun answerWithVideo() = Unit
    /** Asks the other person to switch this voice call to video. */
    fun startVideo() = Unit
    fun stopVideo() = Unit
    /** The answer to the other person asking to switch to video. */
    fun acceptVideo() = Unit
    fun refuseVideo() = Unit
    fun switchCamera() = Unit
    /** A place to draw a picture came ([alive]) or went. */
    fun videoSurface(which: VideoSurface, surface: Surface, alive: Boolean) = Unit
    /** Whether the call screen is showing, and how far the display is turned (degrees). */
    fun videoScreen(visible: Boolean, rotation: Int) = Unit
}

/**
 * Sends each action to the real calls when [DialerInCallService] has any, otherwise to [pretend]
 * (the debug-only pretend phone), or nowhere.
 */
class CallActionsRouter(
    private val real: () -> CallActions?,
    private val pretend: CallActions?,
) : CallActions {
    private val target: CallActions? get() = real() ?: pretend

    override fun answer() { target?.answer() }
    override fun decline() { target?.decline() }
    override fun hangUp() { target?.hangUp() }
    override fun toggleMute() { target?.toggleMute() }
    override fun setRoute(route: AudioRoute) { target?.setRoute(route) }
    override fun toggleHold() { target?.toggleHold() }
    override fun silence() { target?.silence() }
    override fun playDtmf(digit: Char) { target?.playDtmf(digit) }
    override fun chooseSim(id: String) { target?.chooseSim(id) }
    override fun declineWithMessage(text: String) { target?.declineWithMessage(text) }
    override fun blockAndDecline() { target?.blockAndDecline() }
    override fun swap() { target?.swap() }
    override fun endAndAnswer() { target?.endAndAnswer() }
    override fun merge() { target?.merge() }
    override fun answerWithVideo() { target?.answerWithVideo() }
    override fun startVideo() { target?.startVideo() }
    override fun stopVideo() { target?.stopVideo() }
    override fun acceptVideo() { target?.acceptVideo() }
    override fun refuseVideo() { target?.refuseVideo() }
    override fun switchCamera() { target?.switchCamera() }
    override fun videoSurface(which: VideoSurface, surface: Surface, alive: Boolean) { target?.videoSurface(which, surface, alive) }
    override fun videoScreen(visible: Boolean, rotation: Int) { target?.videoScreen(visible, rotation) }
}
