package com.ayan.dialer.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

/**
 * Spacing and sizes from the Figma frames (384 × 853, the phone's own size). Figma's space
 * variables are 4 / 8 / 12 / 16 / 24 / 32 / 48. The drawn status bar and gesture area are not
 * built: screens pad with the real insets and then add the Figma gaps below.
 */
object Dimens {
    // Screen: 24 at the sides, 14 under the status bar, 4 above the system navigation.
    val ScreenH = 24.dp
    val ScreenTop = 14.dp
    val ScreenBottom = 4.dp
    val AboveTabBar = 16.dp
    /** Between a tab's title and its chips or search field. */
    val BelowTitle = 18.dp

    // Lists run under the floating header and tab bar: where they start to fade (outside the menu)
    // and how far under it they are gone.
    val FadeOutside = 12.dp
    val FadeUnderHeader = 46.dp
    val FadeUnderTabBar = 42.dp

    // Tab bar
    val TabBarPadding = 8.dp
    val TabHeight = 48.dp
    /** The whole bar with the gap below it, at normal font size. */
    val TabBarSpace = TabHeight + TabBarPadding * 2 + ScreenBottom

    // Keypad
    val KeyGap = 8.dp
    val KeyHeight = 59.dp
    val KeyHeightMin = 48.dp
    val CallButtonHeight = 56.dp
    val MatchHeight = 58.dp

    // Rows and cards
    val RowHeight = 72.dp
    val RowGap = 8.dp
    val RowStart = 14.dp
    val RowEnd = 12.dp
    val RowAvatar = 44.dp
    val RowButton = 48.dp
    val RowIcon = 24.dp
    val RecentsInset = 5.dp
    val SearchHeight = 52.dp
    val ChipWidth = 104.dp
    val FavouriteAvatar = 48.dp

    /** One line in Settings. */
    val SettingHeight = 58.dp

    // Empty states
    val Emblem = 76.dp
    val EmblemIcon = 34.dp

    // Call screens
    val UtilityHeight = 48.dp
    val SlideHeight = 72.dp
    val SlideHandle = 60.dp
    val SlidePadding = 6.dp
    val EndHeight = 60.dp
    val ControlHeight = 70.dp
    val PillHeight = 32.dp
    val PillMinWidth = 142.dp
    val VideoPreview = 104.dp

    // Call island: a narrow drop, the camera hole in its top and the timer below the status bar, so it
    // meets no icon on either side. Taps count to a little below it (the bar keeps the touches on itself).
    val IslandHole = 30.dp
    val IslandWidth = 48.dp
    val IslandBelowBar = 20.dp
    /** Corners: small enough that the timer fits between them, then the opened card's. */
    val IslandCorner = 16.dp
    val IslandCardCorner = 28.dp
    val IslandTop = 2.dp
    val IslandTouchBelow = 28.dp
    val IslandMargin = 12.dp
    val IslandMaxWidth = 420.dp

    // Touch targets: at least 48 dp even where the drawing is smaller.
    val MinTouch = 48.dp
}

/** Figma radius variables (16 / 20 / 22 / 24 / 28) and the round shape. */
object Radii {
    val R16 = RoundedCornerShape(16.dp)
    val R20 = RoundedCornerShape(20.dp)
    val R22 = RoundedCornerShape(22.dp)
    val R24 = RoundedCornerShape(24.dp)
    val R28 = RoundedCornerShape(28.dp)
    val Round = CircleShape

    val Chip = R24      // "Filter chip"
    val Search = R24    // "Search contacts"
    val Row = R22       // "Contact row"
}
