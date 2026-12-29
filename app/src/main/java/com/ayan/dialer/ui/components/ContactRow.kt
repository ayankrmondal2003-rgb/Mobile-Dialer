package com.ayan.dialer.ui.components

import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalWindowInfo
import android.content.res.Resources
import androidx.compose.ui.platform.LocalResources
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.ayan.dialer.R
import com.ayan.dialer.ui.theme.DialerColors
import com.ayan.dialer.ui.theme.DialerType
import com.ayan.dialer.ui.theme.Dimens
import com.ayan.dialer.ui.theme.Glass
import com.ayan.dialer.ui.theme.LocalReducedMotion
import com.ayan.dialer.ui.theme.Radii
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/** The words a [ContactRow] needs for buttons, TalkBack actions and the armed swipe. */
class RowLabels(
    val callDescription: String,
    val messageDescription: String,
    val callAction: String,
    val messageAction: String,
    val releaseToCall: String,
    val releaseToMessage: String,
)

/** Builds [RowLabels] for each person from the string resources, once per screen. */
class RowLabelSource(private val res: Resources) {
    private val callAction = res.getString(R.string.action_call)
    private val messageAction = res.getString(R.string.action_message)
    private val releaseToCall = res.getString(R.string.release_to_call)
    private val releaseToMessage = res.getString(R.string.release_to_message)

    fun forPerson(name: String) = RowLabels(
        res.getString(R.string.cd_call_person, name),
        res.getString(R.string.cd_message_person, name),
        callAction, messageAction, releaseToCall, releaseToMessage,
    )
}

@Composable
fun rememberRowLabels(): RowLabelSource {
    val res = LocalResources.current
    return remember(res) { RowLabelSource(res) }
}

/**
 * A person row ("Contact row"): its own glass card with avatar, name, detail line, and the green
 * Call and blue Message buttons. Swipe right to call, left to message ("Contact row · Swipe"):
 * the row slides and a green or blue light grows behind it; past 40 % of the row (at least
 * 110 dp) it arms, buzzes and says "Release to call". With "Remove animations" on, nothing moves
 * and only the colour changes. Both actions are also on the buttons and in TalkBack's actions.
 */
