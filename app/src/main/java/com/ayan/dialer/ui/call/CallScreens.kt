package com.ayan.dialer.ui.call

import com.ayan.dialer.ui.components.AnswerSlider
import com.ayan.dialer.ui.components.ConfirmButton
import com.ayan.dialer.call.VideoRequest
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import com.ayan.dialer.ui.theme.LocalReducedMotion
import com.ayan.dialer.ui.theme.Motion
import com.ayan.dialer.ui.theme.callingRings
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import android.os.SystemClock
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ayan.dialer.R
import com.ayan.dialer.call.AudioRoute
import com.ayan.dialer.call.AudioSnapshot
import com.ayan.dialer.call.CallParty
import com.ayan.dialer.call.CallReducer
import com.ayan.dialer.call.CallState
import com.ayan.dialer.call.CallerText
import com.ayan.dialer.call.SimChoice
import com.ayan.dialer.ui.components.ActionButton
import com.ayan.dialer.ui.components.Avatar
import com.ayan.dialer.ui.components.ButtonLooks
import com.ayan.dialer.ui.components.CallControl
import com.ayan.dialer.ui.components.CallerMedallion
import com.ayan.dialer.ui.components.DIcon
import com.ayan.dialer.ui.components.DText
import com.ayan.dialer.ui.components.Lift
import com.ayan.dialer.ui.components.Light
import com.ayan.dialer.ui.components.PillTone
import com.ayan.dialer.ui.components.PortraitRim
import com.ayan.dialer.ui.components.RoundIconButton
import com.ayan.dialer.ui.components.RoundStyle
import com.ayan.dialer.ui.components.SmallButton
import com.ayan.dialer.ui.components.StatusPill
import com.ayan.dialer.ui.components.glass
import com.ayan.dialer.ui.components.pressFeedback
import com.ayan.dialer.ui.dialpad.DialKeys
import com.ayan.dialer.ui.theme.DialerColors
import com.ayan.dialer.ui.theme.DialerType
import com.ayan.dialer.ui.theme.Dimens
import com.ayan.dialer.ui.theme.Glass
import com.ayan.dialer.ui.theme.Radii
import com.ayan.dialer.ui.theme.ScreenPreview
import kotlinx.coroutines.delay

/*
 * The call screens draw no background: CallActivity puts them on one Backdrop, so the moving
 * light glides between "Incoming", "Calling", "Active call" and the in-call keypad. A button whose
 * handler is null is drawn as in Figma but disabled.
 */

@Composable
private fun CallParty.title() = CallerText.title(LocalResources.current, this)

/** The number (or a conference's size) under the name; null when there's nothing to show. */
@Composable
private fun CallParty.detail() = CallerText.detail(LocalResources.current, this)

/** Says when the name isn't from contacts but the caller's registered name, sent by the network. */
@Composable
private fun NetworkNameLabel(party: CallParty) {
    if (party.isNamedByNetwork) DText(stringResource(R.string.call_name_from_network), DialerType.Caption, DialerColors.Secondary)
}

/** The light each call screen sits under. */
fun incomingLight(party: CallParty) = if (party.name == null) Light.Unknown else Light.Incoming

/** Status-bar and navigation-bar insets, then Figma's 24 dp sides. */
private fun Modifier.callPadding() = fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = Dimens.ScreenH)

/**
 * A call screen: who is calling at the top ([above], the [portrait], [below]) and the buttons
 * ([bottom]) at the bottom. The buttons and text always get their room; the portrait takes what
 * is left, up to [portraitSize], and hides when that's too little. Only when even that isn't
 * enough (huge text on a small screen) does the screen scroll.
 */
