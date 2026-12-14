package com.hiyedev.kompa.data

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract.Calendars
import android.provider.CalendarContract.Events
import android.provider.CalendarContract.Reminders
import androidx.core.content.ContextCompat
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

/** Crea eventos directamente en el calendario del sistema (se sincroniza con Google Calendar). */
class CalendarRepository(private val context: Context) {

    val permissions = arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR)

    fun hasPermission(): Boolean = permissions.all {
        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
    }

    /** Elige el calendario principal de la cuenta de Google, o el primero en el que se pueda escribir. */
    private fun findCalendarId(): Long? {
        val projection = arrayOf(Calendars._ID, Calendars.IS_PRIMARY, Calendars.ACCOUNT_TYPE)
        val selection = "${Calendars.VISIBLE} = 1 AND " +
            "${Calendars.CALENDAR_ACCESS_LEVEL} >= ${Calendars.CAL_ACCESS_CONTRIBUTOR}"
        context.contentResolver.query(Calendars.CONTENT_URI, projection, selection, null, null)?.use { c ->
            var best: Long? = null
            var bestScore = -1
            while (c.moveToNext()) {
                val primary = !c.isNull(1) && c.getInt(1) == 1
                val google = c.getString(2) == "com.google"
                val score = (if (primary) 2 else 0) + (if (google) 1 else 0)
                if (score > bestScore) {
                    best = c.getLong(0)
                    bestScore = score
                }
            }
            return best
        }
        return null
    }

    /** Devuelve el id del evento creado, o null si no hay calendario disponible. */
    fun insertEvent(title: String, date: LocalDate, time: LocalTime?): Long? {
        val calendarId = findCalendarId() ?: return null
        val values = ContentValues().apply {
            put(Events.CALENDAR_ID, calendarId)
            put(Events.TITLE, title)
            if (time == null) {
                val start = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
                put(Events.DTSTART, start)
                put(Events.DTEND, start + DAY_MS)
                put(Events.ALL_DAY, 1)
                put(Events.EVENT_TIMEZONE, "UTC")
            } else {
                val zone = ZoneId.systemDefault()
                val start = date.atTime(time).atZone(zone).toInstant().toEpochMilli()
                put(Events.DTSTART, start)
                put(Events.DTEND, start + HOUR_MS)
                put(Events.EVENT_TIMEZONE, zone.id)
            }
        }
        val uri = context.contentResolver.insert(Events.CONTENT_URI, values) ?: return null
        val eventId = uri.lastPathSegment?.toLongOrNull() ?: return null

        if (time != null) {
            val reminder = ContentValues().apply {
                put(Reminders.EVENT_ID, eventId)
                put(Reminders.MINUTES, 30)
                put(Reminders.METHOD, Reminders.METHOD_ALERT)
            }
            context.contentResolver.insert(Reminders.CONTENT_URI, reminder)
        }
        return eventId
    }

    private companion object {
        const val HOUR_MS = 3_600_000L
        const val DAY_MS = 86_400_000L
    }
}
