package com.ayan.dialer.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import kotlinx.coroutines.flow.collectLatest
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.ayan.dialer.ui.theme.LocalReducedMotion

/**
 * Text in the app's type. Pass [minSize] to let big text shrink to fit its width (titles, names,
 * the dialled number) instead of clipping at large font sizes.
 */
@Composable
fun DText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    maxLines: Int = 1,
    minSize: TextUnit? = null,
    align: TextAlign? = null,
    minLines: Int = 1,
) {
    val s = if (align != null) style.copy(color = color, textAlign = align) else style.copy(color = color)
    BasicText(
        text = text,
        modifier = modifier,
        style = s,
        maxLines = maxLines,
        minLines = minLines,
        overflow = TextOverflow.Ellipsis,
        autoSize = minSize?.let { TextAutoSize.StepBased(minFontSize = it, maxFontSize = style.fontSize, stepSize = 1.sp) },
    )
}

/** A Figma icon from res/drawable, tinted. Decorative unless [description] is given. */
@Composable
fun DIcon(@DrawableRes id: Int, tint: Color, size: Dp, modifier: Modifier = Modifier, description: String? = null) {
    Image(
        painter = painterResource(id),
        contentDescription = description,
        colorFilter = ColorFilter.tint(tint),
        modifier = modifier.size(size),
    )
}

/** Press feedback: a small spring scale-down. With animations off, a brief dim instead. */
fun Modifier.pressFeedback(source: InteractionSource, pressedScale: Float = 0.95f): Modifier = composed {
    val reduced = LocalReducedMotion.current
    if (reduced) {
        val pressed by source.collectIsPressedAsState()
        return@composed graphicsLayer { alpha = if (pressed) 0.8f else 1f }
    }
    // Only read while drawing: a press never recomposes the button.
    val scale = remember { Animatable(1f) }
    LaunchedEffect(source) {
        source.interactions.collectLatest { interaction ->
            when (interaction) {
                is PressInteraction.Press -> scale.animateTo(pressedScale, spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium))
                is PressInteraction.Release, is PressInteraction.Cancel -> {
                    // A quick tap still dips visibly before it springs back.
                    val dip = (1f + pressedScale) / 2f
                    if (interaction is PressInteraction.Release && scale.value > dip) scale.animateTo(dip, tween(50))
                    scale.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium))
                }
            }
        }
    }
    graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
    }
}

/** Click (and optional long-press) without a ripple; glass uses [pressFeedback] instead. */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.combinedClickableNoRipple(
    source: androidx.compose.foundation.interaction.MutableInteractionSource,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    role: Role? = null,
): Modifier = combinedClickable(
    interactionSource = source,
    indication = null,
    role = role,
    onLongClick = onLongClick,
    onClick = onClick,
)
