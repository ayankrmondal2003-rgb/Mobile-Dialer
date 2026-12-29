package com.ayan.dialer.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ayan.dialer.ui.theme.DialerColors
import com.ayan.dialer.ui.theme.LocalReducedMotion

/**
 * Where the "Moving light" sits on each screen: a [width] × [height] radial glow whose centre is
 * [centerY] dp from the top of the window (Figma: layer top + height / 2) and [offsetX] dp right
 * of the screen's middle.
 */
enum class Light(
    val centerY: Float,
    val color: Color,
    val alpha: Float,
    val offsetX: Float = 0f,
    val width: Float = 610f,
    val height: Float = 580f,
) {
    Tabs(-26f, DialerColors.LightWarm, 0.37f),          // tabs, contact details (top -316)
    Empty(-26f, DialerColors.LightCool, 0.37f),         // "Recents · Empty", "Contacts · Empty"
    Incoming(237f, DialerColors.LightWarm, 0.32f),      // "Incoming · Known" (top -53)
    Unknown(191f, DialerColors.LightCool, 0.29f),       // "Incoming · Unknown" (top -99)
    Calling(214f, DialerColors.LightWarm, 0.37f),       // "Calling" (top -76)
    Active(186f, DialerColors.LightWarm, 0.37f),        // "Active call" (top -104)
    InCallKeypad(123f, DialerColors.LightWarm, 0.29f),  // "In-call keypad" (top -167)
    // "07a Calling · Green light handoff": the moment a call connects (840 × 778 at -374, -8).
    Connected(381f, DialerColors.Call, 0.71f, offsetX = -146f, width = 840f, height = 778f),
}

/**
 * The app background: the flat background colour and the moving light. When [light] changes the
 * glow glides to its new place and colour, as Figma's smart-animate does between frames; with
 * "Remove animations" on it jumps.
 */
@Composable
fun Backdrop(light: Light, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit = {}) {
    val reduced = LocalReducedMotion.current
    val spec = tween<Float>(if (reduced) 0 else 600)
    val y by animateFloatAsState(light.centerY, spec, label = "lightY")
    val alpha by animateFloatAsState(light.alpha, spec, label = "lightAlpha")
    val x by animateFloatAsState(light.offsetX, spec, label = "lightX")
    val w by animateFloatAsState(light.width, spec, label = "lightW")
    val h by animateFloatAsState(light.height, spec, label = "lightH")
    val color by animateColorAsState(light.color, tween(if (reduced) 0 else 600), label = "lightColor")
    Box(modifier.fillMaxSize().background(DialerColors.Background)) {
        Canvas(Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f + x.dp.toPx(), y.dp.toPx())
            val r = (h / 2f).dp.toPx()
            // Figma stops: 0 → 100 %, 0.37 → 51 %, 0.72 → 14 %, 1 → 0 of the top alpha (the green
            // light's 0.39 → 48 %, 0.73 → 13 % is within a few percent of these).
            val brush = Brush.radialGradient(
                0f to color.copy(alpha = alpha),
                0.37f to color.copy(alpha = alpha * 0.51f),
                0.72f to color.copy(alpha = alpha * 0.14f),
                1f to color.copy(alpha = 0f),
                center = center,
                radius = r,
            )
            scale(scaleX = w / h, scaleY = 1f, pivot = center) { drawCircle(brush, r, center) }
        }
        content()
    }
}

@Preview(widthDp = 384, heightDp = 853)
@Composable
private fun BackdropPreview() = Backdrop(Light.Active)
