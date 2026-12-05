package dev.ruka.keyline.data.calendar

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import dev.ruka.keyline.domain.home.CalendarEvent

/** Read-only look at the next two events. Nothing is written back to the calendar. */
class CalendarRepository(private val context: Context) {
    fun granted(): Boolean {
        return ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) ==
            PackageManager.PERMISSION_GRANTED
    }

    fun upcoming(nowMillis: Long = System.currentTimeMillis(), limit: Int = 2): List<CalendarEvent> {
        if (!granted()) return emptyList()
        val end = nowMillis + WINDOW_MS
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().apply {
            ContentUris.appendId(this, nowMillis)
            ContentUris.appendId(this, end)
        }.build()
        val projection = arrayOf(
            CalendarContract.Instances.EVENT_ID,
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.ALL_DAY,
        )
        val events = ArrayList<CalendarEvent>()
        val cursor = try {
            context.contentResolver.query(uri, projection, null, null, CalendarContract.Instances.BEGIN + " ASC")
        } catch (error: SecurityException) {
            return emptyList()
        } catch (error: IllegalArgumentException) {
            return emptyList()
        }
        cursor?.use {
            val idCol = cursor.getColumnIndex(CalendarContract.Instances.EVENT_ID)
            val titleCol = cursor.getColumnIndex(CalendarContract.Instances.TITLE)
            val beginCol = cursor.getColumnIndex(CalendarContract.Instances.BEGIN)
            val endCol = cursor.getColumnIndex(CalendarContract.Instances.END)
            val allDayCol = cursor.getColumnIndex(CalendarContract.Instances.ALL_DAY)
            while (cursor.moveToNext() && events.size < limit) {
                val ends = if (endCol >= 0) cursor.getLong(endCol) else Long.MAX_VALUE
                if (ends < nowMillis) continue
                val title = if (titleCol >= 0) cursor.getString(titleCol).orEmpty() else ""
                val begin = if (beginCol >= 0) cursor.getLong(beginCol) else nowMillis
                val allDay = allDayCol >= 0 && cursor.getInt(allDayCol) == 1
                val eventId = if (idCol >= 0) cursor.getLong(idCol) else 0L
                events += CalendarEvent(
                    title = title.ifBlank { "Busy" },
                    startMillis = begin,
                    allDay = allDay,
                    eventId = eventId,
                    endMillis = ends,
                )
            }
        }
        return events
    }

    private companion object {
        const val WINDOW_MS = 14L * 24L * 60L * 60L * 1000L
    }
}
