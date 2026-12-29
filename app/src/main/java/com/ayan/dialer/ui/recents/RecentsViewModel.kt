package com.ayan.dialer.ui.recents

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ayan.dialer.call.CallLauncher
import com.ayan.dialer.call.CallParty
import com.ayan.dialer.data.CallLogRepository
import com.ayan.dialer.data.ContactsRepository
import com.ayan.dialer.data.DataState
import com.ayan.dialer.data.itemsOrEmpty
import com.ayan.dialer.domain.CallerLookup
import com.ayan.dialer.domain.Grouping
import com.ayan.dialer.domain.RecordingMatch
import com.ayan.dialer.model.CallDirection
import com.ayan.dialer.model.CallLogEntry
import com.ayan.dialer.ui.ListStatus
import com.ayan.dialer.ui.status
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import java.time.ZoneId

enum class RecentsFilter { All, Missed, Recorded }

data class RecentsUiState(
    val filter: RecentsFilter = RecentsFilter.All,
    val status: ListStatus = ListStatus.Loading,
    val sections: List<Pair<Grouping.Day, List<CallLogEntry>>> = emptyList(),
    /** Ids of the calls that have a recording. */
    val recorded: Set<Long> = emptySet(),
)

class RecentsViewModel(
    callLog: CallLogRepository,
    contacts: ContactsRepository,
    private val calls: CallLauncher,
    /** When each saved recording started (epoch millis). */
    recordingStarts: Flow<List<Long>> = flowOf(emptyList()),
    private val now: () -> Long = System::currentTimeMillis,
) : ViewModel() {
    private val filter = MutableStateFlow(RecentsFilter.All)

    val state: StateFlow<RecentsUiState> = combine(filter, callLog.calls, contacts.contacts, recordingStarts) { f, log, people, starts ->
        if (log !is DataState.Ready) return@combine RecentsUiState(f, log.status())
        val recorded = RecordingMatch.recordedCalls(starts, log.data)
        val shown = when (f) {
            RecentsFilter.All -> log.data
            RecentsFilter.Missed -> log.data.filter { it.direction == CallDirection.Missed }
            RecentsFilter.Recorded -> log.data.filter { it.id in recorded }
        }
        val named = CallerLookup.fill(shown, people.itemsOrEmpty())
        RecentsUiState(f, ListStatus.Ready, Grouping.byDay(named, now(), ZoneId.systemDefault()) { it.timestampMillis }, recorded)
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RecentsUiState())

    fun setFilter(f: RecentsFilter) { filter.value = f }

    fun call(entry: CallLogEntry) = calls.call(CallParty(entry.number, entry.name, entry.label, entry.photoUri))
}
