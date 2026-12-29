package com.ayan.dialer.recorder

import android.media.MediaRecorder

/**
 * Android's microphone inputs. Phones differ in which one also picks up the other person during a
 * call; the F62 uses [VoiceRecognition]. The key is part of each file name, so keep the others for
 * recordings made while testing.
 */
enum class RecordingSource(val audioSource: Int, val key: String) {
    VoiceRecognition(MediaRecorder.AudioSource.VOICE_RECOGNITION, "vr"),
    Microphone(MediaRecorder.AudioSource.MIC, "mic"),
    VoiceCommunication(MediaRecorder.AudioSource.VOICE_COMMUNICATION, "vc"),
    Camcorder(MediaRecorder.AudioSource.CAMCORDER, "cam"),
    Unprocessed(MediaRecorder.AudioSource.UNPROCESSED, "raw");

    companion object {
        fun fromKey(key: String?): RecordingSource? = entries.firstOrNull { it.key == key }
    }
}
