package com.ayan.dialer.ui.details

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ayan.dialer.call.CallLauncher
import com.ayan.dialer.call.CallParty
import com.ayan.dialer.data.AppPrefs
import com.ayan.dialer.data.CallLogRepository
import com.ayan.dialer.data.ContactsRepository
import com.ayan.dialer.data.DataState
import com.ayan.dialer.data.android.BlockedNumbers
import com.ayan.dialer.data.android.Sim
import com.ayan.dialer.data.android.Sims
import com.ayan.dialer.data.itemsOrEmpty
import com.ayan.dialer.domain.ContactHistory
import com.ayan.dialer.domain.RecordingMatch
import com.ayan.dialer.domain.SimPreference
import com.ayan.dialer.model.CallLogEntry
import com.ayan.dialer.model.Contact
import com.ayan.dialer.recorder.CallRecorder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Whose details: a saved contact, or a number from Recents (shown as its contact if it has one). */
sealed interface DetailsTarget {
    data class Person(val contactId: Long) : DetailsTarget
    data class Number(val number: String) : DetailsTarget
}

data class ContactDetailsUiState(
    val loading: Boolean = true,
    /** The saved contact; null for a number that isn't in contacts (or a deleted contact). */
    val contact: Contact? = null,
    /** The number shown and called: the contact's default number, or the number itself. */
    val number: String? = null,
    val calls: List<CallLogEntry> = emptyList(),
    /** The phone's SIMs; "Calling preference" shows only with two or more. */
    val sims: List<Sim> = emptyList(),
    /** The SIM chosen for this contact, or null for the phone's default. */
    val simId: String? = null,
    /** Null when Dialer can't use Android's blocked list (it isn't the default phone app). */
    val blocked: Boolean? = null,
    /** Recordings of calls with this person or number, newest first. */
    val recordings: List<CallRecorder.Recording> = emptyList(),
)

class ContactDetailsViewModel(
    private val target: DetailsTarget,
    contacts: ContactsRepository,
    callLog: CallLogRepository,
    private val calls: CallLauncher,
    private val sims: Sims,
    private val prefs: AppPrefs,
    private val blockedNumbers: BlockedNumbers,
    recordings: Flow<List<CallRecorder.Recording>> = flowOf(emptyList()),
    private val deleteFile: (CallRecorder.Recording) -> Unit = {},
) : ViewModel() {
    private val simList = MutableStateFlow<List<Sim>>(emptyList())
    private val chosenSim = MutableStateFlow<Map<Long, String?>>(emptyMap())
    private val blocked = MutableStateFlow<Boolean?>(null)

    private val base = combine(contacts.contacts, callLog.calls, simList, chosenSim, blocked) { people, log, sims, chosen, isBlocked ->
        if (people is DataState.Loading) return@combine ContactDetailsUiState() to emptyList<CallLogEntry>()
        val all = people.itemsOrEmpty()
        val contact = when (target) {
            is DetailsTarget.Person -> all.firstOrNull { it.id == target.contactId }
            is DetailsTarget.Number -> SimPreference.contactFor(target.number, all)
        }
        val number = contact?.number ?: (target as? DetailsTarget.Number)?.number
        val history = when {
            contact != null -> ContactHistory.callsFor(contact, log.itemsOrEmpty())
            number != null -> ContactHistory.callsForNumber(number, log.itemsOrEmpty())
            else -> emptyList()
        }
        ContactDetailsUiState(
            loading = false,
            contact = contact,
            number = number,
            calls = history,
            sims = sims,
            simId = contact?.let { c -> if (chosen.containsKey(c.id)) chosen[c.id] else prefs.simFor(c.id) },
            blocked = isBlocked,
        ) to log.itemsOrEmpty()
    }

    val state: StateFlow<ContactDetailsUiState> = combine(base, recordings) { (details, log), list ->
        if (details.loading || list.isEmpty()) return@combine details
        // A recording is this person's when the call it was made during is in their history.
        val theirs = details.calls.mapTo(HashSet()) { it.id }
        details.copy(recordings = list.filter { RecordingMatch.callFor(it.startMillis, log)?.id in theirs })
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ContactDetailsUiState())

    init {
        viewModelScope.launch {
            simList.value = withContext(Dispatchers.IO) { sims.list() }
        }
        refreshBlocked()
    }

    private fun refreshBlocked() {
        viewModelScope.launch {
            // The number isn't known until contacts load; for a person, wait for it.
            val number = (target as? DetailsTarget.Number)?.number ?: state.first { !it.loading }.number ?: return@launch
            blocked.value = withContext(Dispatchers.IO) {
                if (blockedNumbers.available()) blockedNumbers.isBlocked(number) else null
            }
        }
    }

    fun call() = party()?.let(calls::call)

    fun videoCall() = party()?.let(calls::videoCall)

    private fun party(): CallParty? {
        val s = state.value
        val number = s.number ?: return null
        val c = s.contact
        return CallParty(number, c?.name, c?.label, c?.photoUri)
    }

    /** Saves [simId] as this contact's SIM for calls; null goes back to the phone's default. */
    fun setSim(simId: String?) {
        val c = state.value.contact ?: return
        prefs.setSim(c.id, simId)
        chosenSim.value += c.id to simId
    }

    fun toggleBlock() {
        val number = state.value.number ?: return
        val isBlocked = blocked.value ?: return
        viewModelScope.launch {
            blocked.value = withContext(Dispatchers.IO) {
                if (isBlocked) !blockedNumbers.unblock(number) else blockedNumbers.block(number)
            }
        }
    }

    fun deleteRecording(recording: CallRecorder.Recording) = deleteFile(recording)

    /** Call after coming back from Android's blocked-numbers list, which can change it. */
    fun recheckBlocked() = refreshBlocked()
}