@Composable
private fun CallLayout(
    topPadding: Dp,
    spacing: Dp = 0.dp,
    centered: Boolean = true,
    above: @Composable ColumnScope.() -> Unit,
    portraitSize: Dp = 0.dp,
    portrait: (@Composable (Dp) -> Unit)? = null,
    below: @Composable ColumnScope.() -> Unit = {},
    bottom: @Composable ColumnScope.() -> Unit,
) {
    val align = if (centered) Alignment.CenterHorizontally else Alignment.Start
    BoxWithConstraints(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        val screen = constraints.maxHeight
        Layout(
            content = {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = align, verticalArrangement = Arrangement.spacedBy(spacing), content = above)
                BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    val fits = minOf(portraitSize, maxHeight)
                    if (portrait != null && fits >= Dimens.MinTouch) portrait(fits)
                }
                Column(Modifier.fillMaxWidth(), horizontalAlignment = align, verticalArrangement = Arrangement.spacedBy(spacing), content = below)
                Column(Modifier.fillMaxWidth(), content = bottom)
            },
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Dimens.ScreenH),
        ) { measurables, constraints ->
            val free = constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity)
            val top = topPadding.roundToPx()
            val gap = spacing.roundToPx()
            val aboveP = measurables[0].measure(free)
            val belowP = measurables[2].measure(free)
            val bottomP = measurables[3].measure(free)
            val room = screen - top - aboveP.height - belowP.height - bottomP.height - 2 * gap
            val portraitP = measurables[1].measure(free.copy(maxHeight = room.coerceAtLeast(0)))
            val gaps = if (portraitP.height > 0) 2 * gap else gap
            val content = top + aboveP.height + gaps + portraitP.height + belowP.height
            val height = maxOf(screen, content + bottomP.height)
            layout(constraints.maxWidth, height) {
                var y = top
                aboveP.place(0, y)
                y += aboveP.height + gap
                if (portraitP.height > 0) {
                    portraitP.place(0, y)
                    y += portraitP.height + gap
                }
                belowP.place(0, y)
                bottomP.place(0, height - bottomP.height)
            }
        }
    }
}

/** "SIM 1" with the SIM icon, as under the number on "Incoming · Unknown" and above End call on "Calling". */
@Composable
private fun SimLine(sim: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        DIcon(R.drawable.ic_sim, DialerColors.Secondary, 14.dp)
        DText(sim, DialerType.Details, DialerColors.Secondary)
    }
}

// ---------------------------------------------------------------- Incoming (Figma 14:50, 14:53)

/** What the incoming-call buttons do; null leaves a button disabled. */
class IncomingHandlers(
    val answer: () -> Unit,
    val decline: () -> Unit,
    val silence: (() -> Unit)? = null,
    /** Declines and texts one of the ready replies back. */
    val quickReply: ((String) -> Unit)? = null,
    /** Declines and opens the SMS app to write a reply. */
    val customReply: (() -> Unit)? = null,
    val block: (() -> Unit)? = null,
    val save: (() -> Unit)? = null,
    /** Call waiting: ends the call you're on and answers this one. */
    val endAndAnswer: (() -> Unit)? = null,
    /** Video calls only, once "Answer with video" is chosen; otherwise answering is voice. */
    val answerVideo: (() -> Unit)? = null,
)

