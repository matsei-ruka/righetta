package dev.ruka.keyline.gesture

import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import android.provider.CalendarContract

object SystemPanels {
    fun notifications(context: Context): Boolean {
        if (expand(context, "expandNotificationsPanel")) return true
        return KeylineAccessibilityService.notifications()
    }

    fun quickSettings(context: Context): Boolean {
        if (expand(context, "expandSettingsPanel")) return true
        return KeylineAccessibilityService.quickSettings()
    }

    fun openClock(context: Context) {
        val intent = Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }.onFailure {
            runCatching {
                context.startActivity(
                    Intent(AlarmClock.ACTION_SET_ALARM).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
        }
    }

    fun openCalendar(context: Context) {
        val view = Intent(Intent.ACTION_VIEW)
            .setData(CalendarContract.CONTENT_URI)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(view) }.onFailure {
            runCatching {
                context.startActivity(
                    Intent(Intent.ACTION_MAIN)
                        .addCategory(Intent.CATEGORY_APP_CALENDAR)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
        }
    }

    private fun expand(context: Context, method: String): Boolean = try {
        val service = context.getSystemService("statusbar")
        val clazz = Class.forName("android.app.StatusBarManager")
        clazz.getMethod(method).invoke(service)
        true
    } catch (_: Throwable) {
        false
    }
}
