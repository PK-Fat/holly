package org.stypox.dicio.skills.calendar

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Describes events in English, the only language [EventParser] supports. */
internal object EventFormatter {
    private val DAY = DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.US)
    private val DAY_WITH_YEAR = DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy", Locale.US)
    private val TIME = DateTimeFormatter.ofPattern("h:mm a", Locale.US)

    /** @param withEnd whether to include the end even if it was filled in automatically */
    fun time(time: EventTime, now: LocalDateTime, withEnd: Boolean = false): String {
        fun day(date: LocalDate) = date.format(if (date.year == now.year) DAY else DAY_WITH_YEAR)

        return when (time) {
            is EventTime.AllDay ->
                if (time.start == time.end) "${day(time.start)}, all day"
                else "${day(time.start)} through ${day(time.end)}, all day"
            is EventTime.Timed -> {
                val start = "${day(time.start.toLocalDate())} at ${time.start.format(TIME)}"
                if (time.isEndSaid || withEnd) "$start to ${time.end.format(TIME)}" else start
            }
        }
    }

    /** e.g. "2 weeks before" */
    fun reminders(event: ParsedEvent): String = event.reminders.joinToString(" and ") { minutes ->
        // undo EventParser.adaptReminder
        val isMoved = event.time is EventTime.AllDay && (minutes + 9 * 60) % (24 * 60) == 0
        val total = if (isMoved) minutes + 9 * 60 else minutes
        val (count, unit) = when {
            total % (7 * 24 * 60) == 0 -> Pair(total / (7 * 24 * 60), "week")
            total % (24 * 60) == 0 -> Pair(total / (24 * 60), "day")
            total % 60 == 0 -> Pair(total / 60, "hour")
            else -> Pair(total, "minute")
        }
        "$count $unit${if (count == 1) "" else "s"} before"
    }
}
