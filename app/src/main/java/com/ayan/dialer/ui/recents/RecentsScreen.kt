package com.ayan.dialer.ui.recents

import androidx.compose.ui.unit.Dp
import com.ayan.dialer.ui.components.FloatingHeader
import com.ayan.dialer.ui.components.fadingEdges
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import com.ayan.dialer.ui.theme.LocalReducedMotion
import com.ayan.dialer.ui.theme.Motion
import com.ayan.dialer.ui.theme.glide
import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ayan.dialer.BuildConfig
import com.ayan.dialer.R
import com.ayan.dialer.call.CallerText
import com.ayan.dialer.data.sample.SampleData
import com.ayan.dialer.domain.Grouping
import com.ayan.dialer.model.CallDirection
import com.ayan.dialer.model.CallLogEntry
import com.ayan.dialer.ui.ListStatus
import com.ayan.dialer.ui.components.ActionButton
import com.ayan.dialer.ui.components.ButtonLooks
import com.ayan.dialer.ui.components.ContactRow
import com.ayan.dialer.ui.components.DText
import com.ayan.dialer.ui.components.SmallButton
import com.ayan.dialer.ui.components.EmptyState
import com.ayan.dialer.ui.components.FilterChip
import com.ayan.dialer.ui.components.ScreenTitle
import com.ayan.dialer.ui.components.SectionLabel
import com.ayan.dialer.ui.components.rememberRowLabels
import com.ayan.dialer.ui.theme.DialerColors
import com.ayan.dialer.ui.theme.DialerType
import com.ayan.dialer.ui.theme.Dimens
import com.ayan.dialer.ui.theme.ScreenPreview
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Date

/** Figma "02 Recents", "02a Recents · Missed" and "10 Recents · Empty". */
@Composable
fun RecentsScreen(
    state: RecentsUiState,
    onFilter: (RecentsFilter) -> Unit,
    onCall: (CallLogEntry) -> Unit,
    onMessage: (CallLogEntry) -> Unit,
    modifier: Modifier = Modifier,
    onSwiped: () -> Unit = {},
    /** Asks for the call log permission (or opens Settings when Android won't ask again). */
    onAllow: () -> Unit = {},
    accessBlocked: Boolean = false,
    /** Opens the number's details (its contact's, if it is one). */
    onOpen: (CallLogEntry) -> Unit = {},
    /** Opens Call recording (setup and all recordings). */
    onManageRecordings: () -> Unit = {},
    /** Shows the Recorded chip; false in the version without call recording. */
    canRecord: Boolean = BuildConfig.RECORDING,
    /** Opens Settings (the gear beside the title). */
    onSettings: (() -> Unit)? = null,
    /** Height of the floating tab bar over the bottom of this screen. */
    bottomBar: Dp = 0.dp,
) {
    val reduced = LocalReducedMotion.current
    val sides = modifier.fillMaxSize().padding(start = Dimens.ScreenH, end = Dimens.ScreenH, top = Dimens.ScreenTop)
    if (state.status != ListStatus.Ready) {
        Column(sides.padding(bottom = bottomBar)) {
            ScreenTitle(stringResource(R.string.tab_recents), onSettings = onSettings)
            Spacer(Modifier.height(Dimens.BelowTitle))
            if (state.status == ListStatus.NoAccess) AccessOff(accessBlocked, onAllow)
        }
        return
    }
    FloatingHeader(
        sides,
        header = {
            Column {
                ScreenTitle(stringResource(R.string.tab_recents), onSettings = onSettings)
                Spacer(Modifier.height(Dimens.BelowTitle))
                // The chips share the width, so they always fit (labels shrink at large font sizes).
                Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val selected = stringResource(R.string.state_selected)
                    val chip = Modifier.weight(1f)
                    FilterChip(stringResource(R.string.recents_filter_all), state.filter == RecentsFilter.All, { onFilter(RecentsFilter.All) }, selected, chip)
                    FilterChip(stringResource(R.string.recents_filter_missed), state.filter == RecentsFilter.Missed, { onFilter(RecentsFilter.Missed) }, selected, chip)
                    if (canRecord) {
                        FilterChip(stringResource(R.string.recents_filter_recorded), state.filter == RecentsFilter.Recorded, { onFilter(RecentsFilter.Recorded) }, selected, chip)
                    }
                }
                AnimatedVisibility(state.filter == RecentsFilter.Recorded, enter = Motion.unfold(reduced), exit = Motion.fold(reduced)) {
                    Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        DText(stringResource(R.string.recordings_on_phone), DialerType.Details, DialerColors.Secondary, Modifier.weight(1f), maxLines = 2)
                        SmallButton(stringResource(R.string.recordings_manage), onManageRecordings)
                    }
                }
            }
        },
    ) { headerHeight ->
        // Calls glide when the filter changes; a list and an empty message fade into each other.
        AnimatedContent(
            state,
            Modifier.fillMaxSize(),
            transitionSpec = { Motion.swap(reduced) },
            contentKey = { if (it.sections.isEmpty()) it.filter else null },
            label = "calls",
        ) { shown ->
            if (shown.sections.isEmpty()) {
                val (icon, title, body) = when (shown.filter) {
                    RecentsFilter.All -> Triple(R.drawable.ic_recents, R.string.recents_empty_title, R.string.recents_empty_body)
                    RecentsFilter.Missed -> Triple(R.drawable.ic_recents, R.string.recents_missed_empty_title, R.string.recents_missed_empty_body)
                    RecentsFilter.Recorded -> Triple(R.drawable.ic_record, R.string.recents_recorded_empty_title, R.string.recents_recorded_empty_body)
                }
                EmptyState(
                    icon, stringResource(title), stringResource(body),
                    Modifier.fillMaxSize().padding(top = headerHeight, bottom = bottomBar + Dimens.AboveTabBar),
                )
            } else {
                CallList(shown.sections, shown.recorded, onCall, onMessage, onSwiped, onOpen, headerHeight, bottomBar)
            }
        }
    }
}

