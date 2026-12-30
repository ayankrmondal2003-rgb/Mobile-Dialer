package com.ayan.dialer.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Every colour in the app, from the Figma "Dialer" file (KTgQGXmIrCEz2LfJ0kXx7z, "Phone glass").
 * The first group are Figma variables (`color/…`); the rest are inline values, named by the layer
 * they come from. Dark only. Never write a hex colour in a screen: add it here.
 */
object DialerColors {
    // Figma variables
    val Background = Color(0xFF0E1113)   // color/background
    val Text = Color(0xFFF4F6F5)         // color/text
    val Secondary = Color(0xFFA9B2B0)    // color/secondary
    val Call = Color(0xFF3DDC97)         // color/call
    val End = Color(0xFFFF8A80)          // color/end (also missed calls)
    val OnAction = Color(0xFF0E1113)     // color/on-action: text and icons on Call / End / Message
    val Message = Color(0xFF7DB0FF)      // color/message

    // "Moving light": a soft radial glow behind the content.
    val LightWarm = Color(0xFFD89572)    // tabs, details, call screens
    val LightCool = Color(0xFF80969E)    // empty states, unknown caller

    // Hairline borders (white at Figma's alpha)
    val BorderKey = Color(0x4DFFFFFF)    // keys, chips, tab bar, pills, call controls
    val BorderCard = Color(0x5CFFFFFF)   // rows, search, round buttons, cards
    val BorderAvatar = Color(0x63FFFFFF) // 44 dp avatars
    val BorderAction = Color(0x73FFFFFF) // Call / Message pills, the details avatar
    val BorderStrong = Color(0x8CFFFFFF) // Answer, Decline, End call
    val BorderRim = Color(0x57F4F6F5)    // portrait rims, incoming utilities, ongoing-call header
    val BorderSegment = Color(0x2EFFFFFF) // unselected segment ("SIM 2")

    // Drop shadows
    val ShadowKey = Color(0x5E000000)    // keys, chips: 0 5 7
    val ShadowBar = Color(0x4D000000)    // tab bar: 0 5 7
    val ShadowCard = Color(0x30000000)   // search, cards: 0 5 13
    val ShadowRaised = Color(0x40000000) // delete / back buttons, empty emblem: 0 5 13
    val ShadowAction = Color(0x3B000000) // Call / Message pills: 0 5 12
    val ShadowCall = Color(0x38000000)   // call-screen buttons and rims: 0 5 15

    // Selected tab ("Keypad tab" selected)
    val TabSelectedTop = Color(0x383DDC97)
    val TabSelectedBottom = Color(0x1A3DDC97)
    val TabSelectedBorder = Color(0x633DDC97)

    // Row buttons ("Call button", "Message button")
    val CallButtonFill = Color(0x1F3DDC97)
    val CallButtonBorder = Color(0x753DDC97)
    val MessageButtonFill = Color(0x1F7DB0FF)
    val MessageButtonBorder = Color(0x757DB0FF)

    // Call island (not in Figma): black, so it joins the camera hole.
    val Island = Color(0xFF000000)

    // Avatar initials: three tints over a shared dark base.
    val AvatarBase = Color(0xFF24282A)
    val AvatarTeal = Color(0xFF334745)
    val AvatarPlum = Color(0xFF473148)
    val AvatarBlue = Color(0xFF283C4D)
}
