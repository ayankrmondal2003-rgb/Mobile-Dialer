package com.ayan.dialer.ui.components

import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.geometry.Size
import android.util.LruCache
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withTranslation
import com.ayan.dialer.ui.theme.DialerColors
import com.ayan.dialer.ui.theme.Glass
import kotlin.math.ceil
import kotlin.math.roundToInt

/** Figma's drop shadows, all offset 5 dp down: blur and colour. */
enum class Lift(val blur: Dp, val color: Color) {
    Key(7.dp, DialerColors.ShadowKey),
    Bar(7.dp, DialerColors.ShadowBar),
    Card(13.dp, DialerColors.ShadowCard),
    Raised(13.dp, DialerColors.ShadowRaised),
    Action(12.dp, DialerColors.ShadowAction),
    Call(15.dp, DialerColors.ShadowCall),
}

/** Glass: an optional shadow, a translucent fill and a 1 dp border. */
fun Modifier.glass(
    shape: Shape,
    fill: Brush = Glass.Surface,
    border: Color = DialerColors.BorderKey,
    lift: Lift? = null,
): Modifier = (if (lift != null) this.lift(shape, lift) else this).background(fill, shape).border(1.dp, border, shape)

/** A solid button (Call, Answer, End call…) with its border and shadow. */
fun Modifier.solid(shape: Shape, color: Color, border: Color, lift: Lift = Lift.Call): Modifier =
    this.lift(shape, lift).background(color, shape).border(1.dp, border, shape)

private const val SHADOW_SCALE = 0.25f

private data class ShadowKey(val shape: Shape, val lift: Lift, val size: Size, val density: Float, val direction: LayoutDirection)

/** Shadows already drawn, by shape and size (a few KB each). Only touched while drawing, on the main thread. */
private val shadows = LruCache<ShadowKey, ImageBitmap>(96)

/**
 * A CSS box-shadow: drawn only outside [shape], so it never darkens the translucent glass on
 * top. It's rendered into a small alpha bitmap (a quarter of the size, which the blur hides) and
 * shared by everything of the same shape and size ([shadows]): blurring is slow, and a new row or
 * screen would otherwise do it again in the middle of a scroll or transition.
 */
fun Modifier.lift(shape: Shape, lift: Lift): Modifier = drawWithCache {
    val blurPx = lift.blur.toPx()
    val dy = 5.dp.toPx()
    val margin = ceil(blurPx * 1.5f + dy).toInt()
    val key = ShadowKey(shape, lift, size, density, layoutDirection)
    val mask = shadows[key] ?: run {
        val w = ((size.width + margin * 2) * SHADOW_SCALE).roundToInt().coerceAtLeast(1)
        val h = ((size.height + margin * 2) * SHADOW_SCALE).roundToInt().coerceAtLeast(1)
        val path = Path().apply { addOutline(shape.createOutline(size, layoutDirection, this@drawWithCache)) }
        val bitmap = createBitmap(w, h, Bitmap.Config.ALPHA_8)
        android.graphics.Canvas(bitmap).apply {
            scale(SHADOW_SCALE, SHADOW_SCALE)
            translate(margin.toFloat(), margin.toFloat())
            // CSS blur B is a Gaussian with sigma B / 2; Android's radius r has sigma ≈ 0.577 r.
            // The radius is in local units: the canvas scale shrinks it with everything else.
            val radius = (blurPx / 2f / 0.57735f).coerceAtLeast(0.5f)
            val shadow = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                maskFilter = BlurMaskFilter(radius, BlurMaskFilter.Blur.NORMAL)
            }
            val outline = path.asAndroidPath()
            withTranslation(0f, dy) { drawPath(outline, shadow) }
            drawPath(outline, android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
            })
        }
        bitmap.asImageBitmap().also { shadows.put(key, it) }
    }
    onDrawBehind {
        drawImage(
            mask,
            dstOffset = IntOffset(-margin, -margin),
            dstSize = IntSize(size.width.roundToInt() + margin * 2, size.height.roundToInt() + margin * 2),
            colorFilter = ColorFilter.tint(lift.color, BlendMode.SrcIn),
            filterQuality = FilterQuality.Low,
        )
    }
}