@Composable
fun ContactRow(
    name: String,
    detail: String,
    onCall: () -> Unit,
    onMessage: () -> Unit,
    labels: RowLabels,
    modifier: Modifier = Modifier,
    /** Opens the person (contact details); null when the row has nothing to open. */
    onClick: (() -> Unit)? = null,
    /** Name and detail colour: [DialerColors.End] for missed calls. */
    accent: Color? = null,
    /** Called when an action fired from a swipe (not a button), so the swipe guide can go. */
    onSwiped: () -> Unit = {},
    /** False when [detail] is always short (a phone type), so it never needs a second line. */
    detailCanWrap: Boolean = true,
    photoUri: String? = null,
    /** False for withheld numbers: nothing to call or message, so no buttons and no swipe. */
    actionsEnabled: Boolean = true,
    /** A small mark after the name (e.g. "Recorded"), with what TalkBack says for it. */
    nameBadge: Pair<Int, String>? = null,
) {
    val haptics = LocalHapticFeedback.current
    val reduced = LocalReducedMotion.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val drag = remember { Animatable(0f) }
    var width by remember { mutableIntStateOf(0) }
    val trigger = maxOf(width * 0.4f, with(density) { 110.dp.toPx() })
    // The finger moves the row every frame, so its position is only read while placing and drawing;
    // the row itself recomposes just when the side or "armed" changes.
    val side by remember { derivedStateOf { drag.value.compareTo(0f) } }
    val armed by remember(trigger) { derivedStateOf { abs(drag.value) >= trigger } }
    val accentColor = if (side >= 0) DialerColors.Call else DialerColors.Message
    // Large font sizes: every row gets two lines for the name and two for the detail. The lines
    // depend on the font size, not on the text, so all rows stay the same height.
    val lines = if (density.fontScale >= 1.5f) 2 else 1
    val detailLines = if (detailCanWrap) lines else 1
    // Large text on a narrow screen (big display size): buttons under the name instead of beside it.
    val stacked = density.fontScale >= 1.5f && with(density) { LocalWindowInfo.current.containerSize.width.toDp() } < 360.dp
    val source = remember { MutableInteractionSource() }

    Box(
        modifier
            .fillMaxWidth()
            .onSizeChanged { width = it.width }
            .lift(Radii.Row, Lift.Card)
            .clip(Radii.Row)
            .background(Glass.Surface)
            .drawBehind {
                val d = drag.value
                if (d != 0f) drawRect(swipeTint(d > 0f, (abs(d) / trigger).coerceIn(0f, 1f), abs(d) >= trigger && reduced))
            }
            .border(1.dp, DialerColors.BorderCard, Radii.Row)
            .then(if (onClick != null) Modifier.clickable(source, indication = null, role = Role.Button, onClick = onClick) else Modifier)
            .semantics {
                if (actionsEnabled) customActions = listOf(
                    CustomAccessibilityAction(labels.callAction) { onCall(); true },
                    CustomAccessibilityAction(labels.messageAction) { onMessage(); true },
                )
            },
    ) {
        // What the swipe reveals at the edge it leaves: a light that turns solid once armed.
        if (!reduced && side != 0) {
            Box(Modifier.matchParentSize(), contentAlignment = if (side > 0) Alignment.CenterStart else Alignment.CenterEnd) {
                Row(
                    Modifier
                        .fillMaxHeight()
                        .layout { measurable, constraints ->
                            val w = abs(drag.value).roundToInt()
                            val p = measurable.measure(constraints.copy(minWidth = w, maxWidth = w))
                            layout(p.width, p.height) { p.place(0, 0) }
                        }
                        .background(revealBrush(accentColor, side > 0, armed))
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, if (side > 0) Alignment.Start else Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val icon = if (side > 0) R.drawable.ic_call else R.drawable.ic_message
                    if (armed) {
                        if (side < 0) DText(labels.messageAction, DialerType.Action, DialerColors.OnAction)
                        DIcon(icon, DialerColors.OnAction, 22.dp)
                        if (side > 0) DText(labels.callAction, DialerType.Action, DialerColors.OnAction)
                    } else {
                        DIcon(icon, DialerColors.Text, 16.dp)
                    }
                }
            }
        }

        Row(
            Modifier
                .fillMaxWidth()
                .offset { IntOffset(if (reduced) 0 else drag.value.roundToInt(), 0) }
                .pointerInput(onCall, onMessage, onSwiped, actionsEnabled, reduced) {
                    if (!actionsEnabled) return@pointerInput
                    var wasArmed = false
                    detectHorizontalDragGestures(
                        onDragStart = { wasArmed = false },
                        onDragEnd = {
                            val v = drag.value
                            val t = maxOf(size.width * 0.4f, 110.dp.toPx())
                            scope.launch { drag.animateTo(0f, if (reduced) tween(220) else spring(dampingRatio = 0.8f)) }
                            if (v >= t) { onSwiped(); onCall() } else if (v <= -t) { onSwiped(); onMessage() }
                        },
                        onDragCancel = { scope.launch { drag.animateTo(0f) } },
                        onHorizontalDrag = { change, amount ->
                            change.consume()
                            val t = maxOf(size.width * 0.4f, 110.dp.toPx())
                            // Past the trigger the row resists, so it's clear the action is set.
                            val current = drag.value
                            val damp = if (abs(current) > t) 0.35f else 1f
                            val next = (current + amount * damp).coerceIn(-size.width * 0.6f, size.width * 0.6f)
                            scope.launch { drag.snapTo(next) }
                            val nowArmed = abs(next) >= t
                            if (nowArmed && !wasArmed) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            wasArmed = nowArmed
                        },
                    )
                }
                .heightIn(min = Dimens.RowHeight)
                .padding(start = Dimens.RowStart, end = Dimens.RowEnd),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Avatar(name, Dimens.RowAvatar, photoUri = photoUri)
            Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                val shownDetail = when {
                    armed && side > 0 -> labels.releaseToCall
                    armed && side < 0 -> labels.releaseToMessage
                    else -> detail
                }
                if (nameBadge == null) {
                    DText(name, DialerType.Name, accent ?: DialerColors.Text, maxLines = lines, minLines = lines)
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        DText(name, DialerType.Name, accent ?: DialerColors.Text, Modifier.weight(1f, fill = false), maxLines = lines, minLines = lines)
                        DIcon(nameBadge.first, DialerColors.Secondary, 14.dp, description = nameBadge.second)
                    }
                }
                DText(shownDetail, DialerType.Details, if (armed) DialerColors.Secondary else accent ?: DialerColors.Secondary, maxLines = detailLines, minLines = detailLines)
                // Large font sizes: the buttons go under the text, so names keep the full width.
                if (actionsEnabled && stacked) Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RowButtons(labels, onCall, onMessage)
                }
            }
            if (actionsEnabled && !stacked) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RowButtons(labels, onCall, onMessage)
            }
        }
    }
}

@Composable
private fun RowButtons(labels: RowLabels, onCall: () -> Unit, onMessage: () -> Unit) {
    RoundIconButton(R.drawable.ic_call, labels.callDescription, onCall, style = RoundStyle.Call)
    RoundIconButton(R.drawable.ic_message, labels.messageDescription, onMessage, style = RoundStyle.Message)
}

/** The card's colour wash while swiping: strongest at the edge the row is leaving. */
private fun swipeTint(toCall: Boolean, progress: Float, armedStill: Boolean): Brush {
    val c = if (toCall) DialerColors.Call else DialerColors.Message
    val strong = c.copy(alpha = if (armedStill) 0.6f else 0.08f + 0.32f * progress)
    val weak = c.copy(alpha = if (armedStill) 0.2f else 0.02f + 0.1f * progress)
    return Brush.horizontalGradient(if (toCall) listOf(strong, weak) else listOf(weak, strong))
}

/** The revealed strip: a soft light while dragging, solid colour once armed. */
private fun revealBrush(c: Color, fromStart: Boolean, armed: Boolean): Brush {
    val stops = if (armed) {
        arrayOf(0f to c, 0.7f to c, 1f to c.copy(alpha = 0.15f))
    } else {
        arrayOf(0f to c.copy(alpha = 0.55f), 1f to c.copy(alpha = 0.08f))
    }
    val ordered = if (fromStart) stops else stops.map { (f, col) -> (1f - f) to col }.reversed().toTypedArray()
    return Brush.horizontalGradient(*ordered)
}
