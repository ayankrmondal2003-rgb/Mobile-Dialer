package com.ayan.dialer.call

import android.app.NotificationManager
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.speech.tts.TextToSpeech
import com.ayan.dialer.R
import com.ayan.dialer.data.Announce
import java.util.Locale

/** Watches for the phone being turned face down while it rings ([FlipRule]). The sensor is off otherwise. */
class FlipToSilence(context: Context, private val onFlip: () -> Unit) {
    private val sensors = context.getSystemService(SensorManager::class.java)
    private var listener: SensorEventListener? = null

    fun start() {
        if (listener != null) return
        val sensor = sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) ?: return
        val rule = FlipRule()
        listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                if (rule.onSample(event.values[2], event.timestamp / 1_000_000)) onFlip()
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }.also { sensors.registerListener(it, sensor, SensorManager.SENSOR_DELAY_UI) }
    }

    fun stop() {
        listener?.let(sensors::unregisterListener)
        listener = null
    }
}

/**
 * Reads the caller's name aloud over the ringtone, with the phone's own text-to-speech. Only a voice
 * that works offline is used, so the name isn't sent anywhere; without one nothing is said. It keeps
 * quiet whenever the phone does (silent, vibrate, Do Not Disturb).
 */
class CallAnnouncer(private val context: Context) {
    private var speech: TextToSpeech? = null

    fun start(caller: String, mode: Announce) {
        if (speech != null || !allowed(mode)) return
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context) { status ->
            // Stopped (answered, declined) while the engine was starting: say nothing.
            val ready = engine?.takeIf { it === speech && status == TextToSpeech.SUCCESS } ?: return@TextToSpeech
            speak(ready, context.getString(R.string.announce_call_from, caller))
        }
        speech = engine
    }

    fun stop() {
        speech?.run { stop(); shutdown() }
        speech = null
    }

    private fun speak(engine: TextToSpeech, text: String) {
        val language = Locale.getDefault().language
        val offline = engine.voices.orEmpty().filter {
            !it.isNetworkConnectionRequired && it.locale.language == language && TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features
        }
        val voice = offline.firstOrNull { it == engine.voice } ?: offline.firstOrNull { it.locale == Locale.getDefault() } ?: offline.firstOrNull() ?: return
        if (engine.setVoice(voice) != TextToSpeech.SUCCESS) return
        engine.setAudioAttributes(
            AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build(),
        )
        repeat(TIMES) {
            engine.speak(text, TextToSpeech.QUEUE_ADD, null, "caller$it")
            engine.playSilentUtterance(PAUSE_MILLIS, TextToSpeech.QUEUE_ADD, "pause$it")
        }
    }

    private fun allowed(mode: Announce): Boolean {
        val audio = context.getSystemService(AudioManager::class.java)
        if (audio.ringerMode != AudioManager.RINGER_MODE_NORMAL) return false
        val filter = context.getSystemService(NotificationManager::class.java).currentInterruptionFilter
        if (filter != NotificationManager.INTERRUPTION_FILTER_ALL && filter != NotificationManager.INTERRUPTION_FILTER_UNKNOWN) return false
        return when (mode) {
            Announce.Never -> false
            Announce.Always -> true
            Announce.HeadsetOnly -> audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any { it.type in Headsets }
        }
    }

    private companion object {
        const val TIMES = 3
        const val PAUSE_MILLIS = 3_000L
        val Headsets = setOf(
            AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_USB_HEADSET,
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLUETOOTH_SCO, AudioDeviceInfo.TYPE_BLE_HEADSET,
        )
    }
}