@Composable
fun IncomingCallScreen(
    party: CallParty,
    handlers: IncomingHandlers,
    sim: String? = null,
    photo: ImageBitmap? = null,
    /** The call you're already on, when this is call waiting. */
    other: CallParty? = null,
    /** The caller offers video. */
    video: Boolean = false,
    /** Settings > Incoming call gesture: buttons to tap instead of the slider. */
    tapToAnswer: Boolean = false,
) {
    val status = stringResource(if (video) R.string.call_status_incoming_video else R.string.call_status_incoming)
    var withVideo by remember(party.number) { mutableStateOf(false) }
    var replying by remember(party.number) { mutableStateOf(false) }
    val reduced = LocalReducedMotion.current
    val bottom: @Composable ColumnScope.() -> Unit = {
        AnimatedContent(
            replying,
            Modifier.fillMaxWidth(),
            transitionSpec = { Motion.panel(targetState, reduced) },
            contentAlignment = Alignment.BottomCenter,
            label = "replies",
        ) { replies ->
            Column(Modifier.fillMaxWidth()) {
                if (replies) {
                    QuickReplies(handlers, onCancel = { replying = false })
                } else {
                    if (other != null) {
                        DText(
                            stringResource(R.string.call_on_call_with, CallerText.label(LocalResources.current, other)), DialerType.Details,
                            DialerColors.Secondary, Modifier.fillMaxWidth(), align = TextAlign.Center, maxLines = 2,
                        )
                        Spacer(Modifier.height(12.dp))
                    }
                    if (video && other == null) {
                        // Only chooses; the camera waits for the slide.
                        ActionButton(
                            stringResource(if (withVideo) R.string.call_answer_video_on else R.string.call_answer_video),
                            if (withVideo) R.drawable.ic_check else R.drawable.ic_video, if (withVideo) ButtonLooks.Call else ButtonLooks.Raised,
                            { withVideo = !withVideo }, Modifier.fillMaxWidth(), enabled = handlers.answerVideo != null,
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                    IncomingActions(party, handlers, onQuickReply = { replying = true }, waiting = other != null, tapToAnswer = tapToAnswer) {
                        val answerVideo = handlers.answerVideo.takeIf { withVideo && video && other == null }
                        (answerVideo ?: handlers.answer)()
                    }
                }
            }
        }
    }
    if (photo != null) {
        // "Full-screen portrait" under the "Portrait contrast falloff".
        Box(Modifier.fillMaxSize()) {
            Image(photo, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            val bg = DialerColors.Background
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        0f to bg.copy(alpha = 0.64f), 0.20f to bg.copy(alpha = 0.04f), 0.37f to bg.copy(alpha = 0.02f),
                        0.53f to bg.copy(alpha = 0.4f), 0.66f to bg.copy(alpha = 0.95f), 0.79f to bg, 1f to bg,
                    ),
                ),
            )
            CallLayout(
                topPadding = 22.dp, centered = false,
                above = { StatusPill(status) },
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    DText(party.title(), DialerType.Caller, DialerColors.Text, Modifier.semantics { heading() }, minSize = 28.sp, maxLines = 2)
                    val detail = party.detail()
                    val line = if (detail != null && sim != null) stringResource(R.string.call_number_and_sim, detail, sim) else detail ?: sim
                    if (line != null) DText(line, DialerType.Details, DialerColors.Secondary)
                }
                Spacer(Modifier.height(28.dp))
                bottom()
            }
        }
        return
    }
    CallLayout(
        topPadding = 48.dp, spacing = 16.dp,
        above = {
            StatusPill(status)
            Spacer(Modifier.height(8.dp))
        },
        portraitSize = 108.dp,
        portrait = { size ->
            if (party.name == null) CallerMedallion(Modifier.callingRings().size(size)) else PortraitRim(party.name, size, Modifier.callingRings(), party.photoUri)
        },
        below = {
            Spacer(Modifier.height(4.dp))
            CallerName(party.title())
            party.detail()?.let { DText(it, DialerType.Details, DialerColors.Secondary) }
            NetworkNameLabel(party)
            if (sim != null) SimLine(sim)
        },
    ) {
        bottom()
    }
}

/** Utilities (known: Quick reply, Silence; unknown: Block, Save), then the slider that declines or answers. */
@Composable
private fun IncomingActions(party: CallParty, handlers: IncomingHandlers, onQuickReply: () -> Unit, waiting: Boolean, tapToAnswer: Boolean, onAnswer: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (party.name == null) {
            ConfirmButton(
                stringResource(R.string.call_block), stringResource(R.string.recordings_delete_confirm), R.drawable.ic_block, ButtonLooks.Utility,
                { handlers.block?.invoke() }, Modifier.weight(1f), enabled = handlers.block != null && party.number.isNotBlank(),
            )
            ActionButton(
                stringResource(R.string.call_save), R.drawable.ic_plus, ButtonLooks.Utility,
                { handlers.save?.invoke() }, Modifier.weight(1f), enabled = handlers.save != null && party.number.isNotBlank(),
            )
        } else {
            ActionButton(
                stringResource(R.string.call_quick_reply), R.drawable.ic_chat, ButtonLooks.Utility,
                onQuickReply, Modifier.weight(1f), enabled = handlers.quickReply != null && party.number.isNotBlank(),
            )
            var silenced by remember(party.number) { mutableStateOf(false) }
            ActionButton(
                stringResource(if (silenced) R.string.call_silenced else R.string.call_silence), R.drawable.ic_bell_off, ButtonLooks.Utility,
                { handlers.silence?.invoke(); silenced = true }, Modifier.weight(1f), enabled = handlers.silence != null && !silenced,
            )
        }
    }
    Spacer(Modifier.height(12.dp))
    if (waiting && handlers.endAndAnswer != null) {
        // Not in Figma: call waiting adds a way to drop the current call for this one.
        ConfirmButton(stringResource(R.string.call_end_and_answer), stringResource(R.string.call_tap_again), R.drawable.ic_call_end, ButtonLooks.Raised, handlers.endAndAnswer, Modifier.fillMaxWidth())
        Spacer(Modifier.height(12.dp))
    }
    if (tapToAnswer) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ActionButton(stringResource(R.string.call_decline), R.drawable.ic_call_end, ButtonLooks.End, handlers.decline, Modifier.weight(1f))
            ActionButton(stringResource(R.string.call_answer), R.drawable.ic_answer, ButtonLooks.Answer, onAnswer, Modifier.weight(1f))
        }
    } else {
        AnswerSlider(onAnswer, handlers.decline)
    }
    Spacer(Modifier.height(12.dp))
}

