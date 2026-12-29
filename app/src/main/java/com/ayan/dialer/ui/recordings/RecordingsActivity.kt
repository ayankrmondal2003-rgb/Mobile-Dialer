package com.ayan.dialer.ui.recordings

import com.ayan.dialer.system.preferFastestRefreshRate
import android.Manifest
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ayan.dialer.DialerApp
import com.ayan.dialer.R
import com.ayan.dialer.ui.components.Backdrop
import com.ayan.dialer.ui.components.Light
import com.ayan.dialer.ui.theme.DialerTheme

/**
 * "Call recording": setup and all recordings. Opened from the call screen ("Set up") and from
 * Recents' Recorded filter. Remove it together with the :recorder module.
 */
class RecordingsActivity : ComponentActivity() {
    private val container get() = (application as DialerApp).container
    private val vm: RecordingsViewModel by viewModels {
        viewModelFactory {
            initializer { RecordingsViewModel(container.recorder, container.recordings, container.callLog, container.contacts) }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        window.isNavigationBarContrastEnforced = false
        super.onCreate(savedInstanceState)
        preferFastestRefreshRate()
        setContent {
            DialerTheme {
                val state by vm.state.collectAsStateWithLifecycle()
                val player = rememberRecordingPlayer()
                LifecycleResumeEffect(Unit) {
                    vm.refreshSetup()
                    container.cleanUpRecordings()
                    onPauseOrDispose { player.stop() }
                }
                var askedOnce by remember { mutableStateOf(false) }
                val mic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
                    vm.refreshSetup()
                    // Refused for good: Android won't ask again, so the next tap opens App info.
                    if (!granted) askedOnce = true
                }
                Backdrop(Light.Tabs) {
                    RecordingsScreen(
                        state = state,
                        playing = player.playing,
                        onBack = ::finish,
                        onAllowMicrophone = {
                            if (askedOnce && !shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO)) openAppInfo()
                            else mic.launch(Manifest.permission.RECORD_AUDIO)
                        },
                        onOpenAccessibility = { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) },
                        onOpenAppInfo = ::openAppInfo,
                        onPlay = { player.toggle(it.file) },
                        onDelete = {
                            if (player.playing == it.file) player.stop()
                            vm.delete(it)
                        },
                        onEvenOut = vm::setEvenOut,
                        onKeep = vm::chooseKeep,
                        onConfirmKeep = {
                            player.stop() // the one playing may be among those deleted
                            vm.confirmKeep()
                        },
                        onCancelKeep = vm::cancelKeep,
                        onShare = { startActivity(container.recorder.shareIntent(it, getString(R.string.recordings_share))) },
                    )
                }
            }
        }
    }

    /** App info for Dialer: microphone permission, and "Allow restricted settings" in its ⋮ menu. */
    private fun openAppInfo() {
        startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
    }

    companion object {
        fun intent(context: Context) = Intent(context, RecordingsActivity::class.java)
    }
}
