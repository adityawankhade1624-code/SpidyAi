package com.spidy.ai.access

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.view.accessibility.AccessibilityEvent

class SpidyAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}

    override fun onInterrupt() {}

    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }

    fun tapAt(x: Float, y: Float): Boolean {
        val path = Path().apply {
            moveTo(x, y)
            lineTo(x, y)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0, 50)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return dispatchGesture(gesture, null, null)
    }

    companion object {
        @Volatile
        var instance: SpidyAccessibilityService? = null
            private set

        // Sirf screen ke beech mein ek tap. Ye tabhi chalega jab "tap test" bola jaye.
        fun tapCenter(): Boolean {
            val svc = instance ?: return false
            val dm = svc.resources.displayMetrics
            return svc.tapAt(dm.widthPixels / 2f, dm.heightPixels / 2f)
        }
    }
}
