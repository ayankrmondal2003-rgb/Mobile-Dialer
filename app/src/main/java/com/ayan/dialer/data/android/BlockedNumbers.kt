package com.ayan.dialer.data.android

import android.content.ContentValues
import android.content.Context
import android.provider.BlockedNumberContract
import android.provider.BlockedNumberContract.BlockedNumbers as Table

/**
 * Android's own blocked-numbers list (BlockedNumberContract), which Telecom checks for every call.
 * Only the default phone app (or SMS app) may read or change it; otherwise [available] is false and
 * the other calls do nothing. Call from a background thread.
 */
class BlockedNumbers(private val context: Context) {
    fun available(): Boolean = try {
        BlockedNumberContract.canCurrentUserBlockNumbers(context)
    } catch (_: SecurityException) {
        false
    }

    fun isBlocked(number: String): Boolean = number.isNotBlank() && try {
        BlockedNumberContract.isBlocked(context, number)
    } catch (_: SecurityException) {
        false
    } catch (_: IllegalArgumentException) {
        false
    }

    fun block(number: String): Boolean {
        if (number.isBlank()) return false
        return try {
            val values = ContentValues().apply { put(Table.COLUMN_ORIGINAL_NUMBER, number) }
            context.contentResolver.insert(Table.CONTENT_URI, values) != null
        } catch (_: SecurityException) {
            false
        } catch (_: IllegalArgumentException) {
            false
        }
    }

    fun unblock(number: String): Boolean = try {
        BlockedNumberContract.unblock(context, number) > 0
    } catch (_: SecurityException) {
        false
    } catch (_: IllegalArgumentException) {
        false
    }
}
