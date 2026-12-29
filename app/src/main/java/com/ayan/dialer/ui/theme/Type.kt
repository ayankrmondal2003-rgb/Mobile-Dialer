package com.ayan.dialer.ui.theme

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.sp
import com.ayan.dialer.R

/** Inter (SIL OFL 1.1, bundled in res/font; licence in assets/licenses). */
val Inter = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
)

private fun style(size: Float, weight: FontWeight, lineHeight: Float, tracking: Float = 0f) = TextStyle(
    fontFamily = Inter,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    letterSpacing = tracking.sp,
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
)

/**
 * The Figma text styles ("Phone glass/…"). Sizes are in sp, so they grow with the system font
 * size; the big ones are used with auto-size text so they shrink to fit instead of clipping.
 */
object DialerType {
    val Title = style(44f, FontWeight.SemiBold, 52f, -2.4f)     // "Keypad", "Recents", "Contacts"
    val Caller = style(52f, FontWeight.SemiBold, 58f, -2.8f)    // the caller's name on call screens
    val Number = style(32f, FontWeight.SemiBold, 40f, -1.1f)    // the dialled number, the call timer
    val Digit = style(32f, FontWeight.Medium, 36f, -0.7f)       // keypad digits
    val Name = style(17f, FontWeight.SemiBold, 22f, -0.28f)     // row names, empty-state titles
    val Details = style(14f, FontWeight.Normal, 19f)            // detail lines, search
    val Action = style(14f, FontWeight.SemiBold, 18f)           // buttons, chips, section labels
    val Caption = style(12f, FontWeight.Medium, 16f, 0.08f)     // tab labels, key letters, pills
    val Eyebrow = style(11f, FontWeight.SemiBold, 15f, 1.4f)    // "ENTER NUMBER", "KEYPAD"
}
