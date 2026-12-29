package com.ayan.dialer.data.android

import android.content.ContentResolver
import android.content.Context
import android.os.Bundle
import android.provider.CallLog.Calls
import android.provider.ContactsContract.CommonDataKinds.Phone
import com.ayan.dialer.data.CallLogRepository
import com.ayan.dialer.data.DataState
import com.ayan.dialer.model.CallDirection
import com.ayan.dialer.model.CallLogEntry
import com.ayan.dialer.model.HiddenNumber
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

/** Call history from the phone's own call log, newest first. Read only; never copied. */
@OptIn(ExperimentalCoroutinesApi::class)
class AndroidCallLogRepository(
    private val context: Context,
    granted: StateFlow<Boolean>,
    scope: CoroutineScope,
) : CallLogRepository {

    override val calls: StateFlow<DataState<List<CallLogEntry>>> = granted.flatMapLatest { ok ->
        if (!ok) flowOf(DataState.NoAccess)
        else context.contentResolver.changes(Calls.CONTENT_URI)
            .mapLatest { load() }
            .onStart { emit(DataState.Loading) }
    }.stateIn(scope, SharingStarted.WhileSubscribed(5_000), DataState.Loading)

    private suspend fun load(): DataState<List<CallLogEntry>> = withContext(Dispatchers.IO) {
        try {
            DataState.Ready(query())
        } catch (_: SecurityException) {
            DataState.NoAccess
        }
    }

    private fun query(): List<CallLogEntry> {
        val projection = arrayOf(
            Calls._ID, Calls.NUMBER, Calls.CACHED_NAME, Calls.TYPE, Calls.DATE, Calls.DURATION,
            Calls.CACHED_NUMBER_TYPE, Calls.CACHED_NUMBER_LABEL, Calls.CACHED_PHOTO_URI, Calls.NUMBER_PRESENTATION,
        )
        val args = Bundle().apply {
            putStringArray(ContentResolver.QUERY_ARG_SORT_COLUMNS, arrayOf(Calls.DATE))
            putInt(ContentResolver.QUERY_ARG_SORT_DIRECTION, ContentResolver.QUERY_SORT_DIRECTION_DESCENDING)
            putInt(ContentResolver.QUERY_ARG_LIMIT, MAX_ENTRIES)
        }
        val out = mutableListOf<CallLogEntry>()
        context.contentResolver.query(Calls.CONTENT_URI, projection, args, null)?.use { c ->
            val id = c.getColumnIndexOrThrow(Calls._ID)
            val number = c.getColumnIndexOrThrow(Calls.NUMBER)
            val name = c.getColumnIndexOrThrow(Calls.CACHED_NAME)
            val type = c.getColumnIndexOrThrow(Calls.TYPE)
            val date = c.getColumnIndexOrThrow(Calls.DATE)
            val duration = c.getColumnIndexOrThrow(Calls.DURATION)
            val numberType = c.getColumnIndexOrThrow(Calls.CACHED_NUMBER_TYPE)
            val numberLabel = c.getColumnIndexOrThrow(Calls.CACHED_NUMBER_LABEL)
            val photo = c.getColumnIndexOrThrow(Calls.CACHED_PHOTO_URI)
            val presentation = c.getColumnIndexOrThrow(Calls.NUMBER_PRESENTATION)
            while (c.moveToNext()) {
                val cachedName = c.getString(name)?.takeIf { it.isNotBlank() }
                val hidden = hiddenOf(c.getInt(presentation))
                out += CallLogEntry(
                    id = c.getLong(id),
                    // Withheld, unknown and payphone numbers have no number to call back.
                    number = if (hidden == null) c.getString(number).orEmpty() else "",
                    name = cachedName,
                    direction = directionOf(c.getInt(type)),
                    timestampMillis = c.getLong(date),
                    durationSeconds = c.getLong(duration),
                    label = if (cachedName == null) null
                    else Phone.getTypeLabel(context.resources, c.getInt(numberType), c.getString(numberLabel)).toString(),
                    photoUri = c.getString(photo),
                    hidden = hidden,
                )
            }
        }
        return out
    }

    companion object {
        /** Enough for months of calls; older history stays in the phone's call log. */
        const val MAX_ENTRIES = 500

        fun hiddenOf(presentation: Int): HiddenNumber? = when (presentation) {
            Calls.PRESENTATION_ALLOWED -> null
            Calls.PRESENTATION_RESTRICTED -> HiddenNumber.Private
            Calls.PRESENTATION_PAYPHONE -> HiddenNumber.Payphone
            else -> HiddenNumber.Unknown // UNKNOWN, UNAVAILABLE
        }

        fun directionOf(type: Int): CallDirection = when (type) {
            Calls.OUTGOING_TYPE -> CallDirection.Outgoing
            Calls.MISSED_TYPE -> CallDirection.Missed
            Calls.REJECTED_TYPE -> CallDirection.Rejected
            Calls.BLOCKED_TYPE -> CallDirection.Blocked
            // Incoming, voicemail, answered on another device.
            else -> CallDirection.Incoming
        }
    }
}
