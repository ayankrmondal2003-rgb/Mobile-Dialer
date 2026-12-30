package com.ayan.dialer.data

/** When the caller's name is read aloud. */
enum class Announce { Never, HeadsetOnly, Always }

/** What shows a call at the top of the screen while another app is open. */
enum class IslandStyle {
    Off,
    /** Dialer's own pill beside the camera hole; needs "Display over other apps". */
    Pill,
    /** The phone's own call chip in the status bar, where the phone has one. */
    Chip,
}

/** What the Settings screen changes. The defaults are how the app worked before it had settings. */
data class AppSettings(
    /** Show the caller name the network sends (CNAP) for numbers that aren't saved. */
    val networkNames: Boolean = true,
    /** Contacts list: sorted by last name instead of first. */
    val sortByLastName: Boolean = false,
    /** Contacts list: "Sen, Meera" instead of "Meera Sen". */
    val lastNameFirst: Boolean = false,
    /** Call screens never rotate. */
    val portraitCalls: Boolean = false,
    /** Decline and Answer buttons instead of the slider. */
    val tapToAnswer: Boolean = false,
    val callVibration: Boolean = true,
    val keypadVibration: Boolean = true,
    val announce: Announce = Announce.Never,
    val flipToSilence: Boolean = false,
    val island: IslandStyle = IslandStyle.Off,
)
