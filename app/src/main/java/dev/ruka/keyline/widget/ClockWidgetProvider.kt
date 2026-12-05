package dev.ruka.keyline.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent

/** Minute clock other launchers can place. Righetta also draws this on its own home. */
class ClockWidgetProvider : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_TICK) {
            WidgetViews.updateAll(context)
            schedule(context)
        }
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        WidgetViews.updateClock(context)
        schedule(context)
    }

    override fun onEnabled(context: Context) {
        schedule(context)
    }

    override fun onDisabled(context: Context) {
        val alarm = context.getSystemService(AlarmManager::class.java) ?: return
        alarm.cancel(pending(context))
    }

    companion object {
        private const val ACTION_TICK = "dev.ruka.keyline.action.CLOCK_TICK"

        fun schedule(context: Context) {
            val alarm = context.getSystemService(AlarmManager::class.java) ?: return
            val now = System.currentTimeMillis()
            val trigger = now - (now % 60_000L) + 60_000L
            alarm.setAndAllowWhileIdle(AlarmManager.RTC, trigger, pending(context))
        }

        private fun pending(context: Context): PendingIntent {
            val intent = Intent(context, ClockWidgetProvider::class.java).apply { action = ACTION_TICK }
            return PendingIntent.getBroadcast(
                context,
                1,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }
    }
}
