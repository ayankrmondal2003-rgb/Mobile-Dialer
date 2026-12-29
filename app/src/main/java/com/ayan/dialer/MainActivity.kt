package com.ayan.dialer

import com.ayan.dialer.system.preferFastestRefreshRate
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.ayan.dialer.domain.DialString
import com.ayan.dialer.ui.DialerRoot
import com.ayan.dialer.ui.theme.DialerTheme

class MainActivity : ComponentActivity() {
    private val container get() = (application as DialerApp).container

    override fun onCreate(savedInstanceState: Bundle?) {
        // Edge to edge with light system-bar icons on the dark aurora. No scrim behind the
        // 3-button bar, so the backdrop runs to the bottom of the screen.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        window.isNavigationBarContrastEnforced = false
        super.onCreate(savedInstanceState)
        preferFastestRefreshRate()
        if (savedInstanceState == null) handleDial(intent)
        addOnNewIntentListener(::handleDial)
        setContent { DialerTheme { DialerRoot(container) } }
    }

    override fun onResume() {
        super.onResume()
        // Permissions may have been changed in Settings while the app was away.
        container.permissions.refresh()
        container.cleanUpRecordings()
    }

    /** ACTION_DIAL, with or without a tel: number: show the dialpad, never dial. */
    private fun handleDial(intent: Intent?) {
        if (intent?.action != Intent.ACTION_DIAL) return
        val data = intent.data
        val number = if (data?.scheme == "tel") DialString.sanitize(data.schemeSpecificPart) else null
        container.pendingDial.value = DialRequest(number)
    }
}
