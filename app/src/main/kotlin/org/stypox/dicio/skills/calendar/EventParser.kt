package org.stypox.dicio.skills.calendar

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** When an event takes place. */
sealed interface EventTime {
    /** @param end the last day, included */
    data class AllDay(val start: LocalDate, val end: LocalDate) : EventTime

    /** @param isEndSaid false if the end was filled in with [EventParser.DEFAULT_MINUTES] */
    data class Timed(
        val start: LocalDateTime,
        val end: LocalDateTime,
        val isEndSaid: Boolean,
    ) : EventTime
}

/**
 * @param time null if neither a date nor a time was said
 * @param reminders minutes before the start
 */
data class ParsedEvent(
    val calendar: HollyCalendar,
    val title: String,
    val time: EventTime?,
    val reminders: List<Int>,
)

/**
 * Splits a sentence such as "on the recovery calendar add the event jen's speaking on september
 * fourth at seven p m" into calendar, title, time and reminders. Only the pieces that are
 * recognized for sure are cut out, and what remains is the title.
 */
object EventParser {
    /** How long an event lasts if no end is said. */
    const val DEFAULT_MINUTES = 60L

    fun parse(input: String, now: LocalDateTime): ParsedEvent {
        // typed titles can be in quotes, in which case nothing inside them is interpreted
        val quoted = QUOTED.find(input)
        val quotedTitle = quoted?.groupValues?.drop(1)?.firstOrNull { it.isNotBlank() }?.trim()
        val rest = if (quoted == null) input else input.replaceRange(quoted.range, " ")

        var words = toWords(rest)
        val calendar = findCalendar(words)
        if (calendar != null) words = words.without(calendar)
        words = words.dropCommand()

        val allDay = findAllDay(words)
        if (allDay != null) words = words.without(allDay)

        val reminders = SpokenDateTime(words, now).reminders()
        if (reminders != null) words = words.without(reminders)

        val (time, wordsWithoutTime) = extractTime(words, now, allDay != null)
        val title = quotedTitle ?: wordsWithoutTime.toTitle()

        return ParsedEvent(
            calendar = calendar?.value ?: HollyCalendars.DEFAULT,
            title = title,
            time = time,
            reminders = reminders?.value.orEmpty().distinct().map {
                adaptReminder(it, time is EventTime.AllDay)
            },
        )
    }

    /** Only looks for when, for the answer to "When is it?" */
    fun parseTime(input: String, now: LocalDateTime): EventTime? {
        val words = toWords(input)
        val allDay = findAllDay(words)
        // allow answering with just "three thirty"
        return extractTime(if (allDay == null) words else words.without(allDay), now, allDay != null)
            .first
            ?: extractTime(toWords("at $input"), now, false).first
            // or just "the fifteenth"
            ?: extractTime(toWords("on $input"), now, false).first
    }

    /**
     * A reminder days before an all-day event would ring at midnight, since that's when the event
     * starts, so move it to 9 AM of the same day.
     */
    internal fun adaptReminder(minutes: Int, isAllDay: Boolean): Int =
        if (isAllDay && minutes >= SpokenDateTime.MINUTES_IN_DAY) minutes - 9 * 60 else minutes

    private fun extractTime(
        allWords: List<Word>,
        now: LocalDateTime,
        isAllDay: Boolean,
    ): Pair<EventTime?, List<Word>> {
        var words = allWords
        fun <T> cut(find: SpokenDateTime.() -> Found<T>?): T? =
            SpokenDateTime(words, now).find()?.let {
                words = words.without(it)
                it.value
            }

        val duration = cut { duration() }
        // the time goes first, because it needs to see "tonight"
        val time = cut { time() }
        val until = if (time != null && time.end == null) cut { until() } else null
        val date = cut { date() }

        if (date == null && time == null) {
            // don't cut anything if there is no date nor time, e.g. "for an hour"
            return Pair(if (isAllDay) allDay(now.toLocalDate(), null) else null, allWords)
        }
        if (isAllDay || time == null) {
            return Pair(allDay(date?.date ?: now.toLocalDate(), date?.end), words)
        }

        var start = (date?.date ?: now.toLocalDate()).atTime(time.start)
        if (date == null && start < now) {
            start = start.plusDays(1) // "at seven" when it's already eight
        }
        val endTime: LocalTime? = time.end ?: until
        val end = when {
            endTime != null -> start.toLocalDate().atTime(endTime)
                .let { if (it <= start) it.plusDays(1) else it }
            duration != null -> start.plusMinutes(duration.toLong())
            else -> start.plusMinutes(DEFAULT_MINUTES)
        }
        return Pair(EventTime.Timed(start, end, endTime != null || duration != null), words)
    }

    private fun allDay(start: LocalDate, end: LocalDate?) = EventTime.AllDay(start, end ?: start)

