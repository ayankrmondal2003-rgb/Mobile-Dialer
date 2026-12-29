package com.ayan.dialer.ui.dialpad

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ayan.dialer.call.CallLauncher
import com.ayan.dialer.call.CallParty
import com.ayan.dialer.data.ContactsRepository
import com.ayan.dialer.data.itemsOrEmpty
import com.ayan.dialer.domain.DialString
import com.ayan.dialer.domain.NumberKey
import com.ayan.dialer.domain.PhoneFormat
import com.ayan.dialer.domain.T9
import com.ayan.dialer.model.Contact
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

/** A T9 match: the contact (its first number is the one that matched) and how it matched. */
data class DialMatch(val contact: Contact, val byNumber: Boolean)

data class DialpadUiState(
    val raw: String = "",
    val display: String = "",
    /**
     * Best T9 matches for what is typed, at most two (they fit under the number).
     */
    val matches: List<DialMatch> = emptyList(),
)

class DialpadViewModel(
    contacts: ContactsRepository,
    private val calls: CallLauncher,
) : ViewModel() {
    private val raw = MutableStateFlow("")

    val state: StateFlow<DialpadUiState> = combine(raw, contacts.contacts) { number, data ->
        DialpadUiState(raw = number, display = PhoneFormat.forDisplay(number), matches = matches(number, data.itemsOrEmpty()))
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DialpadUiState())

    private fun matches(number: String, people: List<Contact>): List<DialMatch> {
        if (number.isEmpty() || number.any { !it.isDigit() }) return emptyList()
        // Search every number of every contact, then keep each person's best match.
        val pairs = people.flatMap { c -> c.numbers.map { c to it } }
        return T9.search(number, pairs, { it.first.name }, { it.second.number })
            .distinctBy { it.item.first.id }
            .take(2)
            .map { (pair, kind) ->
                DialMatch(pair.first.copy(numbers = listOf(pair.second) + (pair.first.numbers - pair.second)), kind == T9.Kind.Number)
            }
    }

    fun press(key: Char) = raw.update { if (it.length < DialString.MAX_LENGTH) it + key else it }

    /** Long-press 0 types "+", but only as the first character. */
    fun plus() = raw.update { if (it.isEmpty()) "+" else it }

    fun backspace() = raw.update { it.dropLast(1) }
    fun clear() { raw.value = "" }

    /** A number from a tel: link (ACTION_DIAL). */
    fun setNumber(number: String) { raw.value = DialString.sanitize(number) }

    fun call() {
        val number = raw.value
        if (number.isBlank()) return
        val key = NumberKey.of(number)
        val match = state.value.matches.map { it.contact }.firstOrNull { NumberKey.of(it.number) == key }
        calls.call(CallParty(number = number, name = match?.name, label = match?.label, photoUri = match?.photoUri))
        raw.value = ""
    }

    fun call(contact: Contact) {
        calls.call(CallParty(contact.number, contact.name, contact.label, contact.photoUri))
        raw.value = ""
    }
}
