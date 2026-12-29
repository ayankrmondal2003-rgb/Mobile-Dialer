package com.ayan.dialer.ui.recordings

import androidx.compose.animation.AnimatedContent
import com.ayan.dialer.ui.theme.LocalReducedMotion
import com.ayan.dialer.ui.theme.Motion
import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ayan.dialer.R
import com.ayan.dialer.call.CallReducer
import com.ayan.dialer.call.CallerText
import com.ayan.dialer.model.CallDirection
import com.ayan.dialer.model.CallLogEntry
import com.ayan.dialer.recorder.CallRecorder
import com.ayan.dialer.recorder.KeepRecordings
import com.ayan.dialer.ui.components.BackHeader
import com.ayan.dialer.ui.components.DText
import com.ayan.dialer.ui.components.EmptyState
import com.ayan.dialer.ui.components.Lift
import com.ayan.dialer.ui.components.SectionLabel
import com.ayan.dialer.ui.components.SegmentedChoice
import com.ayan.dialer.ui.components.SmallButton
import com.ayan.dialer.ui.components.SmallIconButton
import com.ayan.dialer.ui.components.glass
import com.ayan.dialer.ui.theme.DialerColors
import com.ayan.dialer.ui.theme.DialerType
import com.ayan.dialer.ui.components.ToggleCard
import com.ayan.dialer.ui.theme.Dimens
import com.ayan.dialer.ui.theme.Radii
import com.ayan.dialer.ui.theme.ScreenPreview
import com.ayan.dialer.domain.Grouping
import java.io.File
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Date

/** A recording and the call it was made during (null if it can't be found in the call log). */
data class RecordingItem(val recording: CallRecorder.Recording, val call: CallLogEntry?)

data class RecordingsUiState(
    val setup: CallRecorder.Setup = CallRecorder.Setup(microphone = false, accessibility = false),
    val items: List<RecordingItem> = emptyList(),
    /** "Even out voices" (the voice leveller) for the next recordings. */
    val evenOut: Boolean = true,
    /** "Keep recordings": how long before they're deleted (Forever: never). */
    val keep: KeepRecordings = KeepRecordings.Forever,
    /** A shorter period that would delete recordings now, waiting for the owner to confirm. */
    val confirmKeep: KeepChoice? = null,
)

/** Switching to [keep] would delete [deletes] saved recordings at once. */
data class KeepChoice(val keep: KeepRecordings, val deletes: Int)

/**
 * "Call recording": not in Figma. The setup Android needs (microphone, accessibility service) and
 * every recording, with who it was with. Recordings stay in the app's private storage.
 */
