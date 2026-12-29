package com.ayan.dialer.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ayan.dialer.R
import com.ayan.dialer.call.SlideChoice
import com.ayan.dialer.call.SlideRule
import com.ayan.dialer.ui.theme.DialerColors
import com.ayan.dialer.ui.theme.DialerType
import com.ayan.dialer.ui.theme.Dimens
import com.ayan.dialer.ui.theme.Glass
import com.ayan.dialer.ui.theme.LocalReducedMotion
import com.ayan.dialer.ui.theme.Radii
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/**
 * Answers or declines an incoming call with a slide, so a touch in a pocket or while picking the
 * phone up does nothing (not in Figma; it replaced the Decline and Answer buttons at the owner's
 * request). The slide must start on the handle, go [SlideRule.TRIGGER] of the way and be let go
 * there; sliding back cancels. A tap only shows which way to slide. TalkBack and switch access
 * see two ordinary buttons instead.
 */
@Composable
fun AnswerSlider(onAnswer: () -> Unit, onDecline: () -> Unit, modifier: Modifier = Modifier) {
    val haptics = LocalHapticFeedback.current
    val reduced = LocalReducedMotion.current
    val scope = rememberCoroutineScope()
    val answer by rememberUpdatedState(onAnswer)
    val decline by rememberUpdatedState(onDecline)
    val drag = remember { Animatable(0f) }
    var width by remember { mutableIntStateOf(0) }
    val travel = with(LocalDensity.current) { ((width - Dimens.SlideHandle.toPx()) / 2f - Dimens.SlidePadding.toPx()).coerceAtLeast(0f) }
    val room by rememberUpdatedState(travel)
    val choice by remember(travel) { derivedStateOf { SlideRule.choice(drag.value, travel) } }

    fun nudge() {
        if (reduced || drag.isRunning) return
        scope.launch {
            val step = room * 0.16f
            drag.animateTo(step, tween(130))
            drag.animateTo(-step, tween(200))
            drag.animateTo(0f, spring(dampingRatio = 0.6f))
        }
    }

    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            Modifier.fillMaxWidth().height(Dimens.SlideHeight)
                .onSizeChanged { width = it.width }
                .lift(Radii.Round, Lift.Call).clip(Radii.Round).background(Glass.Raised)
                .drawBehind {
                    val d = drag.value
                    if (d != 0f && travel > 0f) drawRect(wash(d > 0f, (abs(d) / travel).coerceAtMost(1f)))
                }
                .border(1.dp, DialerColors.BorderStrong, Radii.Round)
                .pointerInput(Unit) { detectTapGestures { nudge() } },
            contentAlignment = Alignment.Center,
        ) {
            Row(Modifier.fillMaxWidth().fillMaxHeight(), verticalAlignment = Alignment.CenterVertically) {
                SlideEnd(
                    stringResource(R.string.call_decline), R.drawable.ic_call_end, DialerColors.End, iconFirst = true, { decline() },
                    Modifier.weight(1f).graphicsLayer { alpha = fadeUnder(-drag.value, travel) },
                )
                Box(Modifier.width(Dimens.SlideHandle))
                SlideEnd(
                    stringResource(R.string.call_answer), R.drawable.ic_answer, DialerColors.Call, iconFirst = false, { answer() },
                    Modifier.weight(1f).graphicsLayer { alpha = fadeUnder(drag.value, travel) },
                )
            }
            Box(
                Modifier.offset { IntOffset(drag.value.roundToInt(), 0) }
                    .size(Dimens.SlideHandle)
                    .pointerInput(Unit) {
                        var was = SlideChoice.None
                        detectHorizontalDragGestures(
                            onDragStart = { was = SlideChoice.None },
                            onDragEnd = {
                                val chosen = SlideRule.choice(drag.value, room)
                                scope.launch { drag.animateTo(0f, if (reduced) tween(0) else spring(dampingRatio = 0.75f)) }
                                when (chosen) {
                                    SlideChoice.Answer -> answer()
                                    SlideChoice.Decline -> decline()
                                    SlideChoice.None -> Unit
                                }
                            },
                            // Another touch or a scroll took over: that is not a choice.
                            onDragCancel = { scope.launch { drag.animateTo(0f) } },
                            onHorizontalDrag = { change, amount ->
                                change.consume()
                                val next = (drag.value + amount).coerceIn(-room, room)
                                scope.launch { drag.snapTo(next) }
                                val now = SlideRule.choice(next, room)
                                if (now != was && now != SlideChoice.None) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                was = now
                            },
                        )
                    }
                    .lift(Radii.Round, Lift.Action).clip(Radii.Round)
                    .drawBehind {
                        val d = drag.value
                        val part = if (travel > 0f) (abs(d) / (travel * SlideRule.TRIGGER)).coerceAtMost(1f) else 0f
                        drawRect(lerp(DialerColors.Text, if (d >= 0f) DialerColors.Call else DialerColors.End, part))
                    }
                    .clearAndSetSemantics { },
                contentAlignment = Alignment.Center,
            ) {
                DIcon(if (choice == SlideChoice.Decline) R.drawable.ic_call_end else R.drawable.ic_phone, DialerColors.OnAction, 26.dp)
            }
        }
        DText(
            stringResource(
                when (choice) {
                    SlideChoice.None -> R.string.slide_hint
                    SlideChoice.Answer -> R.string.slide_release_answer
                    SlideChoice.Decline -> R.string.slide_release_decline
                },
            ),
            DialerType.Caption, DialerColors.Secondary, Modifier.fillMaxWidth().clearAndSetSemantics { }, align = TextAlign.Center, minSize = 10.sp,
        )
    }
}

/** One end of the bar. It ignores touches; only accessibility services can press it. */
@Composable
private fun SlideEnd(label: String, @DrawableRes icon: Int, tint: Color, iconFirst: Boolean, onPress: () -> Unit, modifier: Modifier) {
    Row(
        modifier.fillMaxHeight()
            .clearAndSetSemantics {
                contentDescription = label
                role = Role.Button
                onClick { onPress(); true }
            }
            .padding(start = if (iconFirst) 20.dp else 10.dp, end = if (iconFirst) 10.dp else 20.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, if (iconFirst) Alignment.Start else Alignment.End),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (iconFirst) DIcon(icon, tint, 22.dp)
        DText(label, DialerType.Action, DialerColors.Text, Modifier.weight(1f, fill = false), minSize = 10.sp)
        if (!iconFirst) DIcon(icon, tint, 22.dp)
    }
}

/** A label fades as the handle comes over it. */
private fun fadeUnder(towards: Float, travel: Float) = if (travel <= 0f) 1f else (1f - towards / (travel * 0.6f)).coerceIn(0f, 1f)

/** Green from the left while sliding to answer, red from the right while sliding to decline. */
private fun wash(answer: Boolean, part: Float): Brush {
    val c = if (answer) DialerColors.Call else DialerColors.End
    val colors = listOf(c.copy(alpha = 0.55f * part), c.copy(alpha = 0.2f * part))
    return Brush.horizontalGradient(if (answer) colors else colors.reversed())
}
