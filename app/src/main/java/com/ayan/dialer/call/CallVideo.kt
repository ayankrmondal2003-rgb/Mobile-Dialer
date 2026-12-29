package com.ayan.dialer.call

/** Switching a voice call to video needs the other person's yes. */
enum class VideoRequest { None, Sent, Received }

/** Why video didn't start, shown on the call screen for a few seconds. */
enum class VideoProblem { Declined, NoAnswer, Failed, Camera }

/** The operator video part of a call (ViLTE), in plain values. Sizes are pixels, 0 when not known. */
data class CallVideo(
    /** This phone's camera is being sent. */
    val sending: Boolean = false,
    /** The other person's video is coming in. */
    val receiving: Boolean = false,
    val paused: Boolean = false,
    /** Both phones and the network say this voice call can switch to video. */
    val canStart: Boolean = false,
    val request: VideoRequest = VideoRequest.None,
    val problem: VideoProblem? = null,
    val peerWidth: Int = 0,
    val peerHeight: Int = 0,
    val cameraWidth: Int = 0,
    val cameraHeight: Int = 0,
) {
    val on: Boolean get() = sending || receiving

    /** Width / height of their picture; an upright phone until the network says. */
    val peerRatio: Float get() = if (peerWidth > 0 && peerHeight > 0) peerWidth.toFloat() / peerHeight else 3f / 4f

    /** Width / height of the own picture. Cameras report their size lying on the side. */
    fun previewRatio(upright: Boolean): Float {
        if (cameraWidth <= 0 || cameraHeight <= 0) return if (upright) 3f / 4f else 4f / 3f
        val long = maxOf(cameraWidth, cameraHeight).toFloat()
        val short = minOf(cameraWidth, cameraHeight).toFloat()
        return if (upright) short / long else long / short
    }
}

object VideoRules {
    /**
     * Whether a change the other phone asks for needs the owner's yes. Anything that could turn
     * this camera on does; going back to voice, or pausing, doesn't.
     */
    fun needsConsent(sendingNow: Boolean, videoNow: Boolean, wantsVideo: Boolean, wantsOurCamera: Boolean): Boolean =
        wantsVideo && (!videoNow || (wantsOurCamera && !sendingNow))

    /**
     * The SIM for a video call: the contact's own when it can do video, else the only one that can,
     * else null so Android picks.
     */
    fun simFor(preferred: String?, capable: List<String>): String? =
        preferred?.takeIf { it in capable } ?: capable.singleOrNull()
}
