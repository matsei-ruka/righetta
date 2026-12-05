package dev.ruka.keyline.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.provider.CalendarContract
import android.view.View
import android.widget.RemoteViews
import dev.ruka.keyline.MainActivity
import dev.ruka.keyline.R
import dev.ruka.keyline.data.calendar.CalendarRepository
import dev.ruka.keyline.domain.home.CalendarEvent
import dev.ruka.keyline.domain.home.EventTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * RemoteViews for the clock and calendar providers. Other launchers see these.
 * Righetta's own home draws the same information with Compose so the type matches the list.
 */
object WidgetViews {
    const val EXTRA_REQUEST = "keyline_request"
    const val REQUEST_CALENDAR = "calendar"

    fun updateAll(context: Context) {
        updateClock(context)
        updateCalendar(context)
    }

    fun updateClock(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        val component = ComponentName(context, ClockWidgetProvider::class.java)
        val ids = manager.getAppWidgetIds(component)
        if (ids.isEmpty()) return
        val views = clockViews(context)
        for (id in ids) manager.updateAppWidget(id, views)
    }

    fun updateCalendar(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        val component = ComponentName(context, CalendarWidgetProvider::class.java)
        val ids = manager.getAppWidgetIds(component)
        if (ids.isEmpty()) return
        val repository = CalendarRepository(context)
        val views = calendarViews(
            context = context,
            granted = repository.granted(),
            events = if (repository.granted()) repository.upcoming() else emptyList(),
        )
        for (id in ids) manager.updateAppWidget(id, views)
    }

    fun clockViews(context: Context): RemoteViews {
        val dark = WidgetStyle.isDark(context)
        val now = ZonedDateTime.now()
        val views = RemoteViews(context.packageName, R.layout.widget_clock)
        views.setTextViewText(R.id.widget_time, TIME.format(now))
        views.setTextViewText(R.id.widget_date, DATE.format(now))
        views.setTextColor(R.id.widget_time, if (dark) PAPER else INK)
        views.setTextColor(R.id.widget_date, if (dark) MUTED_DARK else MUTED_LIGHT)
        return views
    }

    fun calendarViews(context: Context, granted: Boolean, events: List<CalendarEvent>): RemoteViews {
        val dark = WidgetStyle.isDark(context)
        val ink = if (dark) PAPER else INK
        val muted = if (dark) MUTED_DARK else MUTED_LIGHT
        val views = RemoteViews(context.packageName, R.layout.widget_calendar)
        views.setTextColor(R.id.widget_event_title_1, ink)
        views.setTextColor(R.id.widget_event_when_1, muted)
        views.setTextColor(R.id.widget_event_title_2, ink)
        views.setTextColor(R.id.widget_event_when_2, muted)
        views.setTextColor(R.id.widget_calendar_status, muted)
        views.setInt(R.id.widget_bar_1, "setBackgroundColor", AMBER)
        views.setInt(R.id.widget_bar_2, "setBackgroundColor", AMBER)
        val zone = ZoneId.systemDefault()
        val now = System.currentTimeMillis()
        if (!granted) {
            showStatus(views, context.getString(R.string.calendar_allow))
            views.setOnClickPendingIntent(R.id.widget_calendar_root, calendarPermissionIntent(context))
            return views
        }
        if (events.isEmpty()) {
            showStatus(views, context.getString(R.string.calendar_empty))
            return views
        }
        views.setViewVisibility(R.id.widget_calendar_status, View.GONE)
        bindEvent(context, views, events[0], now, zone, R.id.widget_event_1, R.id.widget_event_title_1, R.id.widget_event_when_1)
        if (events.size > 1) {
            bindEvent(context, views, events[1], now, zone, R.id.widget_event_2, R.id.widget_event_title_2, R.id.widget_event_when_2)
        } else {
            views.setViewVisibility(R.id.widget_event_2, View.GONE)
        }
        return views
    }

    private fun showStatus(views: RemoteViews, message: String) {
        views.setViewVisibility(R.id.widget_event_1, View.GONE)
        views.setViewVisibility(R.id.widget_event_2, View.GONE)
        views.setViewVisibility(R.id.widget_calendar_status, View.VISIBLE)
        views.setTextViewText(R.id.widget_calendar_status, message)
    }

    private fun bindEvent(
        context: Context,
        views: RemoteViews,
        event: CalendarEvent,
        now: Long,
        zone: ZoneId,
        row: Int,
        title: Int,
        whenId: Int,
    ) {
        views.setViewVisibility(row, View.VISIBLE)
        views.setTextViewText(title, event.title.ifBlank { "—" })
        views.setTextViewText(whenId, EventTime.label(event.startMillis, event.allDay, now, zone))
        views.setOnClickPendingIntent(row, eventPendingIntent(context, event))
    }

    private fun eventPendingIntent(context: Context, event: CalendarEvent): PendingIntent {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            data = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, event.eventId)
            putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, event.startMillis)
            putExtra(CalendarContract.EXTRA_EVENT_END_TIME, event.endMillis)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val request = (event.eventId xor event.startMillis).toInt()
        return PendingIntent.getActivity(
            context,
            request,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun calendarPermissionIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            putExtra(EXTRA_REQUEST, REQUEST_CALENDAR)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        return PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private val TIME: DateTimeFormatter = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
    private val DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE d MMM")

    private val PAPER = 0xFFF4F1EA.toInt()
    private val INK = 0xFF161513.toInt()
    private val MUTED_DARK = 0xFF9C968C.toInt()
    private val MUTED_LIGHT = 0xFF6F6A62.toInt()
    private val AMBER = 0xFFE6A85C.toInt()
}
