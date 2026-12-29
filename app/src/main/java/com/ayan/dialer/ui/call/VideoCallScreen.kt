package com.ayan.dialer.ui.call

import android.view.Surface
import androidx.compose.foundation.AndroidExternalSurface
import androidx.compose.foundation.AndroidExternalSurfaceZOrder
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ayan.dialer.R
import com.ayan.dialer.call.AudioRoute
import com.ayan.dialer.call.CallState
import com.ayan.dialer.call.CallVideo
import com.ayan.dialer.call.CallerText
import com.ayan.dialer.call.VideoProblem
import com.ayan.dialer.call.VideoRequest
import com.ayan.dialer.call.VideoSurface
import com.ayan.dialer.ui.components.ActionButton
import com.ayan.dialer.ui.components.ButtonLooks
import com.ayan.dialer.ui.components.CallControl
import com.ayan.dialer.ui.components.DText
import com.ayan.dialer.ui.components.Lift
import com.ayan.dialer.ui.components.glass
import com.ayan.dialer.ui.theme.DialerColors
import com.ayan.dialer.ui.theme.DialerType
import com.ayan.dialer.ui.theme.Dimens
import com.ayan.dialer.ui.theme.Radii

/** What the video buttons do, and where the pictures can be drawn. */
class VideoHandlers(
    val start: () -> Unit,
    val stop: () -> Unit,
    val accept: () -> Unit,
    val refuse: () -> Unit,
    val flip: () -> Unit,
    /** A surface came (true) or is about to go (false). */
    val surface: (VideoSurface, Surface, Boolean) -> Unit,
)

private val TopShade = Brush.verticalGradient(listOf(DialerColors.Background.copy(alpha = 0.72f), Color.Transparent))
private val BottomShade = Brush.verticalGradient(listOf(Color.Transparent, DialerColors.Background.copy(alpha = 0.86f)))

/**
 * An operator video call (not in Figma): their picture behind everything, the own one small in the
 * corner, and only the buttons a video call needs. Hold and the keypad are back after "Stop video".
 */