/**
 * "Quick reply": not drawn in Figma. A glass card with Android's usual ready replies; each one
 * declines the call and the SMS app sends it. "Write your own" opens the SMS app instead.
 */
@Composable
private fun QuickReplies(handlers: IncomingHandlers, onCancel: () -> Unit) {
    val replies = listOf(R.string.reply_later, R.string.reply_right_back, R.string.reply_on_my_way, R.string.reply_whats_up).map { stringResource(it) }
    Column(Modifier.fillMaxWidth().glass(Radii.R24, border = DialerColors.BorderCard, lift = Lift.Card).padding(vertical = 6.dp)) {
        replies.forEach { text -> ReplyRow(text) { handlers.quickReply?.invoke(text) } }
        ReplyRow(stringResource(R.string.reply_custom), DialerColors.Message) { handlers.customReply?.invoke() }
    }
    Spacer(Modifier.height(12.dp))
    ActionButton(stringResource(R.string.action_cancel), null, ButtonLooks.Raised, onCancel, Modifier.fillMaxWidth())
    Spacer(Modifier.height(12.dp))
}

@Composable
private fun ReplyRow(text: String, color: androidx.compose.ui.graphics.Color = DialerColors.Text, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    DText(
        text, DialerType.Name, color,
        Modifier.fillMaxWidth().heightIn(min = 52.dp).pressFeedback(source, 0.98f)
            .clickable(source, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        maxLines = 2,
    )
}

@Composable
private fun CallerName(name: String) =
    DText(name, DialerType.Caller, DialerColors.Text, Modifier.semantics { heading() }, minSize = 28.sp, maxLines = 2, align = TextAlign.Center)

// ---------------------------------------------------------------- Calling (Figma 14:56, 14:2419)

@Composable
fun OutgoingCallScreen(
    party: CallParty,
    onEnd: () -> Unit,
    simChoices: List<SimChoice> = emptyList(),
    onChooseSim: (String) -> Unit = {},
    sim: String? = null,
    video: Boolean = false,
    audio: AudioSnapshot = AudioSnapshot(),
    onMute: () -> Unit = {},
    onRoute: (AudioRoute) -> Unit = {},
) {
    var routesOpen by rememberSaveable { mutableStateOf(false) }
    CallLayout(
        topPadding = 45.dp, spacing = 12.dp,
        above = {
            StatusPill(stringResource(if (video) R.string.call_status_calling_video else R.string.call_status_calling))
            Spacer(Modifier.height(19.dp))
        },
        portraitSize = 156.dp,
        // Still while Android waits for a SIM: nothing is calling yet.
        portrait = { size -> PortraitRim(party.name, size, if (simChoices.isEmpty()) Modifier.callingRings() else Modifier, party.photoUri) },
        below = {
            Spacer(Modifier.height(2.dp))
            CallerName(party.title())
            party.detail()?.let { DText(it, DialerType.Details, DialerColors.Secondary) }
            NetworkNameLabel(party)
        },
    ) {
        if (simChoices.isNotEmpty()) {
            // Android asks which SIM to use when there is no default for calls.
            DText(
                stringResource(R.string.call_choose_sim).uppercase(), DialerType.Eyebrow, DialerColors.Secondary,
                Modifier.fillMaxWidth(), align = TextAlign.Center,
            )
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                simChoices.forEach { choice ->
                    ActionButton(choice.label, R.drawable.ic_phone, ButtonLooks.Call, { onChooseSim(choice.id) }, Modifier.weight(1f))
                }
            }
            Spacer(Modifier.height(18.dp))
        } else if (sim != null) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { SimLine(sim) }
            Spacer(Modifier.height(12.dp))
        }
        if (simChoices.isEmpty()) {
            val reduced = LocalReducedMotion.current
            AnimatedVisibility(routesOpen && audio.routes.size > 2, enter = Motion.unfold(reduced), exit = Motion.fold(reduced)) {
                RouteChoices(audio) { onRoute(it); routesOpen = false }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MuteControl(audio, onMute, Modifier.weight(1f))
                SpeakerControl(audio, onRoute, { routesOpen = !routesOpen }, Modifier.weight(1f))
            }
            Spacer(Modifier.height(16.dp))
        }
        EndCall(onEnd)
    }
}

