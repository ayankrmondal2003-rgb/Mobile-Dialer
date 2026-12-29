package com.ayan.dialer.ui.recordings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ayan.dialer.data.CallLogRepository
import com.ayan.dialer.data.ContactsRepository
import com.ayan.dialer.data.itemsOrEmpty
import com.ayan.dialer.domain.CallerLookup
import com.ayan.dialer.domain.RecordingMatch
import com.ayan.dialer.recorder.CallRecorder
import com.ayan.dialer.recorder.KeepRecordings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Every recording with the call (and so the person) it was made during. */
class RecordingsViewModel(
    private val recorder: CallRecorder,
    recordings: Flow<List<CallRecorder.Recording>>,
    callLog: CallLogRepository,
    contacts: ContactsRepository,
) : ViewModel() {
    private val evenOut = MutableStateFlow(recorder.evenOut)
    private val keep = MutableStateFlow(recorder.keepRecordings)
    private val confirmKeep = MutableStateFlow<KeepChoice?>(null)
    private val settings = combine(evenOut, keep, confirmKeep) { even, k, confirm -> Settings(even, k, confirm) }

    val state: StateFlow<RecordingsUiState> = combine(recorder.setup, recordings, callLog.calls, contacts.contacts, settings) { setup, list, log, people, s ->
        val calls = CallerLookup.fill(log.itemsOrEmpty(), people.itemsOrEmpty())
        RecordingsUiState(setup, list.map { RecordingItem(it, RecordingMatch.callFor(it.startMillis, calls)) }, s.evenOut, s.keep, s.confirmKeep)
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RecordingsUiState())

    private data class Settings(val evenOut: Boolean, val keep: KeepRecordings, val confirmKeep: KeepChoice?)

    fun refreshSetup() = recorder.refreshSetup()

    fun setEvenOut(on: Boolean) {
        recorder.evenOut = on
        evenOut.value = on
    }

    fun delete(recording: CallRecorder.Recording) = recorder.delete(recording)

    /**
     * "Keep recordings" tapped. A period that would delete saved recordings waits for
     * [confirmKeep]; otherwise it is saved at once.
     */
    fun chooseKeep(choice: KeepRecordings) {
        if (choice == keep.value) {
            confirmKeep.value = null
            return
        }
        viewModelScope.launch {
            val deletes = withContext(Dispatchers.IO) { recorder.expired(choice).size }
            if (deletes == 0) save(choice) else confirmKeep.value = KeepChoice(choice, deletes)
        }
    }

    /** "Delete now": saves the period and deletes the older recordings. */
    fun confirmKeep() {
        val choice = confirmKeep.value ?: return
        save(choice.keep)
        viewModelScope.launch(Dispatchers.IO) { recorder.deleteExpired() }
    }

    fun cancelKeep() {
        confirmKeep.value = null
    }

    private fun save(choice: KeepRecordings) {
        recorder.keepRecordings = choice
        keep.value = choice
        confirmKeep.value = null
    }
}
