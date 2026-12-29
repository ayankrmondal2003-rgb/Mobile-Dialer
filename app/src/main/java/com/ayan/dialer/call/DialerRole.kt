package com.ayan.dialer.call

import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import com.ayan.dialer.BuildConfig

/**
 * The default phone app role (RoleManager.ROLE_DIALER). Android only offers it to an app that
 * handles ACTION_DIAL and has a full InCallService with incoming and ongoing call screens, so
 * it can be requested from phase 3 on ([BuildConfig.REAL_CALLS]).
 */
object DialerRole {
    private fun manager(context: Context) = context.getSystemService(RoleManager::class.java)

    fun isHeld(context: Context): Boolean = manager(context)?.isRoleHeld(RoleManager.ROLE_DIALER) == true

    fun canRequest(context: Context): Boolean =
        BuildConfig.REAL_CALLS && manager(context)?.isRoleAvailable(RoleManager.ROLE_DIALER) == true

    /** Shows the system's "Set Dialer as your default phone app?" dialog. */
    fun requestIntent(context: Context): Intent = manager(context)!!.createRequestRoleIntent(RoleManager.ROLE_DIALER)
}
