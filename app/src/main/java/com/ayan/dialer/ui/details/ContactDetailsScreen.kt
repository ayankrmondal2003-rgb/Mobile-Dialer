package com.ayan.dialer.ui.details

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ayan.dialer.R
import com.ayan.dialer.data.android.Sim
import com.ayan.dialer.data.sample.SampleData
import com.ayan.dialer.domain.Grouping
import com.ayan.dialer.domain.PhoneFormat
import com.ayan.dialer.model.CallDirection
import com.ayan.dialer.model.CallLogEntry
import com.ayan.dialer.recorder.CallRecorder
import com.ayan.dialer.ui.recordings.RecordingRow
import com.ayan.dialer.ui.recordings.recordingLength
import com.ayan.dialer.ui.recordings.recordingWhen
import com.ayan.dialer.ui.components.ActionButton
import com.ayan.dialer.ui.components.Avatar
import com.ayan.dialer.ui.components.BackHeader
import com.ayan.dialer.ui.components.ButtonLooks
import com.ayan.dialer.ui.components.DIcon
import com.ayan.dialer.ui.components.DText
import com.ayan.dialer.ui.components.Lift
import com.ayan.dialer.ui.components.SectionLabel
import com.ayan.dialer.ui.components.SegmentedChoice
import com.ayan.dialer.ui.components.SmallButton
import com.ayan.dialer.ui.components.glass
import com.ayan.dialer.ui.theme.DialerColors
import com.ayan.dialer.ui.theme.DialerType
import com.ayan.dialer.ui.theme.Dimens
import com.ayan.dialer.ui.theme.Radii
import com.ayan.dialer.ui.theme.ScreenPreview
import java.io.File
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Date

/**
 * Figma "04 Contact details", also used for a number from Recents that isn't a contact ("Number
 * details": Save instead of Edit). "Calling preference" shows only on phones with two SIMs, and
 * Block only while Dialer is the default phone app (Android's blocked list needs that).
 */
@Composable
fun ContactDetailsScreen(
    state: ContactDetailsUiState,
    onBack: () -> Unit,
    onCall: () -> Unit,
    onMessage: () -> Unit,
    modifier: Modifier = Modifier,
    onEdit: () -> Unit = {},
    onSave: () -> Unit = {},
    onSim: (String?) -> Unit = {},
    onToggleBlock: () -> Unit = {},
    onBlockedList: () -> Unit = {},
    playing: File? = null,
    onPlay: (CallRecorder.Recording) -> Unit = {},
    onDeleteRecording: (CallRecorder.Recording) -> Unit = {},
    onShareRecording: (CallRecorder.Recording) -> Unit = {},
    /** Null when no SIM can place operator video calls. */
    onVideo: (() -> Unit)? = null,
) {
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(start = Dimens.ScreenH, end = Dimens.ScreenH, top = Dimens.ScreenTop, bottom = 24.dp),
    ) {
        val contact = state.contact
        val number = state.number
        BackHeader(
            stringResource(if (contact != null || number == null) R.string.details_title else R.string.details_number_title),
            onBack,
            trailing = when {
                contact != null -> ({ SmallButton(stringResource(R.string.action_edit), onEdit) })
                number != null -> ({ SmallButton(stringResource(R.string.call_save), onSave) })
                else -> null
            },
        )
        if (number == null) {
            if (!state.loading) {
                DText(
                    stringResource(R.string.details_missing), DialerType.Details, DialerColors.Secondary,
                    Modifier.fillMaxWidth().padding(top = 48.dp), maxLines = Int.MAX_VALUE, align = TextAlign.Center,
                )
            }
            return@Column
        }
        Spacer(Modifier.height(22.dp))
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val name = contact?.name ?: stringResource(R.string.call_unknown)
            Avatar(contact?.name.orEmpty(), 104.dp, photoUri = contact?.photoUri, border = DialerColors.BorderAction)
            DText(name, DialerType.Title, DialerColors.Text, Modifier.semantics { heading() }, minSize = 24.sp, maxLines = 2, align = TextAlign.Center)
            DText(PhoneFormat.forDisplay(number), DialerType.Details, DialerColors.Secondary)
        }
        Spacer(Modifier.height(86.dp))
        // Large font sizes: one button per line, so "Message" never breaks mid-word.
        if (LocalDensity.current.fontScale >= 1.5f) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ActionButton(stringResource(R.string.action_call), R.drawable.ic_phone, ButtonLooks.Call, onCall, Modifier.fillMaxWidth())
                ActionButton(stringResource(R.string.action_message), R.drawable.ic_message_lines, ButtonLooks.Message, onMessage, Modifier.fillMaxWidth())
            }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ActionButton(stringResource(R.string.action_call), R.drawable.ic_phone, ButtonLooks.Call, onCall, Modifier.weight(1f))
                ActionButton(stringResource(R.string.action_message), R.drawable.ic_message_lines, ButtonLooks.Message, onMessage, Modifier.weight(1f))
            }
        }
        if (onVideo != null) {
            Spacer(Modifier.height(8.dp))
            ActionButton(stringResource(R.string.call_video), R.drawable.ic_video, ButtonLooks.Utility, onVideo, Modifier.fillMaxWidth())
        }
        if (contact != null && state.sims.size >= 2) {
            Spacer(Modifier.height(24.dp))
            SectionLabel(stringResource(R.string.details_calling_preference))
            Spacer(Modifier.height(8.dp))
            SegmentedChoice(state.sims.map { it.id to it.label }, state.simId, onSim, stringResource(R.string.state_selected))
        }
        if (state.recordings.isNotEmpty()) {
            Spacer(Modifier.height(24.dp))
            SectionLabel(stringResource(R.string.details_recordings))
            Spacer(Modifier.height(8.dp))
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Dimens.RowGap)) {
                state.recordings.forEach { rec ->
                    key(rec.file) {
                        RecordingRow(
                            recordingWhen(rec), recordingLength(rec), rec.file == playing,
                            { onPlay(rec) }, { onDeleteRecording(rec) },
                            onShare = { onShareRecording(rec) },
                        )
                    }
                }
            }
        }
        if (state.calls.isNotEmpty()) {
            Spacer(Modifier.height(24.dp))
            SectionLabel(stringResource(R.string.details_recent_calls))
            Spacer(Modifier.height(8.dp))
            Column(
                Modifier.fillMaxWidth()
                    .glass(Radii.R24, border = DialerColors.BorderCard, lift = Lift.Card)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) { state.calls.forEach { CallRecord(it) } }
        }
        if (state.blocked != null) {
            Spacer(Modifier.height(24.dp))
            val blockLabel = stringResource(if (state.blocked) R.string.details_unblock else R.string.details_block)
            val listLabel = stringResource(R.string.details_blocked_numbers)
            if (LocalDensity.current.fontScale >= 1.5f) {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ActionButton(blockLabel, R.drawable.ic_block, ButtonLooks.Utility, onToggleBlock, Modifier.fillMaxWidth())
                    ActionButton(listLabel, null, ButtonLooks.Utility, onBlockedList, Modifier.fillMaxWidth())
                }
            } else {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ActionButton(blockLabel, R.drawable.ic_block, ButtonLooks.Utility, onToggleBlock, Modifier.weight(1f))
                    ActionButton(listLabel, null, ButtonLooks.Utility, onBlockedList, Modifier.weight(1f))
                }
            }
        }
    }
}

