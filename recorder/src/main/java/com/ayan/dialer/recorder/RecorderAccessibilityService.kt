package com.ayan.dialer.recorder

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent

/**
 * Turned on by the user in Settings, Accessibility, so that Android lets Dialer record audio
 * during a call. It asks for no events and no window content, and does nothing.
 */
class RecorderAccessibilityService : AccessibilityService() {
    override fun onServiceConnected() {
        connected = true
        CallRecorder.get(this).refreshSetup()
    }

    override fun onUnbind(intent: Intent?): Boolean {
        connected = false
        CallRecorder.get(this).refreshSetup()
        return super.onUnbind(intent)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    companion object {
        /** True while Android has the service turned on and connected. */
        @Volatile var connected = false
            private set
    }
}
