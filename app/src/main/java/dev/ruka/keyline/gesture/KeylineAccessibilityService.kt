package dev.ruka.keyline.gesture

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent

/**
 * Performs three global actions and listens to no events.
 * Lock, the notification shade, and quick settings.
 */
class KeylineAccessibilityService : AccessibilityService() {
    override fun onServiceConnected() {
        instance = this
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    companion object {
        @Volatile
        private var instance: KeylineAccessibilityService? = null

        fun enabled(context: Context): Boolean {
            val expected = ComponentName(context, KeylineAccessibilityService::class.java).flattenToString()
            val setting = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            ) ?: return false
            return setting.split(':').any { it.equals(expected, ignoreCase = true) }
        }

        fun lock(): Boolean = act(GLOBAL_ACTION_LOCK_SCREEN)

        fun notifications(): Boolean = act(GLOBAL_ACTION_NOTIFICATIONS)

        fun quickSettings(): Boolean = act(GLOBAL_ACTION_QUICK_SETTINGS)

        private fun act(action: Int): Boolean = instance?.performGlobalAction(action) == true
    }
}
