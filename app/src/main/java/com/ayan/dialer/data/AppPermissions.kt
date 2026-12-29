package com.ayan.dialer.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Which runtime permissions the app has right now. [refresh] runs when the app comes to the
 * front and after every permission request, so a change made in Settings shows up at once.
 */
class AppPermissions(private val context: Context) {
    private val _contacts = MutableStateFlow(has(CONTACTS))
    private val _callLog = MutableStateFlow(has(CALL_LOG))
    private val _notifications = MutableStateFlow(has(NOTIFICATIONS))
    private val _callPhone = MutableStateFlow(has(CALL_PHONE))
    val contacts: StateFlow<Boolean> = _contacts.asStateFlow()
    val callLog: StateFlow<Boolean> = _callLog.asStateFlow()
    val notifications: StateFlow<Boolean> = _notifications.asStateFlow()
    val callPhone: StateFlow<Boolean> = _callPhone.asStateFlow()

    fun refresh() {
        _contacts.value = has(CONTACTS)
        _callLog.value = has(CALL_LOG)
        _notifications.value = has(NOTIFICATIONS)
        _callPhone.value = has(CALL_PHONE)
    }

    fun has(permission: String) = context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED

    companion object {
        const val CONTACTS = Manifest.permission.READ_CONTACTS
        const val CALL_LOG = Manifest.permission.READ_CALL_LOG
        const val NOTIFICATIONS = Manifest.permission.POST_NOTIFICATIONS
        const val CALL_PHONE = Manifest.permission.CALL_PHONE
    }
}
