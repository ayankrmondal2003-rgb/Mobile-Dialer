package com.ayan.dialer.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * The glass fills: top-to-bottom white (or tinted) gradients, as in Figma. Figma has no
 * background blur on them, so these are exact.
 */
object Glass {
    private fun white(top: Int, bottom: Int) =
        Brush.verticalGradient(listOf(Color(0xFFFFFF or (top shl 24)), Color(0xFFFFFF or (bottom shl 24))))

    /** Keys, rows, search, call controls, neutral pills: #FFFFFF24 → #FFFFFF14. */
    val Surface = white(0x24, 0x14)

    /** Tab bar and incoming-call utilities: #FFFFFF1F → #FFFFFF14. */
    val Bar = white(0x1F, 0x14)

    /** Delete, Back, empty-state emblem, "Add contact": #FFFFFF2B → #FFFFFF17. */
    val Raised = white(0x2B, 0x17)

    /** Portrait rims: #FFFFFF21 → #FFFFFF14. */
    val Rim = white(0x21, 0x14)

    /** Selected tab. */
    val TabSelected = Brush.verticalGradient(listOf(DialerColors.TabSelectedTop, DialerColors.TabSelectedBottom))

    /** Selected filter chip: white glass over a green wash. Draw [GreenWash] first, then [ChipGlass]. */
    val ChipGlass = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.14f), Color.White.copy(alpha = 0.08f)))
    val GreenWash = Brush.verticalGradient(listOf(DialerColors.Call.copy(alpha = 0.18f), DialerColors.Call.copy(alpha = 0.045f)))

    /** The green "ACTIVE CALL" pill: the same white glass over a stronger wash. */
    val GreenPillWash = Brush.verticalGradient(listOf(DialerColors.Call.copy(alpha = 0.25f), DialerColors.Call.copy(alpha = 0.085f)))

    /** Avatar initials, by person. */
    val AvatarTints = listOf(DialerColors.AvatarTeal, DialerColors.AvatarPlum, DialerColors.AvatarBlue)
        .map { Brush.verticalGradient(listOf(it, DialerColors.AvatarBase)) }
}