@Composable
private fun ColumnScope.EndCall(onEnd: () -> Unit) {
    ActionButton(stringResource(R.string.call_end), R.drawable.ic_call_end, ButtonLooks.End, onEnd, Modifier.fillMaxWidth())
    Spacer(Modifier.height(12.dp))
}

// ---------------------------------------------------------------- Active (Figma 14:59, 14:62)

/** What the in-call buttons do; null leaves a button disabled. */
class ActiveHandlers(
    val mute: () -> Unit,
    val keypad: (Boolean) -> Unit,
    val route: (AudioRoute) -> Unit,
    val hold: () -> Unit,
    val digit: (Char) -> Unit,
    val end: () -> Unit,
    val addCall: (() -> Unit)? = null,
    val swap: (() -> Unit)? = null,
    /** Joins this call and the one on hold into a conference. */
    val merge: (() -> Unit)? = null,
    /** "More" → Message: opens the SMS app for this number. */
    val message: (() -> Unit)? = null,
    /** "More" → Add contact, for numbers not in contacts. */
    val save: (() -> Unit)? = null,
    val video: VideoHandlers? = null,
)

private enum class ActiveView { Voice, Keypad, Video }

@Composable
fun ActiveCallScreen(
    call: CallState.Active,
    showKeypad: Boolean,
    handlers: ActiveHandlers,
    elapsedOverride: Long? = null,
    recording: RecordingUi? = null,
    onRecording: (() -> Unit)? = null,
) {
    var elapsed by remember { mutableLongStateOf(elapsedOverride ?: 0L) }
    if (elapsedOverride == null) {
        LaunchedEffect(call.connectedAt) {
            while (true) {
                val ms = SystemClock.elapsedRealtime() - call.connectedAt
                elapsed = ms / 1000
                delay(1000 - ms % 1000)
            }
        }
    }
    val timer = if (call.onHold) stringResource(R.string.call_status_on_hold) else CallReducer.formatDuration(elapsed)
    val reduced = LocalReducedMotion.current
    val view = when {
        call.video.on && !call.onHold -> ActiveView.Video
        showKeypad -> ActiveView.Keypad
        else -> ActiveView.Voice
    }
    AnimatedContent(view, Modifier.fillMaxSize(), transitionSpec = { Motion.panel(targetState != ActiveView.Voice, reduced) }, label = "active") { shown ->
        if (shown == ActiveView.Video) {
            VideoCallScreen(call, timer, handlers) {
                // A recording that is going on can be stopped; a new one starts from a voice call.
                if (recording is RecordingUi.On) RecordingControl(recording, onRecording)
                if (call.other != null) OtherCallBar(call.other, handlers.swap, handlers.merge.takeIf { call.canMerge })
            }
        } else if (shown == ActiveView.Keypad) {
            val header = if (call.sim != null) stringResource(R.string.call_number_and_sim, timer, call.sim) else timer
            InCallKeypad(call.party, header, onHide = { handlers.keypad(false) }, handlers.digit, handlers.end)
        } else {
            ActiveCall(call, timer, handlers, recording, onRecording)
        }
    }
}

@Composable
internal fun routeLabel(route: AudioRoute) = stringResource(
    when (route) {
        AudioRoute.Earpiece -> R.string.route_phone
        AudioRoute.Speaker -> R.string.call_speaker
        AudioRoute.Wired -> R.string.route_headset
        AudioRoute.Bluetooth -> R.string.route_bluetooth
    },
)

@Composable
private fun MuteControl(audio: AudioSnapshot, onMute: () -> Unit, modifier: Modifier) = CallControl(
    stringResource(R.string.call_mute), R.drawable.ic_mic_off, onMute, modifier,
    audio.muted, stringResource(R.string.toggle_on), stringResource(R.string.toggle_off),
)

