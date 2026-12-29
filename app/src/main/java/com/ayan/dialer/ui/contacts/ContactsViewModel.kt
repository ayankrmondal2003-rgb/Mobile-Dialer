package com.ayan.dialer.ui.contacts

import com.ayan.dialer.data.AppSettings
import com.ayan.dialer.domain.NameOrder
import kotlinx.coroutines.flow.Flow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ayan.dialer.call.CallLauncher
import com.ayan.dialer.call.CallParty
import com.ayan.dialer.data.ContactsRepository
import com.ayan.dialer.data.DataState
import com.ayan.dialer.domain.ContactSearch
import com.ayan.dialer.model.Contact
import com.ayan.dialer.ui.ListStatus
import com.ayan.dialer.ui.status
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn

data class ContactsUiState(
    val query: String = "",
    val status: ListStatus = ListStatus.Loading,
    val total: Int = 0,
    val groups: List<Pair<Char, List<Contact>>> = emptyList(),
    /** Starred contacts, by name; empty while searching. */
    val favourites: List<Contact> = emptyList(),
)

class ContactsViewModel(
    contacts: ContactsRepository,
    private val calls: CallLauncher,
    settings: Flow<AppSettings>,
) : ViewModel() {
    private val query = MutableStateFlow("")

    val state: StateFlow<ContactsUiState> = combine(query, contacts.contacts, settings) { q, data, set ->
        if (data !is DataState.Ready) return@combine ContactsUiState(q, data.status())
        val all = data.data
        val favourites = if (q.isBlank()) NameOrder.sorted(all.filter { it.starred }, set.sortByLastName, set.lastNameFirst) else emptyList()
        ContactsUiState(q, ListStatus.Ready, all.size, NameOrder.groups(ContactSearch.filter(all, q), set.sortByLastName, set.lastNameFirst), favourites)
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ContactsUiState())

    fun setQuery(q: String) { query.value = q }

    fun call(c: Contact) = calls.call(CallParty(c.number, c.name, c.label, c.photoUri))
}
