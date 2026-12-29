package com.ayan.dialer.data.android

import android.telecom.PhoneAccount
import com.ayan.dialer.call.VideoRules
import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import com.ayan.dialer.R

/** A SIM that can place calls. [id] is stable across restarts; [label] is "SIM 1" / "SIM 2". */
data class Sim(
    val id: String,
    val label: String,
    val carrier: String?,
    /** Can place operator video calls right now, as the phone's calling system reports it. */
    val video: Boolean = false,
)

/**
 * The phone's call-capable SIMs, as Telecom lists them. Needs READ_PHONE_STATE, which the
 * default-phone-app role grants; without it the list is empty and SIM features stay hidden.
 */
class Sims(private val context: Context) {
    private val telecom get() = context.getSystemService(TelecomManager::class.java)

    private fun allowed() =
        context.checkSelfPermission(Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED

    fun list(): List<Sim> {
        if (!allowed()) return emptyList()
        val handles = try {
            telecom.callCapablePhoneAccounts
        } catch (_: SecurityException) {
            return emptyList()
        }
        return handles.mapIndexed { i, handle -> (slotOf(handle) ?: i) + 1 to handle }
            .sortedBy { it.first }
            .map { (n, handle) -> Sim(idOf(handle), context.getString(R.string.call_sim_number, n), carrierOf(handle), canVideo(handle)) }
    }

    fun handleFor(id: String): PhoneAccountHandle? {
        if (!allowed()) return null
        return try {
            telecom.callCapablePhoneAccounts.firstOrNull { idOf(it) == id }
        } catch (_: SecurityException) {
            null
        }
    }

    /** The SIM for a video call to someone whose calls go out on [preferred]; null lets Android pick. */
    fun videoHandle(preferred: PhoneAccountHandle?): PhoneAccountHandle? =
        VideoRules.simFor(preferred?.let(::idOf), list().filter { it.video }.map { it.id })?.let(::handleFor)

    private fun canVideo(handle: PhoneAccountHandle): Boolean = try {
        telecom.getPhoneAccount(handle)?.hasCapabilities(PhoneAccount.CAPABILITY_VIDEO_CALLING) == true
    } catch (_: SecurityException) {
        false
    }

    /** "SIM 1" for the SIM a call uses, when the phone has more than one; else null. */
    fun labelFor(handle: PhoneAccountHandle?): String? {
        if (handle == null) return null
        val sims = list()
        if (sims.size < 2) return null
        return sims.firstOrNull { it.id == idOf(handle) }?.label
    }

    private fun slotOf(handle: PhoneAccountHandle): Int? {
        if (!allowed()) return null
        return try {
            val subId = context.getSystemService(TelephonyManager::class.java).getSubscriptionId(handle)
            if (subId == SubscriptionManager.INVALID_SUBSCRIPTION_ID) return null
            context.getSystemService(SubscriptionManager::class.java).getActiveSubscriptionInfo(subId)?.simSlotIndex
        } catch (_: SecurityException) {
            null
        }
    }

    private fun carrierOf(handle: PhoneAccountHandle): String? = try {
        telecom.getPhoneAccount(handle)?.label?.toString()?.takeIf { it.isNotBlank() }
    } catch (_: SecurityException) {
        null
    }

    companion object {
        fun idOf(handle: PhoneAccountHandle) = handle.componentName.flattenToShortString() + "|" + handle.id

        /** Rebuilds a handle from [idOf] without asking Telecom (no permission needed). */
        fun handleOf(id: String): PhoneAccountHandle? {
            val split = id.indexOf('|')
            if (split <= 0) return null
            val component = ComponentName.unflattenFromString(id.substring(0, split)) ?: return null
            return PhoneAccountHandle(component, id.substring(split + 1))
        }
    }
}