/** Speaker on or off; with a headset or Bluetooth there are more than two places for the sound, so it opens a choice. */
@Composable
private fun SpeakerControl(audio: AudioSnapshot, onRoute: (AudioRoute) -> Unit, onChoose: () -> Unit, modifier: Modifier) {
    val on = stringResource(R.string.toggle_on)
    val off = stringResource(R.string.toggle_off)
    if (audio.routes.size > 2) {
        CallControl(routeLabel(audio.route), R.drawable.ic_speaker, onChoose, modifier, audio.route == AudioRoute.Speaker || audio.route == AudioRoute.Bluetooth, on, off)
    } else {
        val speaker = audio.route == AudioRoute.Speaker
        val quiet = audio.routes.firstOrNull { it != AudioRoute.Speaker } ?: AudioRoute.Earpiece
        CallControl(stringResource(R.string.call_speaker), R.drawable.ic_speaker, { onRoute(if (speaker) quiet else AudioRoute.Speaker) }, modifier, speaker, on, off)
    }
}

@Composable
private fun RouteChoices(audio: AudioSnapshot, onRoute: (AudioRoute) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AudioRoute.entries.filter { it in audio.routes }.forEach { route ->
            CallControl(
                routeLabel(route), if (route == AudioRoute.Earpiece) R.drawable.ic_phone else R.drawable.ic_speaker,
                { onRoute(route) }, Modifier.weight(1f), route == audio.route,
                stringResource(R.string.state_selected), "",
            )
        }
    }
}

private enum class Panel { None, Routes, More }

