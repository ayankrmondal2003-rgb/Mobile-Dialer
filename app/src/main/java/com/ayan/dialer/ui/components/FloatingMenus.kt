package com.ayan.dialer.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ayan.dialer.ui.theme.Dimens

/**
 * A [header] (title, chips, search) floating over [body], which fills the whole space and is told
 * the header's height. A list in it pads by that much and uses [fadingEdges], so rows glide under
 * the header and disappear softly.
 */
@Composable
fun FloatingHeader(modifier: Modifier = Modifier, header: @Composable () -> Unit, body: @Composable (headerHeight: Dp) -> Unit) {
    SubcomposeLayout(modifier) { constraints ->
        val top = subcompose("header") { Box(Modifier.blockTouches()) { header() } }.map { it.measure(constraints.copy(minHeight = 0)) }
        val height = top.maxOfOrNull { it.height } ?: 0
        val below = subcompose("body") { body(height.toDp()) }.map { it.measure(constraints) }
        layout(constraints.maxWidth, constraints.maxHeight) {
            below.forEach { it.place(0, 0) }
            top.forEach { it.place(0, 0) }
        }
    }
}

/** Rows hidden under a floating menu can't be tapped through the gaps in it. */
fun Modifier.blockTouches(): Modifier = pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } }

/** How visible a row is on its way under a menu, from hidden (0) to clear (1): faint behind the menu's text. */
private val FadeStops = arrayOf(0f to 0f, 0.45f to 0.035f, 0.75f to 0.3f, 1f to 1f)

/**
 * Fades a list out under a floating header and tab bar of these heights. Only the two edge strips
 * need a buffer, not the whole list, which keeps scrolling cheap. The background shows through
 * untouched, so its light has no seam.
 */
fun Modifier.fadingEdges(header: Dp, footer: Dp): Modifier = drawWithContent {
    val topClear = header.toPx() + Dimens.FadeOutside.toPx()
    val topGone = (header - Dimens.FadeUnderHeader).toPx().coerceAtLeast(0f)
    val bottomClear = size.height - footer.toPx() - Dimens.FadeOutside.toPx()
    val bottomGone = size.height - footer.toPx() + Dimens.FadeUnderTabBar.toPx()
    if (bottomClear <= topClear) return@drawWithContent drawContent()
    // Room at the sides for the rows' shadows.
    val side = 30.dp.toPx()
    clipRect(-side, topClear, size.width + side, bottomClear) { this@drawWithContent.drawContent() }
    strip(side, topGone, topClear, Brush.verticalGradient(*mask(false), startY = topGone, endY = topClear))
    strip(side, bottomClear, bottomGone, Brush.verticalGradient(*mask(true), startY = bottomClear, endY = bottomGone))
}

private fun mask(flipped: Boolean): Array<Pair<Float, Color>> {
    val stops = FadeStops.map { (at, alpha) -> (if (flipped) 1f - at else at) to Color.Black.copy(alpha = alpha) }
    return (if (flipped) stops.reversed() else stops).toTypedArray()
}

private fun ContentDrawScope.strip(side: Float, top: Float, bottom: Float, mask: Brush) {
    if (bottom <= top) return
    val bounds = Rect(-side, top, size.width + side, bottom)
    drawIntoCanvas { canvas ->
        canvas.saveLayer(bounds, Paint())
        clipRect(bounds.left, bounds.top, bounds.right, bounds.bottom) { this@strip.drawContent() }
        drawRect(mask, Offset(bounds.left, bounds.top), Size(bounds.width, bounds.height), blendMode = BlendMode.DstIn)
        canvas.restore()
    }
}
