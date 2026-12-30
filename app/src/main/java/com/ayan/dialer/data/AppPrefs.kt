package com.ayan.dialer.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import android.content.Context
import androidx.core.content.edit

/**
 * The app's own small settings. Never names, numbers or call history; the only per-contact value
 * is the "Calling preference" SIM, stored under the contact's id.
 */
class AppPrefs(context: Context) {
    private val prefs = context.getSharedPreferences("ui", Context.MODE_PRIVATE)

    /**
     * The newest setup the user has been through: 0 = none, 1 = phase 2 (contacts, call history),
     * [SETUP_VERSION] = phase 3 (incoming-call notifications, default phone app).
     */
    var setupSeen: Int
        get() = prefs.getInt(KEY_SETUP_VERSION, if (prefs.getBoolean(KEY_SETUP, false)) 1 else 0)
        set(value) = prefs.edit { putInt(KEY_SETUP_VERSION, value) }

    /** A row swipe has been used, so the hint chips stop showing. */
    var swipeUsed: Boolean
        get() = prefs.getBoolean(KEY_SWIPE, false)
        set(value) = prefs.edit { putBoolean(KEY_SWIPE, value) }

    /** The SIM ([com.ayan.dialer.data.android.Sims] id) chosen for calls to a contact, or null for the phone's default. */
    fun simFor(contactId: Long): String? = prefs.getString(KEY_SIM + contactId, null)
    fun setSim(contactId: Long, simId: String?) = prefs.edit {
        if (simId == null) remove(KEY_SIM + contactId) else putString(KEY_SIM + contactId, simId)
    }

    /** Whether the app has asked for [permission] before (to tell "not asked" from "blocked"). */
    fun wasAsked(permission: String) = prefs.getBoolean(KEY_ASKED + permission, false)
    fun markAsked(permission: String) = prefs.edit { putBoolean(KEY_ASKED + permission, true) }

    private val _settings = MutableStateFlow(readSettings())
    /** What the Settings screen shows and changes. */
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    fun update(new: AppSettings) {
        prefs.edit {
            putBoolean("set_network_names", new.networkNames)
            putBoolean("set_sort_last", new.sortByLastName)
            putBoolean("set_last_first", new.lastNameFirst)
            putBoolean("set_portrait", new.portraitCalls)
            putBoolean("set_tap_answer", new.tapToAnswer)
            putBoolean("set_call_vibration", new.callVibration)
            putBoolean("set_key_vibration", new.keypadVibration)
            putString("set_announce", new.announce.name)
            putBoolean("set_flip", new.flipToSilence)
            putString("set_island_style", new.island.name)
        }
        _settings.value = new
    }

    private fun readSettings() = AppSettings().let { d ->
        AppSettings(
            networkNames = prefs.getBoolean("set_network_names", d.networkNames),
            sortByLastName = prefs.getBoolean("set_sort_last", d.sortByLastName),
            lastNameFirst = prefs.getBoolean("set_last_first", d.lastNameFirst),
            portraitCalls = prefs.getBoolean("set_portrait", d.portraitCalls),
            tapToAnswer = prefs.getBoolean("set_tap_answer", d.tapToAnswer),
            callVibration = prefs.getBoolean("set_call_vibration", d.callVibration),
            keypadVibration = prefs.getBoolean("set_key_vibration", d.keypadVibration),
            announce = Announce.entries.firstOrNull { it.name == prefs.getString("set_announce", null) } ?: d.announce,
            flipToSilence = prefs.getBoolean("set_flip", d.flipToSilence),
            island = IslandStyle.entries.firstOrNull { it.name == prefs.getString("set_island_style", null) }
                // 0.15.0 only had the pill, on or off.
                ?: if (prefs.getBoolean("set_island", false)) IslandStyle.Pill else d.island,
        )
    }

    companion object {
        /** Bump to show setup again when a new step is added. */
        const val SETUP_VERSION = 2

        private const val KEY_SETUP = "setup_done"
        private const val KEY_SETUP_VERSION = "setup_version"
        private const val KEY_SWIPE = "swipe_used"
        private const val KEY_ASKED = "asked_"
        private const val KEY_SIM = "sim_"
    }
}