@Composable
private fun ActiveCall(call: CallState.Active, timer: String, handlers: ActiveHandlers, recording: RecordingUi?, onRecording: (() -> Unit)?) {
    val on = stringResource(R.string.toggle_on)
    val off = stringResource(R.string.toggle_off)
    val audio = AudioSnapshot(call.muted, call.route, call.routes)
    val canSave = call.party.name == null && call.party.number.isNotBlank() && handlers.save != null
    val canVideo = call.video.canStart && call.video.request == VideoRequest.None && handlers.video != null
    val hasMore = call.party.number.isNotBlank() && (handlers.message != null || canSave || canVideo)
    var panel by rememberSaveable { mutableStateOf(Panel.None) }
    if (panel == Panel.Routes && call.routes.size <= 2) panel = Panel.None
    val reduced = LocalReducedMotion.current
    CallLayout(
        topPadding = 32.dp, spacing = 12.dp,
        above = {
            StatusPill(stringResource(if (call.onHold) R.string.call_status_on_hold else R.string.call_status_active), tone = PillTone.Green)
            Spacer(Modifier.height(12.dp))
        },
        portraitSize = 132.dp,
        portrait = { size -> PortraitRim(call.party.name, size, photoUri = call.party.photoUri) },
        below = {
            Spacer(Modifier.height(2.dp))
            CallerName(call.party.title())
            NetworkNameLabel(call.party)
            DText(timer, DialerType.Number, DialerColors.Text, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            VideoNote(call.video, handlers.video)
            if (recording != null) RecordingControl(recording, onRecording)
            if (call.other != null) OtherCallBar(call.other, handlers.swap, handlers.merge.takeIf { call.canMerge })
            // One column, so a closed panel leaves no extra gap above the controls.
            Column {
                AnimatedContent(panel, Modifier.fillMaxWidth(), transitionSpec = { Motion.panel(targetState != Panel.None, reduced) }, label = "panel") { shown ->
                    when (shown) {
                        Panel.Routes -> RouteChoices(audio) { handlers.route(it); panel = Panel.None }
                        Panel.More -> Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (canVideo) {
                                CallControl(stringResource(R.string.call_video_start), R.drawable.ic_video, { panel = Panel.None; handlers.video.start() }, Modifier.weight(1f))
                            }
                            if (handlers.message != null) {
                                CallControl(stringResource(R.string.action_message), R.drawable.ic_message, { panel = Panel.None; handlers.message.invoke() }, Modifier.weight(1f))
                            }
                            if (canSave) {
                                CallControl(stringResource(R.string.action_add_contact), R.drawable.ic_plus, { panel = Panel.None; handlers.save.invoke() }, Modifier.weight(1f))
                            }
                        }
                        Panel.None -> Spacer(Modifier.fillMaxWidth())
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MuteControl(audio, handlers.mute, Modifier.weight(1f))
                    CallControl(stringResource(R.string.call_keypad), R.drawable.ic_keypad, { handlers.keypad(true) }, Modifier.weight(1f))
                    SpeakerControl(audio, handlers.route, { panel = if (panel == Panel.Routes) Panel.None else Panel.Routes }, Modifier.weight(1f))
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CallControl(stringResource(R.string.call_hold), R.drawable.ic_hold, handlers.hold, Modifier.weight(1f), call.onHold, on, off, enabled = call.canHold)
                CallControl(
                    stringResource(R.string.call_add), R.drawable.ic_add_call, { handlers.addCall?.invoke() }, Modifier.weight(1f),
                    enabled = call.canAddCall && handlers.addCall != null,
                )
                CallControl(
                    stringResource(R.string.call_more), R.drawable.ic_more,
                    { panel = if (panel == Panel.More) Panel.None else Panel.More }, Modifier.weight(1f), enabled = hasMore,
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        EndCall(handlers.end)
    }
}

/** The call recorder's row on the active call screen (the :recorder module); not in Figma. */
sealed interface RecordingUi {
    /** Microphone or accessibility service missing: the button opens Recordings (test). */
    data object NotSetUp : RecordingUi
    data object Ready : RecordingUi
    /** [startedAt] is SystemClock.elapsedRealtime(); [level] is 0..1. */
    data class On(val startedAt: Long, val level: Float) : RecordingUi
    data class Failed(val reason: String) : RecordingUi
}

/**
 * Call recording: "Record this call", then a timer and a sound-level meter while recording
 * (so it's clear at once whether sound is arriving), and "Stop". Not in Figma.
 */
@Composable
private fun RecordingControl(state: RecordingUi, onClick: (() -> Unit)?) {
    val res = LocalResources.current
    val short = LocalDensity.current.fontScale >= 1.5f
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    if (state is RecordingUi.On) LaunchedEffect(state.startedAt) {
        while (true) { now = SystemClock.elapsedRealtime(); delay(500) }
    }
    val (title, detail, button) = when (state) {
        RecordingUi.NotSetUp -> Triple(res.getString(R.string.recording_not_set_up), res.getString(R.string.recording_not_set_up_body), res.getString(R.string.recording_set_up))
        RecordingUi.Ready -> Triple(res.getString(R.string.recording_ready), res.getString(R.string.recording_ready_body), res.getString(R.string.recording_record))
        is RecordingUi.On -> Triple(
            res.getString(R.string.recording_on, CallReducer.formatDuration(((now - state.startedAt) / 1000).coerceAtLeast(0))),
            res.getString(R.string.recording_on_body), res.getString(R.string.recording_stop),
        )
        is RecordingUi.Failed -> Triple(res.getString(R.string.recording_failed), state.reason, res.getString(R.string.recording_ok))
    }
    val on = state is RecordingUi.On
    Row(
        Modifier.fillMaxWidth().heightIn(min = if (short) 48.dp else 56.dp)
            .glass(Radii.R16, border = if (on) DialerColors.End.copy(alpha = 0.45f) else DialerColors.BorderCard, lift = Lift.Key)
            .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DIcon(R.drawable.ic_record, if (on) DialerColors.End else DialerColors.Secondary, 19.dp)
        Column(
            Modifier.weight(1f).semantics(mergeDescendants = true) {
                if (on) liveRegion = LiveRegionMode.Polite
            },
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            DText(title, DialerType.Caption, DialerColors.Text, minSize = 9.sp)
            if (state is RecordingUi.On) LevelMeter(state.level)
            else if (!short) DText(detail, DialerType.Caption, DialerColors.Secondary, maxLines = 2)
        }
        if (onClick != null) SmallButton(button, onClick)
    }
}

/** How loud the recording is right now: a bar that fills with the sound. */
@Composable
private fun LevelMeter(level: Float) {
    // Square root so quiet speech still shows; the other person is usually much quieter.
    val shown = kotlin.math.sqrt(level.coerceIn(0f, 1f))
    val bar = animateFloatAsState(shown, tween(120), label = "level")
    val percent = (shown * 100).toInt()
    val cd = stringResource(R.string.cd_recording_level, percent)
    Box(
        Modifier.fillMaxWidth().height(6.dp).background(DialerColors.BorderCard, Radii.Round)
            .drawBehind { drawRoundRect(DialerColors.Call, size = size.copy(width = size.width * bar.value.coerceAtLeast(0.02f)), cornerRadius = CornerRadius(size.height / 2)) }
            .clearAndSetSemantics { contentDescription = cd },
    )
}

/** The other call while two are going on: who it is, "Swap" to talk to them instead, and "Merge". */
@Composable
private fun OtherCallBar(other: CallParty, onSwap: (() -> Unit)?, onMerge: (() -> Unit)?) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 60.dp)
            .glass(Radii.R20, border = DialerColors.BorderCard, lift = Lift.Key)
            .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Large font sizes: the buttons go under the name, which keeps the full width.
        val stacked = LocalDensity.current.fontScale >= 1.5f
        Avatar(other.name ?: "", 36.dp, photoUri = other.photoUri)
        Column(Modifier.weight(1f)) {
            DText(CallerText.label(LocalResources.current, other), DialerType.Name, DialerColors.Text, maxLines = if (stacked) 2 else 1)
            DText(stringResource(R.string.call_status_on_hold), DialerType.Details, DialerColors.Secondary)
            if (stacked) Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (onMerge != null) SmallButton(stringResource(R.string.call_merge), onMerge)
                if (onSwap != null) SmallButton(stringResource(R.string.call_swap), onSwap)
            }
        }
        if (!stacked && onMerge != null) SmallButton(stringResource(R.string.call_merge), onMerge)
        if (!stacked && onSwap != null) SmallButton(stringResource(R.string.call_swap), onSwap)
    }
}

/** "09 In-call keypad": the call shrinks to a header and the digits pressed show above the keys. */
@Composable
private fun InCallKeypad(party: CallParty, timer: String, onHide: () -> Unit, onDigit: (Char) -> Unit, onEnd: () -> Unit) {
    var digits by rememberSaveable { mutableStateOf("") }
    Column(Modifier.callPadding()) {
        Spacer(Modifier.height(12.dp))
        Row(
            Modifier.fillMaxWidth().heightIn(min = 68.dp)
                .glass(Radii.R22, Glass.Surface, DialerColors.BorderRim, Lift.Call)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PortraitRim(party.name, 44.dp, photoUri = party.photoUri)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                DText(party.title(), DialerType.Name, DialerColors.Text)
                DText(timer, DialerType.Details, DialerColors.Secondary)
            }
            RoundIconButton(R.drawable.ic_chevron_down, stringResource(R.string.cd_hide_keypad), onHide, style = RoundStyle.Header)
        }
        Spacer(Modifier.height(24.dp))
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            DText(stringResource(R.string.call_keypad_label).uppercase(), DialerType.Eyebrow, DialerColors.Secondary)
            DText(
                digits, DialerType.Number, DialerColors.Text,
                Modifier.heightIn(min = 40.dp).semantics { liveRegion = LiveRegionMode.Polite },
                minSize = 20.sp,
            )
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
            val keyHeight: Dp = ((maxHeight.value - 3 * Dimens.KeyGap.value) / 4f).dp.coerceIn(Dimens.KeyHeightMin, Dimens.KeyHeight)
            DialKeys(keyHeight, onKey = { digits = (digits + it).takeLast(40); onDigit(it) })
        }
        Spacer(Modifier.height(16.dp))
        EndCall(onEnd)
    }
}

