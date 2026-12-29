package com.ayan.dialer.call

import com.ayan.dialer.call.CallReducer.reduce
import com.ayan.dialer.call.CallSnapshot.Phase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Operator video calls: what the screens are told, and what may turn the camera on. */
class CallVideoTest {
    private val meera = CallParty("+919810044218", "Meera Sen")
    private val both = CallVideo(sending = true, receiving = true)

    private fun sync(phase: Phase, video: CallVideo) =
        reduce(CallState.Idle, CallEvent.Sync(CallSnapshot(meera, phase, connectedAt = 5, video = video), AudioSnapshot()))

    @Test fun videoReachesEveryCallScreen() {
        assertTrue((sync(Phase.Ringing, both) as CallState.Ringing).video)
        assertTrue((sync(Phase.Dialing, both) as CallState.Dialing).video)
        assertEquals(both, (sync(Phase.Active, both) as CallState.Active).video)
        assertFalse((sync(Phase.Ringing, CallVideo()) as CallState.Ringing).video)
    }

    @Test fun screenStaysOnDuringVideoButNotDuringVoice() {
        assertFalse(sync(Phase.Active, both).screenOffWhenCovered)
        assertFalse(sync(Phase.Dialing, both).screenOffWhenCovered)
        assertTrue(sync(Phase.Active, CallVideo(canStart = true)).screenOffWhenCovered)
        assertTrue("pocket mode", sync(Phase.Ringing, both).screenOffWhenCovered)
    }

    @Test fun switchingToVideoNeedsAYes() {
        assertTrue(VideoRules.needsConsent(sendingNow = false, videoNow = false, wantsVideo = true, wantsOurCamera = true))
        assertTrue(VideoRules.needsConsent(sendingNow = false, videoNow = false, wantsVideo = true, wantsOurCamera = false))
        assertTrue(VideoRules.needsConsent(sendingNow = false, videoNow = true, wantsVideo = true, wantsOurCamera = true))
    }

    @Test fun goingBackToVoiceOrPausingDoesNot() {
        assertFalse(VideoRules.needsConsent(sendingNow = true, videoNow = true, wantsVideo = false, wantsOurCamera = false))
        assertFalse(VideoRules.needsConsent(sendingNow = true, videoNow = true, wantsVideo = true, wantsOurCamera = true))
    }

    @Test fun simForAVideoCall() {
        assertEquals("a", VideoRules.simFor("a", listOf("a", "b")))
        assertEquals("the only one that can", "b", VideoRules.simFor("a", listOf("b")))
        assertNull("Android picks", VideoRules.simFor(null, listOf("a", "b")))
        assertNull(VideoRules.simFor("a", emptyList()))
    }

    @Test fun pictureShapes() {
        assertEquals(480f / 640f, CallVideo(cameraWidth = 640, cameraHeight = 480).previewRatio(upright = true), 0.001f)
        assertEquals(640f / 480f, CallVideo(cameraWidth = 640, cameraHeight = 480).previewRatio(upright = false), 0.001f)
        assertEquals(480f / 640f, CallVideo(peerWidth = 480, peerHeight = 640).peerRatio, 0.001f)
        assertEquals("not known yet", 0.75f, CallVideo().peerRatio, 0.001f)
    }
}
