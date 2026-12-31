package com.spidy.ai.access

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent

class SpidyAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        connected = true
    }

    // Phase 5 step 1: abhi koi event action nahi hota
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}

    override fun onInterrupt() {}

    override fun onDestroy() {
        connected = false
        super.onDestroy()
    }

    companion object {
        @Volatile
        var connected: Boolean = false
            private set
    }
}