@Composable
fun RecordingsScreen(
    state: RecordingsUiState,
    playing: File?,
    onBack: () -> Unit,
    onAllowMicrophone: () -> Unit,
    onOpenAccessibility: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onPlay: (CallRecorder.Recording) -> Unit,
    onDelete: (CallRecorder.Recording) -> Unit,
    onEvenOut: (Boolean) -> Unit = {},
    onShare: (CallRecorder.Recording) -> Unit = {},
    onKeep: (KeepRecordings) -> Unit = {},
    onConfirmKeep: () -> Unit = {},
    onCancelKeep: () -> Unit = {},
) {
    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState())
            .padding(start = Dimens.ScreenH, end = Dimens.ScreenH, top = Dimens.ScreenTop, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        BackHeader(stringResource(R.string.recordings_title), onBack)
        Spacer(Modifier.height(8.dp))
        DText(stringResource(R.string.recordings_intro), DialerType.Details, DialerColors.Secondary, maxLines = Int.MAX_VALUE)
        Spacer(Modifier.height(12.dp))

        val setup = state.setup
        // Once everything is set up, the steps make way for the recordings.
        if (!setup.ready) {
            SectionLabel(stringResource(R.string.recordings_setup))
            Step(
                stringResource(R.string.recordings_step_mic), stringResource(R.string.recordings_step_mic_body),
                done = setup.microphone, action = stringResource(R.string.recordings_allow), onAction = onAllowMicrophone,
            )
            Step(
                stringResource(R.string.recordings_step_a11y), stringResource(R.string.recordings_step_a11y_body),
                done = setup.accessibility, action = stringResource(R.string.recordings_open_settings), onAction = onOpenAccessibility,
            )
            if (!setup.accessibility) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    DText(stringResource(R.string.recordings_restricted), DialerType.Caption, DialerColors.Secondary, Modifier.weight(1f), maxLines = Int.MAX_VALUE)
                    SmallButton(stringResource(R.string.recordings_app_info), onOpenAppInfo)
                }
            }
            Spacer(Modifier.height(12.dp))
        }

        SectionLabel(stringResource(R.string.recordings_sound))
        ToggleCard(stringResource(R.string.recordings_even_out), stringResource(R.string.recordings_even_out_body), state.evenOut, onEvenOut)
        Spacer(Modifier.height(12.dp))

        SectionLabel(stringResource(R.string.recordings_keep))
        KeepChoiceRow(state.keep, state.confirmKeep, onKeep, onConfirmKeep, onCancelKeep)
        Spacer(Modifier.height(12.dp))

        SectionLabel(stringResource(R.string.recordings_saved))
        if (state.items.isEmpty()) {
            EmptyState(R.drawable.ic_record, stringResource(R.string.recordings_empty_title), stringResource(R.string.recordings_empty_body))
        } else {
            val res = LocalResources.current
            state.items.forEach { item ->
                val call = item.call
                val who = if (call != null) CallerText.label(res, call.name, call.number, call.hidden) else stringResource(R.string.recordings_no_call)
                key(item.recording.file) {
                    RecordingRow(
                        who, recordingWhen(item.recording) + " · " + recordingLength(item.recording),
                        item.recording.file == playing, { onPlay(item.recording) }, { onDelete(item.recording) },
                        onShare = { onShare(item.recording) },
                    )
                }
            }
        }
        if (setup.ready) {
            Spacer(Modifier.height(12.dp))
            DText(stringResource(R.string.recordings_setup_done), DialerType.Caption, DialerColors.Secondary, maxLines = Int.MAX_VALUE)
        }
    }
}

/** "Today · 10:40 pm", "Yesterday · …", or the date and time, as in a contact's call history. */
@Composable
fun recordingWhen(recording: CallRecorder.Recording): String {
    val day = when (val d = Grouping.dayOf(recording.startMillis, System.currentTimeMillis(), ZoneId.systemDefault())) {
        Grouping.Day.Today -> stringResource(R.string.recents_today)
        Grouping.Day.Yesterday -> stringResource(R.string.recents_yesterday)
        is Grouping.Day.Date -> d.date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
    }
    val time = DateFormat.getTimeFormat(LocalContext.current).format(Date(recording.startMillis))
    return stringResource(R.string.details_call_time, day, time)
}

/** "01:32". */
fun recordingLength(recording: CallRecorder.Recording): String = CallReducer.formatDuration(recording.durationMillis / 1000)

/**
 * One recording: what it is, Play / Stop, Share (the system share sheet) and Delete (tap twice).
 * Used here and on contact details. At large font sizes the buttons go under the text.
 */
@Composable
fun RecordingRow(
    title: String,
    detail: String,
    playing: Boolean,
    onPlay: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    onShare: () -> Unit = {},
) {
    var confirm by remember { mutableStateOf(false) }
    val reduced = LocalReducedMotion.current
    val play = stringResource(if (playing) R.string.recordings_stop else R.string.recordings_play)
    val delete = stringResource(R.string.recordings_delete)
    val sure = stringResource(R.string.recordings_delete_confirm)
    val onDeleteTap = { if (confirm) onDelete() else confirm = true }
    val share = stringResource(R.string.recordings_share)
    // Three buttons leave less room for the text, so they go under it a little earlier than elsewhere.
    val stacked = LocalDensity.current.fontScale >= 1.3f
    val buttons: @Composable () -> Unit = {
        SmallButton(play, onPlay)
        SmallIconButton(R.drawable.ic_share, share, onShare)
        // Bin icon; the first tap turns it into "Sure?", the second deletes.
        AnimatedContent(confirm, transitionSpec = { Motion.swap(reduced) }, contentAlignment = Alignment.Center, label = "delete") { asking ->
            if (asking) SmallButton(sure, onDeleteTap) else SmallIconButton(R.drawable.ic_delete, delete, onDeleteTap)
        }
    }
    Row(
        modifier.fillMaxWidth().heightIn(min = Dimens.RowHeight)
            .glass(Radii.R22, border = DialerColors.BorderCard, lift = Lift.Card)
            .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            DText(title, DialerType.Name, if (playing) DialerColors.Call else DialerColors.Text, maxLines = 2)
            DText(detail, DialerType.Details, DialerColors.Secondary, maxLines = 2)
            if (stacked) Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                buttons()
            }
        }
        if (!stacked) Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) { buttons() }
    }
}