@Composable
internal fun VideoCallScreen(
    call: CallState.Active,
    timer: String,
    handlers: ActiveHandlers,
    others: @Composable () -> Unit,
) {
    val video = call.video
    val actions = handlers.video
    Box(Modifier.fillMaxSize()) {
        if (video.receiving) {
            val theirs = stringResource(R.string.cd_video_theirs)
            VideoPicture(
                VideoSurface.Remote, actions, null, AndroidExternalSurfaceZOrder.Behind,
                Modifier.align(Alignment.Center).aspectRatio(video.peerRatio).semantics { contentDescription = theirs },
            )
        }
        if (!video.receiving || video.paused) {
            DText(
                stringResource(if (video.paused) R.string.video_paused else R.string.video_waiting), DialerType.Name, DialerColors.Secondary,
                Modifier.align(Alignment.Center).padding(Dimens.ScreenH), maxLines = 3, align = TextAlign.Center,
            )
        }
        Row(
            Modifier.fillMaxWidth().background(TopShade).statusBarsPadding()
                .padding(start = Dimens.ScreenH, end = Dimens.ScreenH, top = Dimens.ScreenTop, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                DText(
                    CallerText.title(LocalResources.current, call.party), DialerType.Number, DialerColors.Text,
                    Modifier.semantics { heading() }, minSize = 20.sp, maxLines = 2,
                )
                if (call.party.isNamedByNetwork) DText(stringResource(R.string.call_name_from_network), DialerType.Caption, DialerColors.Secondary)
                DText(timer, DialerType.Details, DialerColors.Text)
            }
            if (video.sending) {
                val window = LocalWindowInfo.current.containerSize
                val yours = stringResource(R.string.cd_video_yours)
                val size = if (video.cameraWidth > 0 && video.cameraHeight > 0) IntSize(video.cameraWidth, video.cameraHeight) else null
                VideoPicture(
                    VideoSurface.Preview, actions, size, AndroidExternalSurfaceZOrder.MediaOverlay,
                    Modifier.width(Dimens.VideoPreview).aspectRatio(video.previewRatio(window.height >= window.width))
                        .border(1.dp, DialerColors.BorderAction).semantics { contentDescription = yours },
                )
            }
        }
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(BottomShade).navigationBarsPadding()
                .padding(start = Dimens.ScreenH, end = Dimens.ScreenH, top = 32.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            VideoNote(video, actions)
            others()
            VideoControls(call, handlers)
            Spacer(Modifier.height(8.dp))
            ActionButton(stringResource(R.string.call_end), R.drawable.ic_call_end, ButtonLooks.End, handlers.end, Modifier.fillMaxWidth())
            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun VideoControls(call: CallState.Active, handlers: ActiveHandlers) {
    val on = stringResource(R.string.toggle_on)
    val off = stringResource(R.string.toggle_off)
    val video = handlers.video
    val sound: @Composable (Modifier) -> Unit = { m ->
        CallControl(stringResource(R.string.call_mute), R.drawable.ic_mic_off, handlers.mute, m, call.muted, on, off)
        // Goes round the places the sound can play: loudspeaker, phone, headset, Bluetooth.
        CallControl(
            routeLabel(call.route), R.drawable.ic_speaker,
            {
                val routes = AudioRoute.entries.filter { it in call.routes }
                if (routes.isNotEmpty()) handlers.route(routes[(routes.indexOf(call.route) + 1) % routes.size])
            },
            m, call.speaker, on, off,
        )
    }
    val camera: @Composable (Modifier) -> Unit = { m ->
        CallControl(stringResource(R.string.call_video_flip), R.drawable.ic_flip_camera, { video?.flip?.invoke() }, m, enabled = video != null && call.video.sending)
        if (call.video.sending) {
            CallControl(stringResource(R.string.call_video_stop), R.drawable.ic_video_off, { video?.stop?.invoke() }, m, enabled = video != null)
        } else {
            CallControl(stringResource(R.string.call_video_start), R.drawable.ic_video, { video?.start?.invoke() }, m, enabled = video != null)
        }
    }
    if (LocalDensity.current.fontScale >= 1.5f) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { sound(Modifier.weight(1f)) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { camera(Modifier.weight(1f)) }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            sound(Modifier.weight(1f))
            camera(Modifier.weight(1f))
        }
    }
}

/** A drawing surface the phone's calling system puts video on. */
@Composable
private fun VideoPicture(which: VideoSurface, handlers: VideoHandlers?, size: IntSize?, order: AndroidExternalSurfaceZOrder, modifier: Modifier) {
    AndroidExternalSurface(modifier, zOrder = order, surfaceSize = size ?: IntSize.Zero) {
        onSurface { surface, _, _ ->
            handlers?.surface?.invoke(which, surface, true)
            surface.onDestroyed { handlers?.surface?.invoke(which, this, false) }
        }
    }
}

/** Asking for video, being asked, or why it didn't start. Nothing when there's nothing to say. */
@Composable
internal fun VideoNote(video: CallVideo, handlers: VideoHandlers?) {
    if (video.request == VideoRequest.Received) {
        Column(
            Modifier.fillMaxWidth().glass(Radii.R20, border = DialerColors.BorderCard, lift = Lift.Key).padding(12.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            DText(stringResource(R.string.video_asked), DialerType.Name, DialerColors.Text, maxLines = 2)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ActionButton(stringResource(R.string.video_refuse), null, ButtonLooks.Utility, { handlers?.refuse?.invoke() }, Modifier.weight(1f))
                ActionButton(stringResource(R.string.video_accept), R.drawable.ic_video, ButtonLooks.Call, { handlers?.accept?.invoke() }, Modifier.weight(1f))
            }
        }
        return
    }
    val text = when {
        video.request == VideoRequest.Sent -> R.string.video_asking
        video.problem == VideoProblem.Declined -> R.string.video_declined
        video.problem == VideoProblem.NoAnswer -> R.string.video_no_answer
        video.problem == VideoProblem.Failed -> R.string.video_failed
        video.problem == VideoProblem.Camera -> R.string.video_camera_failed
        else -> return
    }
    DText(
        stringResource(text), DialerType.Details, DialerColors.Text,
        Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }, maxLines = 2, align = TextAlign.Center,
    )
}
