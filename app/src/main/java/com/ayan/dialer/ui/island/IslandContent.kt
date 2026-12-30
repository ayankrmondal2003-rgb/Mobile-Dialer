package com.ayan.dialer.ui.island

import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ayan.dialer.R
import com.ayan.dialer.call.AudioRoute
import com.ayan.dialer.call.CallReducer
import com.ayan.dialer.call.CallState
import com.ayan.dialer.call.CallerText
import com.ayan.dialer.call.audio
import com.ayan.dialer.call.party
import com.ayan.dialer.ui.components.ActionButton
import com.ayan.dialer.ui.components.Avatar
import com.ayan.dialer.ui.components.ButtonLooks
import com.ayan.dialer.ui.components.CallControl
import com.ayan.dialer.ui.components.DIcon
import com.ayan.dialer.ui.components.DText
import com.ayan.dialer.ui.components.pressFeedback
import com.ayan.dialer.ui.theme.DialerColors
import com.ayan.dialer.ui.theme.DialerType
import com.ayan.dialer.ui.theme.Dimens
import com.ayan.dialer.ui.theme.LocalReducedMotion
import com.ayan.dialer.ui.theme.Motion
import kotlinx.coroutines.delay

/** What the island's parts do. */
class IslandHandlers(
    val open: () -> Unit,
    val returnToCall: () -> Unit,
    val mute: () -> Unit,
    val speaker: () -> Unit,
    val end: () -> Unit,
)

/**
 * The call island: a narrow black drop with the camera hole in its top and the timer just below. A
 * tap goes to the call; press and hold opens a card with the name, Mute, Speaker and End call. The
 * pill never shows who is on the line. [pillTop] lines the pill up with the hole, and [statusBar] is the
 * height both keep free of content: the hole and the icons are there.
 */
@Composable
fun IslandContent(call: CallState, opened: Boolean, pillTop: Dp, statusBar: Dp, cardWidth: Dp, handlers: IslandHandlers, modifier: Modifier = Modifier) {
    val reduced = LocalReducedMotion.current
    val time = callTime(call)
    val move = if (reduced) snap<Dp>() else tween(Motion.STANDARD, easing = Motion.Ease)
    val y by animateDpAsState(if (opened) Dimens.IslandTop else pillTop, move, label = "y")
    val corner by animateDpAsState(if (opened) Dimens.IslandCardCorner else Dimens.IslandCorner, move, label = "corner")
    val shape = RoundedCornerShape(corner)
    AnimatedContent(
        opened,
        modifier
            .offset { IntOffset(0, y.roundToPx()) }
            .clip(shape)
            .background(DialerColors.Island)
            .border(1.dp, DialerColors.BorderSegment, shape),
        transitionSpec = { Motion.swap(reduced) },
        contentAlignment = Alignment.TopCenter,
        label = "island",
    ) { big ->
        if (big) Card(call, time, statusBar, Modifier.width(cardWidth), handlers) else Pill(call, time, statusBar - pillTop, handlers)
    }
}

@Composable
private fun Pill(call: CallState, time: String, hole: Dp, handlers: IslandHandlers) {
    val active = call as? CallState.Active
    val description = stringResource(R.string.island_pill, time)
    val controls = stringResource(R.string.island_controls)
    Row(
        Modifier.width(Dimens.IslandWidth).height(hole + Dimens.IslandBelowBar)
            // Touches are handled by the whole window (CallIsland).
            .clearAndSetSemantics {
                contentDescription = description
                role = Role.Button
                onClick { handlers.returnToCall(); true }
                onLongClick(controls) { handlers.open(); true }
            }
            .padding(start = 5.dp, end = 5.dp, top = hole, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when {
            active == null -> DIcon(R.drawable.ic_phone, DialerColors.Call, 14.dp)
            active.onHold -> DIcon(R.drawable.ic_hold, DialerColors.Secondary, 12.dp)
            active.muted -> DIcon(R.drawable.ic_mic_off, DialerColors.End, 12.dp)
        }
        if (active != null) {
            DText(time, DialerType.Caption, if (active.onHold) DialerColors.Secondary else DialerColors.Call, Modifier.weight(1f, fill = false), minSize = 7.sp, align = TextAlign.Center)
        }
    }
}

@Composable
private fun Card(call: CallState, time: String, statusBar: Dp, modifier: Modifier, handlers: IslandHandlers) {
    val party = call.party ?: return
    val active = call as? CallState.Active
    val name = CallerText.label(LocalResources.current, party)
    val back = stringResource(R.string.return_to_call)
    val status = when {
        active == null -> time
        active.onHold -> stringResource(R.string.call_status_on_hold)
        else -> stringResource(R.string.call_status_active) + " · " + time
    }
    Column(
        modifier.padding(start = 14.dp, end = 14.dp, top = statusBar, bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val source = remember { MutableInteractionSource() }
        Row(
            Modifier.fillMaxWidth().heightIn(min = Dimens.MinTouch)
                .pressFeedback(source, 0.98f)
                .clickable(source, indication = null, onClickLabel = back, role = Role.Button, onClick = handlers.returnToCall)
                .semantics(mergeDescendants = true) { },
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Avatar(party.name ?: party.networkName, Dimens.RowAvatar, photoUri = party.photoUri)
            Column(Modifier.weight(1f)) {
                DText(name, DialerType.Name, DialerColors.Text)
                DText(status, DialerType.Details, DialerColors.Call)
                if (party.isNamedByNetwork) DText(stringResource(R.string.call_name_from_network), DialerType.Caption, DialerColors.Secondary)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            val audio = call.audio
            if (audio != null) {
                val on = stringResource(R.string.toggle_on)
                val off = stringResource(R.string.toggle_off)
                CallControl(stringResource(R.string.call_mute), R.drawable.ic_mic_off, handlers.mute, Modifier.weight(1f), audio.muted, on, off)
                CallControl(stringResource(R.string.call_speaker), R.drawable.ic_speaker, handlers.speaker, Modifier.weight(1f), audio.route == AudioRoute.Speaker, on, off)
            }
            ActionButton(stringResource(R.string.call_end), R.drawable.ic_call_end, ButtonLooks.End, handlers.end, Modifier.weight(1.6f))
        }
    }
}

/** "02:36", or "Calling…" until the other side picks up. */
@Composable
private fun callTime(call: CallState): String {
    if (call !is CallState.Active) return stringResource(R.string.call_status_calling)
    var elapsed by remember(call.connectedAt) { mutableLongStateOf((SystemClock.elapsedRealtime() - call.connectedAt) / 1000) }
    LaunchedEffect(call.connectedAt) {
        while (true) {
            val ms = SystemClock.elapsedRealtime() - call.connectedAt
            elapsed = ms / 1000
            delay(1000 - ms % 1000)
        }
    }
    return CallReducer.formatDuration(elapsed)
}
