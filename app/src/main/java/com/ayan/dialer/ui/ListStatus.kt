package com.ayan.dialer.ui

import com.ayan.dialer.data.DataState

/** Whether a list screen has its data, is waiting for it, or lacks the permission. */
enum class ListStatus { Loading, NoAccess, Ready }

fun DataState<*>.status(): ListStatus = when (this) {
    DataState.NoAccess -> ListStatus.NoAccess
    DataState.Loading -> ListStatus.Loading
    is DataState.Ready<*> -> ListStatus.Ready
}
