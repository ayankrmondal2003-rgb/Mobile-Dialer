package com.ayan.dialer.ui.theme

import android.provider.Settings
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect

/**
 * True when the system "Remove animations" setting is on (animator duration scale 0).
 * Infinite motion (calling rings) stops and screen transitions become instant.
 */
val LocalReducedMotion = staticCompositionLocalOf { false }

@Composable
fun DialerTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val inPreview = LocalInspectionMode.current
    fun readReduced(): Boolean = !inPreview && Settings.Global.getFloat(
        context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f,
    ) == 0f

    var reduced by remember { mutableStateOf(readReduced()) }
    if (!inPreview) {
        // The setting can change while the app is in the background.
        LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { reduced = readReduced() }
    }

    CompositionLocalProvider(
        LocalReducedMotion provides reduced,
        LocalTextSelectionColors provides TextSelectionColors(
            handleColor = DialerColors.Call,
            backgroundColor = DialerColors.Call.copy(alpha = 0.3f),
        ),
        content = content,
    )
}
