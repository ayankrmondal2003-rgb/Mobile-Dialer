package com.ayan.dialer.ui.theme

import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp

/**
 * The app's motion, in one place so every screen moves alike: short, small distances, quick to
 * start and soft to stop. Everything is time-based, so it is as smooth as the screen allows (60,
 * 90, 120 Hz…). With "Remove animations" on, each of these becomes instant ([reduced]).
 */
object Motion {
    const val QUICK = 140
    const val STANDARD = 260
    /** Fast start, long soft landing. */
    val Ease = CubicBezierEasing(0.2f, 0f, 0f, 1f)

    private fun <T> quick() = tween<T>(QUICK)
    private fun <T> standard() = tween<T>(STANDARD, easing = Ease)

    /** Tabs and details: the new screen comes from [direction] (1 = right, -1 = left). [screenFade] adds the fade. */
    fun screenEnter(direction: Int, reduced: Boolean): EnterTransition =
        if (reduced) EnterTransition.None else slideInHorizontally(standard()) { direction * it / 6 }

    fun screenExit(direction: Int, reduced: Boolean): ExitTransition =
        if (reduced) ExitTransition.None else slideOutHorizontally(standard()) { -direction * it / 10 }

    /** One call screen turning into the next. */
    fun callScreen(reduced: Boolean): ContentTransform = instant(reduced)
        ?: ContentTransform(fadeIn(standard()) + scaleIn(standard(), initialScale = 0.96f), fadeOut(quick()), sizeTransform = null)

    /** A panel sliding up in place of another ([up]), or back down. */
    fun panel(up: Boolean, reduced: Boolean): ContentTransform = instant(reduced)
        ?: ContentTransform(
            fadeIn(standard()) + slideInVertically(standard()) { if (up) it / 8 else -it / 16 },
            fadeOut(quick()) + slideOutVertically(standard()) { if (up) -it / 16 else it / 8 },
            sizeTransform = resize(),
        )

    /** Small things changing in place: matches, empty states, an icon turning into a word. */
    fun swap(reduced: Boolean): ContentTransform = instant(reduced)
        ?: ContentTransform(fadeIn(standard()) + scaleIn(standard(), initialScale = 0.94f), fadeOut(quick()), sizeTransform = resize())

    fun popIn(reduced: Boolean): EnterTransition =
        if (reduced) EnterTransition.None else fadeIn(quick()) + scaleIn(spring(0.6f, Spring.StiffnessMedium), initialScale = 0.6f)

    fun popOut(reduced: Boolean): ExitTransition =
        if (reduced) ExitTransition.None else fadeOut(quick()) + scaleOut(quick(), targetScale = 0.6f)

    /** Extra rows that push the rest aside. Not clipped, so the glass keeps its shadow. */
    fun unfold(reduced: Boolean): EnterTransition =
        if (reduced) EnterTransition.None else fadeIn(standard()) + expandVertically(standard<IntSize>(), clip = false)

    fun fold(reduced: Boolean): ExitTransition =
        if (reduced) ExitTransition.None else fadeOut(quick()) + shrinkVertically(standard<IntSize>(), clip = false)

    fun barIn(reduced: Boolean): EnterTransition =
        if (reduced) EnterTransition.None else fadeIn(standard()) + slideInVertically(standard<IntOffset>()) { it }

    fun barOut(reduced: Boolean): ExitTransition =
        if (reduced) ExitTransition.None else fadeOut(quick()) + slideOutVertically(standard<IntOffset>()) { it }

    private fun instant(reduced: Boolean) = if (reduced) ContentTransform(EnterTransition.None, ExitTransition.None, sizeTransform = null) else null

    /** Not clipped, so the glass keeps its shadow while the size changes. */
    private fun resize() = SizeTransform(clip = false) { _, _ -> standard() }
}

/**
 * The fade of a whole screen sliding in or out. Fades each thing drawn instead of the screen as one
 * picture (what fadeIn does): two full-screen buffers per frame are too much for the F62's GPU.
 */
@Composable
fun Modifier.screenFade(screen: AnimatedVisibilityScope): Modifier {
    val reduced = LocalReducedMotion.current
    val alpha = screen.transition.animateFloat(
        transitionSpec = {
            when {
                reduced -> snap()
                targetState == EnterExitState.Visible -> tween(Motion.STANDARD, easing = Motion.Ease)
                else -> tween(Motion.QUICK)
            }
        },
        label = "screenFade",
    ) { if (it == EnterExitState.Visible) 1f else 0f }
    // Only while the screen changes: a layer around a settled screen made scrolling slower.
    val settled by remember { derivedStateOf { alpha.value == 1f } }
    if (settled) return this
    return graphicsLayer {
        this.alpha = alpha.value
        compositingStrategy = CompositingStrategy.ModulateAlpha
    }
}

/** 0 → 1 when something is switched on; drives fills and borders that cross-fade. */
@Composable
fun animateOn(on: Boolean): State<Float> =
    animateFloatAsState(if (on) 1f else 0f, if (LocalReducedMotion.current) snap() else tween(200), label = "on")

/** List rows glide to their new place, and fade in and out, when a search or filter changes the list. */
@Composable
fun Modifier.glide(item: LazyItemScope): Modifier = if (LocalReducedMotion.current) {
    this
} else {
    with(item) {
        animateItem(
            fadeInSpec = tween(200),
            placementSpec = spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow),
            fadeOutSpec = tween(120),
        )
    }
}

/** Fades and rises into place once, when first shown. Usable (and tappable) from the first frame. */
@Composable
fun Modifier.appear(): Modifier {
    if (LocalReducedMotion.current) return this
    val shown = remember { Animatable(0f) }
    LaunchedEffect(shown) { shown.animateTo(1f, tween(360, easing = Motion.Ease)) }
    return graphicsLayer {
        alpha = shown.value
        translationY = (1f - shown.value) * 28.dp.toPx()
    }
}

/** Two soft rings spreading from a round portrait while a call rings or is being placed. */
@Composable
fun Modifier.callingRings(color: Color = DialerColors.Text): Modifier {
    if (LocalReducedMotion.current) return this
    val transition = rememberInfiniteTransition(label = "rings")
    val time by transition.animateFloat(0f, 1f, infiniteRepeatable(tween(2_400, easing = LinearEasing), RepeatMode.Restart), label = "ring")
    return drawBehind {
        repeat(2) { i ->
            val t = (time + i * 0.5f) % 1f
            val fade = (1f - t) * (t / 0.15f).coerceAtMost(1f)
            drawCircle(color.copy(alpha = 0.22f * fade), radius = size.minDimension / 2f * (1f + 0.32f * t), style = Stroke(1.5.dp.toPx()))
        }
    }
}