// ---------------------------------------------------------------- Previews

private val Meera = CallParty("+919810044218", "Meera Sen", "Mobile")
private val Stranger = CallParty("+917000012345")
private val NoOp = IncomingHandlers({}, {}, {}, {}, {}, {}, {}, {})
private val ActiveNoOp = ActiveHandlers({}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {})

@Preview(widthDp = 384, heightDp = 853)
@Composable
private fun IncomingPreview() = ScreenPreview(Light.Incoming) { IncomingCallScreen(Meera, NoOp, sim = "SIM 1") }

@Preview(widthDp = 384, heightDp = 853)
@Composable
private fun IncomingUnknownPreview() = ScreenPreview(Light.Unknown) { IncomingCallScreen(Stranger, NoOp, sim = "SIM 1") }

@Preview(widthDp = 384, heightDp = 853)
@Composable
private fun OutgoingPreview() = ScreenPreview(Light.Calling) { OutgoingCallScreen(Meera, {}, sim = "SIM 1") }

@Preview(widthDp = 384, heightDp = 853)
@Composable
private fun ActivePreview() = ScreenPreview(Light.Active) {
    ActiveCallScreen(CallState.Active(Meera, 0L, route = AudioRoute.Speaker, canHold = true, canAddCall = true), showKeypad = false, ActiveNoOp, elapsedOverride = 156)
}

@Preview(widthDp = 384, heightDp = 853)
@Composable
private fun InCallKeypadPreview() = ScreenPreview(Light.InCallKeypad) {
    ActiveCallScreen(CallState.Active(Meera, 0L, sim = "SIM 1"), showKeypad = true, ActiveNoOp, elapsedOverride = 156)
}
