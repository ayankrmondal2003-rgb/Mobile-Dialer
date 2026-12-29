package com.ayan.dialer.call

import android.content.Context
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.VibratorManager

/** One buzz when a call connects, two when it ends. */
enum class Buzz { Connected, Ended }

/**
 * Decides when a change of call state deserves a [Buzz]. Pure, so it is unit-tested. It remembers
 * the newest call that connected, so coming back to a call (after declining call waiting, or a
 * failed second call) isn't mistaken for a new one connecting.
 */
class BuzzRule {
    private var newestConnected = 0L

    fun onChange(before: CallState, after: CallState): Buzz? = when (after) {
        is CallState.Active -> {
            val isNew = after.connectedAt > newestConnected
            if (isNew) newestConnected = after.connectedAt
            // Only from ringing or calling: not after an app restart mid-call, a swap or a merge.
            Buzz.Connected.takeIf { isNew && (before is CallState.Ringing || before is CallState.Dialing) }
        }
        // A missed call just stops ringing.
        is CallState.Ended -> Buzz.Ended.takeIf { before !is CallState.Ended && after.reason != EndReason.Missed }
        else -> null
    }
}

/**
 * Plays a [Buzz]. The screen may be off or another app open, and Android only lets apps in the
 * background vibrate as a ringtone, notification or alarm; so these are notification vibrations,
 * and follow the phone's own notification vibration, silent and Do Not Disturb settings.
 */
class CallVibrator(context: Context) {
    private val vibrator = context.getSystemService(VibratorManager::class.java).defaultVibrator
    private val attributes = VibrationAttributes.createForUsage(VibrationAttributes.USAGE_NOTIFICATION)

    fun play(buzz: Buzz) = vibrator.vibrate(
        when (buzz) {
            Buzz.Connected -> VibrationEffect.createOneShot(70, VibrationEffect.DEFAULT_AMPLITUDE)
            Buzz.Ended -> VibrationEffect.createWaveform(longArrayOf(0, 60, 100, 60), -1)
        },
        attributes,
    )
}
