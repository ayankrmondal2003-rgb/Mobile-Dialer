package com.ayan.dialer.system

import android.provider.Settings
import android.telephony.TelephonyManager
import android.content.ActivityNotFoundException
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import android.telecom.TelecomManager

/**
 * Hand-offs to the phone's own apps. Dialer never writes messages or contacts itself and never
 * becomes the default SMS app: it opens the right app with the number filled in. Each returns
 * false when no app can take it.
 */
object SystemApps {
    /** The default SMS app's composer for [number] (ACTION_SENDTO smsto:). Nothing is sent. */
    fun messageIntent(number: String): Intent =
        Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", number, null))

    /** The contacts app's "new contact" screen with [number] filled in. */
    fun addContactIntent(number: String?): Intent =
        Intent(ContactsContract.Intents.Insert.ACTION).setType(ContactsContract.RawContacts.CONTENT_TYPE).apply {
            if (!number.isNullOrBlank()) putExtra(ContactsContract.Intents.Insert.PHONE, number)
            putExtra(EXTRA_FINISH_ON_SAVE, true)
        }

    /** The contacts app's editor for an existing contact. */
    fun editContactIntent(contactId: Long): Intent =
        Intent(Intent.ACTION_EDIT, ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, contactId))
            .putExtra(EXTRA_FINISH_ON_SAVE, true)

    /** Android's list of blocked numbers, where they can be removed. */
    fun blockedNumbersIntent(context: Context): Intent? =
        context.getSystemService(TelecomManager::class.java)?.createManageBlockedNumbersIntent()

    /** The phone's own call settings pages: hearing (TTY), calling accounts and voicemail; then sounds and default apps. */
    fun callAccessibilityIntent() = Intent(TelecomManager.ACTION_SHOW_CALL_ACCESSIBILITY_SETTINGS)
    fun callingAccountsIntent() = Intent(TelecomManager.ACTION_CHANGE_PHONE_ACCOUNTS)
    fun voicemailIntent() = Intent(TelephonyManager.ACTION_CONFIGURE_VOICEMAIL)
    fun soundSettingsIntent() = Intent(Settings.ACTION_SOUND_SETTINGS)
    /** "Display over other apps" for this app, and its App info page (where Android 15+ lifts "restricted settings"). */
    fun overlayIntent(context: Context) = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.fromParts("package", context.packageName, null))
    fun appInfoIntent(context: Context) = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
    fun defaultAppsIntent() = Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)

    fun open(context: Context, intent: Intent?): Boolean {
        if (intent == null) return false
        return try {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }

    /** Asks the contacts app to come back here after saving instead of showing the contact. */
    private const val EXTRA_FINISH_ON_SAVE = "finishActivityOnSaveCompleted"
}
