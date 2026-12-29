package com.ayan.dialer.ui.permissions

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.ayan.dialer.data.AppPermissions
import com.ayan.dialer.data.AppPrefs

/** What tapping "Allow" will do for one permission. */
enum class PermissionStatus { Granted, CanAsk, Blocked }

/**
 * Asks for runtime permissions one at a time, when a screen needs them. After two refusals
 * Android stops showing the dialog; then the button opens the app's page in Settings instead.
 */
class PermissionRequester internal constructor(
    private val status: (String) -> PermissionStatus,
    private val launch: (String) -> Unit,
    private val openSettings: () -> Unit,
) {
    fun status(permission: String): PermissionStatus = status.invoke(permission)

    fun request(permission: String) = when (status(permission)) {
        PermissionStatus.Granted -> Unit
        PermissionStatus.CanAsk -> launch(permission)
        PermissionStatus.Blocked -> openSettings()
    }
}

@Composable
fun rememberPermissionRequester(permissions: AppPermissions, prefs: AppPrefs): PermissionRequester {
    val activity = LocalActivity.current
    val context = LocalContext.current
    // Bumped after each answer so statuses are read again.
    var answers by remember { mutableIntStateOf(0) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        permissions.refresh()
        answers++
    }
    return remember(activity, answers) {
        PermissionRequester(
            status = { p ->
                when {
                    permissions.has(p) -> PermissionStatus.Granted
                    prefs.wasAsked(p) && activity?.shouldShowRequestPermissionRationale(p) == false -> PermissionStatus.Blocked
                    else -> PermissionStatus.CanAsk
                }
            },
            launch = { p ->
                prefs.markAsked(p)
                launcher.launch(p)
            },
            openSettings = {
                context.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)),
                )
            },
        )
    }
}
