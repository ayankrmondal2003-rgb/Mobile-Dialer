package com.ayan.dialer.ui.theme

import androidx.compose.runtime.Composable
import com.ayan.dialer.ui.components.Backdrop
import com.ayan.dialer.ui.components.Light

/** Wraps a Compose preview in the theme and the backdrop. Previews only. */
@Composable
fun ScreenPreview(light: Light = Light.Tabs, content: @Composable () -> Unit) {
    DialerTheme { Backdrop(light) { content() } }
}
