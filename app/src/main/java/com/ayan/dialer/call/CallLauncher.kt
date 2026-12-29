package com.ayan.dialer.call

import android.telecom.VideoProfile
import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager
import android.telephony.TelephonyManager
import com.ayan.dialer.BuildConfig

/** Starts a call to a number. */
fun interface CallLauncher {
    fun call(party: CallParty)

    /** The same with video, through the operator. The network may still make it a voice call. */
    fun videoCall(party: CallParty) = call(party)
}

/**
 * When Dialer is the default phone app, calls are placed with TelecomManager.placeCall, which is
 * how a default phone app must place every call, emergency numbers included: Telecom decides how
 * each call is routed, and emergency calls always go the system's way. Nothing here blocks,
 * changes or delays a number.
 *
 * A contact's "Calling preference" SIM ([preferredSim]) is passed along as the phone account,
 * except for emergency numbers, which always go out with no account so the system picks.
 *
 * Otherwise (not the default phone app, or the call permission was refused) the number goes to
 * the system's phone app instead, ready to dial, through [SystemDialerHandoff].
 */
class PhoneCallLauncher(
    private val context: Context,
    private val fallback: SystemDialerHandoff,
    private val videoSim: (preferred: PhoneAccountHandle?) -> PhoneAccountHandle?,
    private val preferredSim: (number: String) -> PhoneAccountHandle?,
) : CallLauncher {
    override fun call(party: CallParty) = place(party, video = false)
    override fun videoCall(party: CallParty) = place(party, video = true)

    private fun place(party: CallParty, video: Boolean) {
        if (party.number.isBlank()) return
        if (!BuildConfig.REAL_CALLS || !DialerRole.isHeld(context) ||
            context.checkSelfPermission(Manifest.permission.CALL_PHONE) != PackageManager.PERMISSION_GRANTED
        ) {
            fallback.call(party)
            return
        }
        val telecom = context.getSystemService(TelecomManager::class.java)
        val extras = Bundle()
        if (!context.isEmergency(party.number)) {
            val preferred = preferredSim(party.number)
            (if (video) videoSim(preferred) else preferred)?.let { extras.putParcelable(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, it) }
            if (video) extras.putInt(TelecomManager.EXTRA_START_CALL_WITH_VIDEO_STATE, VideoProfile.STATE_BIDIRECTIONAL)
        }
        try {
            telecom.placeCall(Uri.fromParts("tel", party.number, null), extras)
        } catch (_: SecurityException) {
            fallback.call(party)
        }
    }
}

/**
 * True when Android says [number] is an emergency number, or when it can't tell. Checked only to
 * leave emergency calls untouched (no SIM attached); it never stops or changes the call.
 */
internal fun Context.isEmergency(number: String): Boolean = try {
    getSystemService(TelephonyManager::class.java)?.isEmergencyNumber(number) ?: true
} catch (_: RuntimeException) {
    true
}

/**
 * Hands the number to another phone app with ACTION_DIAL: it opens with the number typed in and
 * nothing is dialled until you press call there. That is the current default phone app, or the
 * phone's own (Samsung Phone) when Dialer is the default.
 */
class SystemDialerHandoff(private val context: Context) {
    fun call(party: CallParty) {
        if (party.number.isBlank()) return
        val intent = Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", party.number, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        // This app also answers ACTION_DIAL, so name the other phone app to make sure it goes there.
        val telecom = context.getSystemService(TelecomManager::class.java)
        val phoneApp = telecom?.defaultDialerPackage?.takeIf { it != context.packageName } ?: telecom?.systemDialerPackage
        if (phoneApp != null && phoneApp != context.packageName) intent.setPackage(phoneApp)
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            // No other phone app to hand the number to.
        }
    }
}
