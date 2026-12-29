package com.ayan.dialer.data.android

import android.content.Context
import android.provider.ContactsContract
import android.provider.ContactsContract.CommonDataKinds.Phone
import com.ayan.dialer.data.ContactsRepository
import com.ayan.dialer.data.DataState
import com.ayan.dialer.domain.ContactMerge
import com.ayan.dialer.model.Contact
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext

/**
 * Contacts from the phone's own contacts storage. Nothing is copied or kept elsewhere: the list
 * lives in memory while the app runs and is re-read when the contacts change.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AndroidContactsRepository(
    private val context: Context,
    granted: StateFlow<Boolean>,
    scope: CoroutineScope,
) : ContactsRepository {

    override val contacts: StateFlow<DataState<List<Contact>>> = granted.flatMapLatest { ok ->
        if (!ok) flowOf(DataState.NoAccess)
        else context.contentResolver.changes(ContactsContract.Contacts.CONTENT_URI)
            .mapLatest { load() }
            .onStart { emit(DataState.Loading) }
    }.stateIn(scope, SharingStarted.WhileSubscribed(5_000), DataState.Loading)

    private suspend fun load(): DataState<List<Contact>> = withContext(Dispatchers.IO) {
        try {
            DataState.Ready(ContactMerge.merge(queryRows()))
        } catch (_: SecurityException) {
            DataState.NoAccess
        }
    }

    private fun queryRows(): List<ContactMerge.Row> {
        val projection = arrayOf(
            Phone.CONTACT_ID, Phone.DISPLAY_NAME_PRIMARY, Phone.NUMBER, Phone.TYPE, Phone.LABEL,
            Phone.PHOTO_THUMBNAIL_URI, Phone.STARRED, Phone.IS_SUPER_PRIMARY, Phone.DISPLAY_NAME_ALTERNATIVE,
        )
        val rows = mutableListOf<ContactMerge.Row>()
        context.contentResolver.query(Phone.CONTENT_URI, projection, null, null, null)?.use { c ->
            val id = c.getColumnIndexOrThrow(Phone.CONTACT_ID)
            val name = c.getColumnIndexOrThrow(Phone.DISPLAY_NAME_PRIMARY)
            val number = c.getColumnIndexOrThrow(Phone.NUMBER)
            val type = c.getColumnIndexOrThrow(Phone.TYPE)
            val label = c.getColumnIndexOrThrow(Phone.LABEL)
            val photo = c.getColumnIndexOrThrow(Phone.PHOTO_THUMBNAIL_URI)
            val starred = c.getColumnIndexOrThrow(Phone.STARRED)
            val primary = c.getColumnIndexOrThrow(Phone.IS_SUPER_PRIMARY)
            val altName = c.getColumnIndexOrThrow(Phone.DISPLAY_NAME_ALTERNATIVE)
            while (c.moveToNext()) {
                rows += ContactMerge.Row(
                    contactId = c.getLong(id),
                    name = c.getString(name),
                    number = c.getString(number),
                    label = Phone.getTypeLabel(context.resources, c.getInt(type), c.getString(label)).toString(),
                    photoUri = c.getString(photo),
                    starred = c.getInt(starred) != 0,
                    isDefault = c.getInt(primary) != 0,
                    altName = c.getString(altName),
                )
            }
        }
        return rows
    }
}