@Composable
private fun ColumnScope.AccessOff(blocked: Boolean, onAllow: () -> Unit) {
    EmptyState(
        R.drawable.ic_recents,
        stringResource(R.string.recents_noaccess_title),
        stringResource(if (blocked) R.string.recents_blocked_body else R.string.recents_noaccess_body),
        Modifier.weight(1f),
    )
    ActionButton(
        stringResource(if (blocked) R.string.action_open_settings else R.string.action_allow_access),
        null, ButtonLooks.Raised, onAllow, Modifier.fillMaxWidth(),
    )
    Spacer(Modifier.height(Dimens.AboveTabBar))
}

@Composable
private fun CallList(
    sections: List<Pair<Grouping.Day, List<CallLogEntry>>>,
    recorded: Set<Long>,
    onCall: (CallLogEntry) -> Unit,
    onMessage: (CallLogEntry) -> Unit,
    onSwiped: () -> Unit,
    onOpen: (CallLogEntry) -> Unit,
    headerHeight: Dp,
    bottomBar: Dp,
) {
    val timeFormat = DateFormat.getTimeFormat(LocalContext.current)
    val res = LocalResources.current
    val labels = rememberRowLabels()
    val recordedMark = stringResource(R.string.recents_recorded_mark)
    LazyColumn(
        Modifier.fillMaxSize().fadingEdges(headerHeight, bottomBar),
        contentPadding = PaddingValues(top = headerHeight, bottom = bottomBar + Dimens.AboveTabBar),
    ) {
        sections.forEachIndexed { index, (day, entries) ->
            item(key = "day-$day") {
                SectionLabel(dayLabel(day), Modifier.glide(this).padding(top = if (index == 0) 24.dp else 16.dp, bottom = 8.dp))
            }
            items(entries, key = { it.id }) { entry ->
                val name = CallerText.label(res, entry.name, entry.number, entry.hidden)
                val direction = when (entry.direction) {
                    CallDirection.Incoming -> R.string.call_type_incoming
                    CallDirection.Outgoing -> R.string.call_type_outgoing
                    CallDirection.Missed -> R.string.call_type_missed
                    CallDirection.Rejected -> R.string.call_type_declined
                    CallDirection.Blocked -> R.string.call_type_blocked
                }
                ContactRow(
                    name = name,
                    detail = stringResource(direction) + " · " + timeFormat.format(Date(entry.timestampMillis)),
                    onCall = { onCall(entry) },
                    onMessage = { onMessage(entry) },
                    labels = labels.forPerson(name),
                    onClick = if (entry.number.isNotBlank()) ({ onOpen(entry) }) else null,
                    modifier = Modifier.glide(this).padding(horizontal = Dimens.RecentsInset).padding(bottom = Dimens.RowGap),
                    accent = if (entry.direction == CallDirection.Missed) DialerColors.End else null,
                    onSwiped = onSwiped,
                    photoUri = entry.photoUri,
                    actionsEnabled = entry.number.isNotBlank(),
                    nameBadge = if (entry.id in recorded) R.drawable.ic_record to recordedMark else null,
                )
            }
        }
    }
}

@Composable
private fun dayLabel(day: Grouping.Day): String = when (day) {
    Grouping.Day.Today -> stringResource(R.string.recents_today)
    Grouping.Day.Yesterday -> stringResource(R.string.recents_yesterday)
    is Grouping.Day.Date -> day.date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
}

@Preview(widthDp = 384, heightDp = 760)
@Composable
private fun RecentsPreview() = ScreenPreview {
    val now = System.currentTimeMillis()
    RecentsScreen(
        state = RecentsUiState(
            status = ListStatus.Ready,
            sections = Grouping.byDay(SampleData.calls(), now, ZoneId.systemDefault()) { it.timestampMillis },
        ),
        onFilter = {}, onCall = {}, onMessage = {},
    )
}
