package com.ayan.dialer.data

import com.ayan.dialer.model.CallLogEntry
import com.ayan.dialer.model.Contact
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/** A list read from the phone's own storage, which needs a permission first. */
sealed interface DataState<out T> {
    /** The permission isn't granted. */
    data object NoAccess : DataState<Nothing>
    data object Loading : DataState<Nothing>
    data class Ready<T>(val data: T) : DataState<T>
}

fun <T> DataState<List<T>>.itemsOrEmpty(): List<T> = (this as? DataState.Ready)?.data ?: emptyList()

/** Contacts with phone numbers, from ContactsContract. Updates when the contacts change. */
interface ContactsRepository {
    val contacts: StateFlow<DataState<List<Contact>>>
}

/** Call history, newest first, from CallLog.Calls. Updates when a call is logged. */
interface CallLogRepository {
    val calls: Flow<DataState<List<CallLogEntry>>>
}
