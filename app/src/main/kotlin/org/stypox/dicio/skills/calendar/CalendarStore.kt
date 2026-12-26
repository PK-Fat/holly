package org.stypox.dicio.skills.calendar

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.provider.CalendarContract.Calendars
import android.provider.CalendarContract.Events
import android.provider.CalendarContract.Reminders
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * Reads and writes Android's own calendar storage. DAVx5 then syncs it to Nextcloud, so this works
 * offline and Holly needs no server password.
 */
object CalendarStore {
    private const val DAVX5_ACCOUNT_TYPE = "bitfire.at.davdroid"

    /** @return the id of [calendar] on this phone, or null if it's missing or read-only */
    fun findId(context: Context, calendar: HollyCalendar): Long? {
        class Match(val id: Long, val nameIndex: Int, val isDavx5: Boolean)

        val matches = ArrayList<Match>()
        context.contentResolver.query(
            Calendars.CONTENT_URI,
            arrayOf(Calendars._ID, Calendars.CALENDAR_DISPLAY_NAME, Calendars.ACCOUNT_TYPE),
            "${Calendars.CALENDAR_ACCESS_LEVEL} >= ${Calendars.CAL_ACCESS_CONTRIBUTOR}",
            null,
            null,
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                val name = cursor.getString(1)?.replace('’', '\'')?.trim() ?: continue
                val nameIndex = calendar.deviceNames.indexOfFirst { it.equals(name, true) }
                if (nameIndex >= 0) {
                    matches.add(
                        Match(cursor.getLong(0), nameIndex, cursor.getString(2) == DAVX5_ACCOUNT_TYPE)
                    )
                }
            }
        }
        // if another account has a calendar with the same name, the DAVx5 one wins
        return matches.minWithOrNull(compareBy({ !it.isDavx5 }, { it.nameIndex }))?.id
    }

    /** @return whether the event was saved */
    fun insert(context: Context, calendarId: Long, event: ParsedEvent): Boolean {
        val values = ContentValues().apply {
            put(Events.CALENDAR_ID, calendarId)
            put(Events.TITLE, event.title)
            when (val time = event.time ?: return false) {
                is EventTime.AllDay -> {
                    // all-day events must be in UTC, and end at the start of the following day
                    put(Events.ALL_DAY, 1)
                    put(Events.EVENT_TIMEZONE, "UTC")
                    put(
                        Events.DTSTART,
                        time.start.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
                    )
                    put(
                        Events.DTEND,
                        time.end.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
                    )
                }
                is EventTime.Timed -> {
                    val zone = ZoneId.systemDefault()
                    put(Events.EVENT_TIMEZONE, zone.id)
                    put(Events.DTSTART, time.start.atZone(zone).toInstant().toEpochMilli())
                    put(Events.DTEND, time.end.atZone(zone).toInstant().toEpochMilli())
                }
            }
        }

        val resolver = context.contentResolver
        val eventId = resolver.insert(Events.CONTENT_URI, values)?.let { ContentUris.parseId(it) }
            ?: return false
        for (minutes in event.reminders) {
            resolver.insert(Reminders.CONTENT_URI, ContentValues().apply {
                put(Reminders.EVENT_ID, eventId)
                put(Reminders.MINUTES, minutes)
                put(Reminders.METHOD, Reminders.METHOD_ALERT)
            })
        }
        return true
    }
}