/** One line of "Contact call history": direction icon, direction, and when. */
@Composable
private fun CallRecord(entry: CallLogEntry) {
    val (label, icon, tint) = when (entry.direction) {
        CallDirection.Incoming -> Triple(R.string.call_type_incoming, R.drawable.ic_call_incoming, DialerColors.Call)
        CallDirection.Outgoing -> Triple(R.string.call_type_outgoing, R.drawable.ic_call_outgoing, DialerColors.Secondary)
        CallDirection.Missed -> Triple(R.string.call_type_missed, R.drawable.ic_call_missed, DialerColors.End)
        CallDirection.Rejected -> Triple(R.string.call_type_declined, R.drawable.ic_call_incoming, DialerColors.Secondary)
        CallDirection.Blocked -> Triple(R.string.call_type_blocked, R.drawable.ic_call_incoming, DialerColors.Secondary)
    }
    val context = LocalContext.current
    val day = when (val d = Grouping.dayOf(entry.timestampMillis, System.currentTimeMillis(), ZoneId.systemDefault())) {
        Grouping.Day.Today -> stringResource(R.string.recents_today)
        Grouping.Day.Yesterday -> stringResource(R.string.recents_yesterday)
        is Grouping.Day.Date -> d.date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
    }
    val time = DateFormat.getTimeFormat(context).format(Date(entry.timestampMillis))
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        DIcon(icon, tint, 19.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            DText(stringResource(label), DialerType.Name, if (entry.direction == CallDirection.Missed) DialerColors.End else DialerColors.Text)
            DText(stringResource(R.string.details_call_time, day, time), DialerType.Details, DialerColors.Secondary)
        }
    }
}

@Preview(widthDp = 384, heightDp = 853)
@Composable
private fun DetailsPreview() = ScreenPreview {
    val meera = SampleData.contacts.first { it.name == "Meera Sen" }
    ContactDetailsScreen(
        ContactDetailsUiState(
            false, meera, meera.number, SampleData.calls().filter { it.number == meera.number },
            sims = listOf(Sim("a", "SIM 1", "Jio"), Sim("b", "SIM 2", "Airtel")), simId = "a", blocked = false,
        ),
        onBack = {}, onCall = {}, onMessage = {},
    )
}
