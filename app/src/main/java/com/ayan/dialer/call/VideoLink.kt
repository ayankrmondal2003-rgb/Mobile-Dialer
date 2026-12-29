package com.ayan.dialer.call

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Handler
import android.os.Looper
import android.telecom.Call
import android.telecom.Connection.VideoProvider
import android.telecom.InCallService.VideoCall
import android.telecom.VideoProfile
import android.view.Surface

/** Where a video call is drawn. Kept by the service, given to the call that is showing. */
data class VideoScreen(
    val visible: Boolean = false,
    /** How far the display is turned, in degrees. */
    val rotation: Int = 0,
    val remote: Surface? = null,
    val preview: Surface? = null,
)

/**
 * The operator video side of one [call]. The phone's own calling system opens the camera, and sends
 * and draws the video; this only says which camera and where to draw. The camera is on only while
 * the call sends video and the call screen is showing.
 */
class VideoLink(
    private val context: Context,
    private val call: Call,
    private val isEmergency: () -> Boolean,
    private val onChange: () -> Unit,
) {
    private val handler = Handler(Looper.getMainLooper())
    private val cameras = context.getSystemService(CameraManager::class.java)
    private val emergency by lazy(isEmergency)

    private var video: VideoCall? = null
    private var request = VideoRequest.None
    private var asked: VideoProfile? = null
    private var problem: VideoProblem? = null
    private var peer = 0 to 0
    private var cameraSize = 0 to 0

    private var front = true
    /** "Stop video" was pressed: the camera goes off at once, whatever the network answers. */
    private var stopped = false
    private var camera: String? = null
    private var cameraReady = false
    private var display: Surface? = null
    private var preview: Surface? = null
    private var rotation = -1
    private var seen = false
    private var pausedByUs = false

    private val giveUp = Runnable {
        if (request == VideoRequest.Received) respond(VideoProfile(VideoProfile.STATE_AUDIO_ONLY)) else fail(VideoProblem.NoAnswer)
    }
    private val forgetProblem = Runnable { problem = null; onChange() }
    // Not every phone reports the camera's size; show the preview anyway.
    private val stopWaitingForSize = Runnable { cameraReady = true; onChange() }

    private val callback = object : VideoCall.Callback() {
        override fun onSessionModifyRequestReceived(videoProfile: VideoProfile) {
            val wants = videoProfile.videoState
            val now = state()
            if (VideoRules.needsConsent(
                    sendingNow = VideoProfile.isTransmissionEnabled(now), videoNow = VideoProfile.isVideo(now),
                    wantsVideo = VideoProfile.isVideo(wants), wantsOurCamera = VideoProfile.isTransmissionEnabled(wants),
                )
            ) {
                asked = videoProfile
                expect(VideoRequest.Received)
                onChange()
            } else {
                video?.sendSessionModifyResponse(videoProfile)
            }
        }

        override fun onSessionModifyResponseReceived(status: Int, requestedProfile: VideoProfile?, responseProfile: VideoProfile?) {
            // Pausing also gets an answer; only a request for video matters here.
            if (request != VideoRequest.Sent) return
            when (status) {
                VideoProvider.SESSION_MODIFY_REQUEST_SUCCESS ->
                    if (responseProfile != null && !VideoProfile.isVideo(responseProfile.videoState)) fail(VideoProblem.Declined) else {
                        // The call's own details say when the video is really on.
                        done()
                        onChange()
                    }
                VideoProvider.SESSION_MODIFY_REQUEST_REJECTED_BY_REMOTE -> fail(VideoProblem.Declined)
                VideoProvider.SESSION_MODIFY_REQUEST_TIMED_OUT -> fail(VideoProblem.NoAnswer)
                else -> fail(VideoProblem.Failed)
            }
        }

        override fun onCallSessionEvent(event: Int) {
            val failed = event == VideoProvider.SESSION_EVENT_CAMERA_FAILURE || event == VideoProvider.SESSION_EVENT_CAMERA_PERMISSION_ERROR
            if (failed && camera != null) fail(VideoProblem.Camera)
        }

        override fun onPeerDimensionsChanged(width: Int, height: Int) {
            peer = width to height
            onChange()
        }

        override fun onCameraCapabilitiesChanged(capabilities: VideoProfile.CameraCapabilities?) {
            if (capabilities != null) cameraSize = capabilities.width to capabilities.height
            handler.removeCallbacks(stopWaitingForSize)
            cameraReady = true
            onChange()
        }

        override fun onVideoQualityChanged(videoQuality: Int) = Unit
        override fun onCallDataUsageChanged(dataUsage: Long) = Unit
    }

    private fun state() = call.details.videoState

    fun snapshot(): CallVideo {
        connect()
        val now = state()
        if (VideoProfile.isVideo(now) && request != VideoRequest.None) done()
        if (!VideoProfile.isTransmissionEnabled(now)) stopped = false
        return CallVideo(
            sending = VideoProfile.isTransmissionEnabled(now) && !stopped,
            receiving = VideoProfile.isReceptionEnabled(now),
            paused = VideoProfile.isPaused(now),
            canStart = video != null && !VideoProfile.isVideo(now) && !emergency &&
                call.details.can(Call.Details.CAPABILITY_SUPPORTS_VT_LOCAL_TX) && call.details.can(Call.Details.CAPABILITY_SUPPORTS_VT_REMOTE_RX),
            request = request,
            problem = problem,
            peerWidth = peer.first, peerHeight = peer.second,
            cameraWidth = cameraSize.first, cameraHeight = cameraSize.second,
        )
    }

    private fun connect() {
        val now = call.videoCall
        if (now === video) return
        video?.unregisterCallback(callback)
        video = now
        camera = null; display = null; preview = null; rotation = -1
        now?.registerCallback(callback, handler)
    }

    /** Gives the call the surfaces to draw on and the camera, or takes them away. Never calls back. */
    fun show(shown: Boolean, screen: VideoScreen) {
        val v = video ?: return
        val now = state()
        val visible = shown && screen.visible
        val live = call.details.state == Call.STATE_ACTIVE
        val sends = VideoProfile.isTransmissionEnabled(now)

        val wantDisplay = screen.remote.takeIf { visible && VideoProfile.isVideo(now) }
        if (wantDisplay !== display) {
            display = wantDisplay
            v.setDisplaySurface(wantDisplay)
        }

        val allowed = context.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        val wantCamera = if (visible && live && sends && !stopped && allowed && screen.preview != null) cameraId() else null
        if (wantCamera != camera) {
            if (preview != null) v.setPreviewSurface(null)
            preview = null
            cameraReady = false
            handler.removeCallbacks(stopWaitingForSize)
            camera = wantCamera
            v.setCamera(wantCamera)
            if (wantCamera != null) {
                v.requestCameraCapabilities()
                handler.postDelayed(stopWaitingForSize, 800)
            }
        }
        val wantPreview = screen.preview.takeIf { camera != null && cameraReady }
        if (wantPreview !== preview) {
            preview = wantPreview
            v.setPreviewSurface(wantPreview)
        }
        if (camera != null && rotation != screen.rotation) {
            rotation = screen.rotation
            v.setDeviceOrientation(rotation)
        }

        // Tell the other phone when the call screen is left, so it doesn't sit on a frozen picture.
        if (!sends) pausedByUs = false
        if (visible) seen = true
        if (live && sends) {
            if (!visible && seen && !pausedByUs && call.details.can(Call.Details.CAPABILITY_CAN_PAUSE_VIDEO)) {
                pausedByUs = true
                v.sendSessionModifyRequest(VideoProfile(now or VideoProfile.STATE_PAUSED))
            } else if (visible && pausedByUs) {
                pausedByUs = false
                v.sendSessionModifyRequest(VideoProfile(now and VideoProfile.STATE_PAUSED.inv()))
            }
        }
    }

    fun start() {
        stopped = false
        if (!VideoProfile.isTransmissionEnabled(state())) {
            expect(VideoRequest.Sent)
            video?.sendSessionModifyRequest(VideoProfile(VideoProfile.STATE_BIDIRECTIONAL))
        }
        onChange()
    }

    /** Back to a voice call, or just this camera off when the call can't go back to voice. */
    fun stop() {
        val now = state()
        stopped = true
        val target = if (call.details.can(Call.Details.CAPABILITY_CANNOT_DOWNGRADE_VIDEO_TO_AUDIO)) {
            now and VideoProfile.STATE_TX_ENABLED.inv()
        } else {
            VideoProfile.STATE_AUDIO_ONLY
        }
        video?.sendSessionModifyRequest(VideoProfile(target))
        onChange()
    }

    fun accept() = asked?.let(::respond) ?: Unit
    fun refuse() = respond(VideoProfile(VideoProfile.STATE_AUDIO_ONLY))

    fun switchCamera() {
        front = !front
        onChange()
    }

    fun release() {
        handler.removeCallbacksAndMessages(null)
        video?.let {
            if (preview != null) it.setPreviewSurface(null)
            if (camera != null) it.setCamera(null)
            if (display != null) it.setDisplaySurface(null)
            it.unregisterCallback(callback)
        }
        video = null
    }

    private fun respond(profile: VideoProfile) {
        if (request != VideoRequest.Received) return
        done()
        video?.sendSessionModifyResponse(profile)
        onChange()
    }

    private fun expect(what: VideoRequest) {
        request = what
        problem = null
        handler.removeCallbacks(giveUp)
        handler.postDelayed(giveUp, REQUEST_MILLIS)
    }

    private fun done() {
        request = VideoRequest.None
        asked = null
        handler.removeCallbacks(giveUp)
    }

    private fun fail(why: VideoProblem) {
        done()
        problem = why
        handler.removeCallbacks(forgetProblem)
        handler.postDelayed(forgetProblem, PROBLEM_MILLIS)
        onChange()
    }

    private fun cameraId(): String? = try {
        val facing = if (front) CameraCharacteristics.LENS_FACING_FRONT else CameraCharacteristics.LENS_FACING_BACK
        val ids = cameras.cameraIdList
        ids.firstOrNull { cameras.getCameraCharacteristics(it).get(CameraCharacteristics.LENS_FACING) == facing } ?: ids.firstOrNull()
    } catch (_: CameraAccessException) {
        null
    }

    private companion object {
        const val REQUEST_MILLIS = 30_000L
        const val PROBLEM_MILLIS = 6_000L
    }
}