/** "1 year", "90 days", … for [keep]. */
@Composable
private fun keepLabel(keep: KeepRecordings): String = stringResource(
    when (keep) {
        KeepRecordings.Forever -> R.string.recordings_keep_forever
        KeepRecordings.Year -> R.string.recordings_keep_year
        KeepRecordings.Days90 -> R.string.recordings_keep_90
        KeepRecordings.Days30 -> R.string.recordings_keep_30
    },
)

/**
 * "Keep recordings": Forever / 1 year / 90 days / 30 days, and what that means. A period that
 * would delete recordings now asks first, saying how many.
 */
@Composable
private fun KeepChoiceRow(
    keep: KeepRecordings,
    confirm: KeepChoice?,
    onKeep: (KeepRecordings) -> Unit,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
) {
    val shown = confirm?.keep ?: keep
    SegmentedChoice(
        KeepRecordings.entries.map { it.name to keepLabel(it) },
        shown.name,
        // Tapping the chosen one again keeps it (the control would otherwise clear it).
        { id -> id?.let { onKeep(KeepRecordings.valueOf(it)) } },
        stringResource(R.string.state_selected),
        // Four in a row get too small at large font sizes: two rows of two.
        perRow = if (LocalDensity.current.fontScale >= 1.5f) 2 else 4,
    )
    if (confirm != null) {
        Column(
            Modifier.fillMaxWidth()
                .glass(Radii.R22, border = DialerColors.BorderCard, lift = Lift.Card)
                .semantics { liveRegion = LiveRegionMode.Polite }
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            DText(
                pluralStringResource(R.plurals.recordings_keep_confirm, confirm.deletes, confirm.deletes, keepLabel(confirm.keep)),
                DialerType.Details, DialerColors.Text, maxLines = Int.MAX_VALUE,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SmallButton(stringResource(R.string.recordings_keep_delete_now), onConfirm)
                SmallButton(stringResource(R.string.recordings_keep_cancel), onCancel)
            }
        }
    } else {
        DText(
            if (keep == KeepRecordings.Forever) stringResource(R.string.recordings_keep_body_forever)
            else stringResource(R.string.recordings_keep_body, keepLabel(keep)),
            DialerType.Caption, DialerColors.Secondary, maxLines = Int.MAX_VALUE,
        )
    }
}

@Composable
private fun Step(title: String, body: String, done: Boolean, action: String, onAction: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = Dimens.RowHeight)
            .glass(Radii.R22, border = DialerColors.BorderCard, lift = Lift.Card)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            DText(title, DialerType.Name, DialerColors.Text, maxLines = 2)
            DText(body, DialerType.Details, DialerColors.Secondary, maxLines = Int.MAX_VALUE)
        }
        if (done) DText(stringResource(R.string.recordings_done), DialerType.Action, DialerColors.Call)
        else SmallButton(action, onAction)
    }
}

@Preview(widthDp = 384, heightDp = 853)
@Composable
private fun RecordingsPreview() = ScreenPreview {
    val now = System.currentTimeMillis()
    RecordingsScreen(
        RecordingsUiState(
            CallRecorder.Setup(microphone = true, accessibility = false),
            listOf(
                RecordingItem(
                    CallRecorder.Recording(File("a.m4a"), now - 3_600_000, 92_000),
                    CallLogEntry(1, "+919810044218", "Meera Sen", CallDirection.Outgoing, now - 3_620_000, 120),
                ),
            ),
        ),
        null, {}, {}, {}, {}, {}, {},
    )
}