    /**
     * A calendar is only picked when it's said as a destination: "on/to/in (my/the) ... calendar".
     * Any other mention stays in the title.
     */
    private fun findCalendar(words: List<Word>): Found<HollyCalendar>? {
        for (i in words.indices) {
            if (words[i].norm !in setOf("on", "to", "in", "onto", "into")) continue
            for (end in i + 1..minOf(i + 5, words.size - 1)) {
                if (words[end].norm != "calendar") continue
                val said = words.subList(i + 1, end).map { it.norm }.let {
                    if (it.firstOrNull() in setOf("my", "the", "our")) it.drop(1) else it
                }.joinToString(" ")
                HollyCalendars.ALL.firstOrNull { said in it.nicknames }
                    ?.let { return Found(i, end + 1, it) }
            }
        }
        return null
    }

    private fun findAllDay(words: List<Word>): Found<Unit>? {
        for (i in words.indices) {
            val isSplit = words[i].norm in setOf("all", "full", "whole") &&
                    words.getOrNull(i + 1)?.norm == "day"
            if (isSplit) return Found(i, i + 2, Unit)
            if (words[i].norm in setOf("all-day", "full-day")) return Found(i, i + 1, Unit)
        }
        return null
    }

    /** Whether the calendar is being asked about, e.g. "what's on my calendar" */
    fun isQuestion(input: String): Boolean = toWords(input).firstOrNull()?.norm in QUESTION_WORDS

    /** Removes "add the new event called" from the start */
    private fun List<Word>.dropCommand(): List<Word> {
        var i = 0
        fun skip(vararg options: String): Boolean =
            (getOrNull(i)?.norm in options).also { if (it) i++ }

        // "add the event" may be heard as "at the event" or "and the event"
        if (getOrNull(0)?.norm in setOf("at", "and", "had", "ad") &&
            take(5).any { it.norm == "event" }
        ) i++
        skip("please")
        skip("holly")
        if (skip("set")) skip("up")
        else skip("add", "put", "create", "make", "schedule", "book")
        skip("a", "an", "the", "another")
        skip("new")
        // the words "all day" are looked for later
        val allDayWords = if (getOrNull(i)?.norm == "all-day") 1
            else if (getOrNull(i)?.norm == "all" && getOrNull(i + 1)?.norm == "day") 2 else 0
        val allDay = subList(i, i + allDayWords)
        i += allDayWords
        if (skip("event", "events")) skip("called", "titled", "named", "for", "that", "of")
        return allDay + drop(i)
    }

    private fun List<Word>.toTitle(): String {
        var words = this
        // leftovers next to what was cut out, e.g. "add an event tomorrow called dentist"
        while (words.firstOrNull()?.norm in LEADING_LEFTOVERS) words = words.drop(1)
        while (words.lastOrNull()?.norm in TRAILING_LEFTOVERS) words = words.dropLast(1)
        return words.joinToString(" ") { it.text }
            .trim { it.isWhitespace() || it in ".,;:!\"“”" }
            .replaceFirstChar { it.uppercase() }
    }

    private fun <T> List<Word>.without(found: Found<T>): List<Word> =
        filterIndexed { index, _ -> index < found.start || index >= found.end }

    internal fun toWords(text: String): List<Word> = text
        .replace('’', '\'')
        .split(WHITESPACE)
        .flatMap { word ->
            // split "twenty-first" and "2-week", but not "check-in"
            val parts = word.split('-')
            if (parts.size > 1 && parts.all { it.isNotEmpty() } &&
                parts[0].lowercase().let { it.toIntOrNull() != null || SpokenDateTime.isNumberWord(it) }
            ) parts else listOf(word)
        }
        .map { word ->
            val lower = word.lowercase()
            val withoutDots = lower.replace(".", "").trimEnd(',')
            Word(
                text = word,
                norm = if (withoutDots == "am" || withoutDots == "pm") withoutDots
                    else lower.trim { it in ".,;:!?\"“”()" },
            )
        }
        .filter { it.norm.isNotEmpty() }

    private val QUESTION_WORDS = setOf(
        "what", "what's", "whats", "when", "when's", "who", "who's", "where", "how", "is", "are",
        "do", "does", "did", "show", "read", "tell", "open",
    )
    private val WHITESPACE = Regex("\\s+")
    private val QUOTED = Regex(
        "[“\"]([^”\"]+)[”\"]|(?<=^|\\s)['‘](.+)['’](?=\\s|[.,;]|$)"
    )
    private val LEADING_LEFTOVERS =
        setOf("called", "titled", "named", "a", "an", "the", "and", "on", "at", "for", "that")
    private val TRAILING_LEFTOVERS =
        setOf("on", "at", "for", "from", "and", "with", "to", "the", "a", "an", "called", "please")
}
