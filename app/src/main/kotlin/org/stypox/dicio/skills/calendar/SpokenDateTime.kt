package org.stypox.dicio.skills.calendar

import java.time.DateTimeException
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** A word as it was said ([text]) and as it is compared ([norm]: lowercase, no punctuation). */
internal data class Word(val text: String, val norm: String)

/** Something found in a list of words, spanning the indices from [start] to [end] (exclusive). */
internal data class Found<T>(val start: Int, val end: Int, val value: T)

/** @param end the last day, if a range of days was said */
internal data class SpokenDate(val date: LocalDate, val end: LocalDate?)

/** @param end when it ends, may be earlier than [start] if it ends after midnight */
internal data class SpokenTime(val start: LocalTime, val end: LocalTime?)

/**
 * Finds English dates, times, durations and reminders among [words]. Works both on what the
 * speech recognizer writes ("september fourth at seven p m") and on typed text ("Sept 4th at 7 PM").
 */
internal class SpokenDateTime(private val words: List<Word>, private val now: LocalDateTime) {
    private val today: LocalDate = now.toLocalDate()

    private fun at(i: Int): String = words.getOrNull(i)?.norm ?: ""

    /** The length of the first of [phrases] found at [i], or 0. */
    private fun phrase(i: Int, vararg phrases: String): Int =
        phrases.firstNotNullOfOrNull { phrase ->
            val parts = phrase.split(' ')
            parts.size.takeIf { parts.indices.all { at(i + it) == parts[it] } }
        } ?: 0

    // ---- numbers ----

    private data class Num(val value: Int, val length: Int, val isOrdinal: Boolean)

    /** A number from 0 to 99, in digits or words. */
    private fun number(i: Int): Num? {
        DIGITS.matchEntire(at(i))?.let {
            return Num(it.groupValues[1].toInt(), 1, it.groupValues[2].isNotEmpty())
        }
        UNITS[at(i)]?.let { return Num(it, 1, false) }
        ORDINALS[at(i)]?.let { return Num(it, 1, true) }
        val tens = TENS[at(i)] ?: return null
        UNITS[at(i + 1)]?.takeIf { it in 1..9 }?.let { return Num(tens + it, 2, false) }
        ORDINALS[at(i + 1)]?.takeIf { it in 1..9 }?.let { return Num(tens + it, 2, true) }
        return Num(tens, 1, false)
    }

    private fun year(i: Int): Found<Int>? {
        if (YEAR.matches(at(i))) return Found(i, i + 1, at(i).toInt())
        if (at(i) == "twenty") { // twenty twenty seven
            val rest = number(i + 1)
            if (rest != null && !rest.isOrdinal && rest.value in 20..99) {
                return Found(i, i + 1 + rest.length, 2000 + rest.value)
            }
        }
        if (phrase(i, "two thousand") > 0) { // two thousand (and) twenty seven
            val restStart = i + 2 + phrase(i + 2, "and")
            val rest = number(restStart)
            if (rest != null && !rest.isOrdinal && rest.value >= 20) {
                return Found(i, restStart + rest.length, 2000 + rest.value)
            }
        }
        return null
    }

    // ---- dates ----

    private fun dateOrNull(year: Int, month: Int, day: Int): LocalDate? = try {
        LocalDate.of(year, month, day)
    } catch (_: DateTimeException) {
        null
    }

    /** Without a year, takes the next time that day comes around. */
    private fun upcoming(month: Int, day: Int, year: Int?): LocalDate? {
        if (year != null) return dateOrNull(year, month, day)
        // up to 8 years ahead because of February 29th
        return (0..8).firstNotNullOfOrNull { offset ->
            dateOrNull(today.year + offset, month, day)?.takeIf { it >= today }
        }
    }

    private fun monthAndDay(i: Int): Found<LocalDate>? {
        // 9/4, 9/4/27, 9/4/2027
        SLASH_DATE.matchEntire(at(i))?.let { match ->
            val (month, day, year) = match.destructured
            val fullYear = year.toIntOrNull()?.let { if (it < 100) 2000 + it else it }
            return upcoming(month.toInt(), day.toInt(), fullYear)?.let { Found(i, i + 1, it) }
        }

        val month = MONTHS[at(i)]
        if (month != null) { // september (the) fourth
            val dayStart = i + 1 + phrase(i + 1, "the")
            val day = number(dayStart) ?: return null
            val afterDay = dayStart + day.length
            val year = year(afterDay)
            return upcoming(month, day.value, year?.value)
                ?.let { Found(i, year?.end ?: afterDay, it) }
        }

        // the fourth of september
        val dayStart = i + phrase(i, "the")
        val day = number(dayStart)?.takeIf { it.isOrdinal } ?: return null
        val afterDay = dayStart + day.length
        val monthStart = afterDay + phrase(afterDay, "of")
        val monthAfter = MONTHS[at(monthStart)] ?: return null
        val year = year(monthStart + 1)
        return upcoming(monthAfter, day.value, year?.value)
            ?.let { Found(i, year?.end ?: (monthStart + 1), it) }
    }

    /** "the fifteenth": the next month that has that day. */
    private fun dayOfMonth(i: Int): Found<LocalDate>? {
        if (at(i) != "the") return null
        val day = number(i + 1)?.takeIf { it.isOrdinal && it.value in 1..31 } ?: return null
        val date = (0L..2L).firstNotNullOfOrNull { offset ->
            val month = today.withDayOfMonth(1).plusMonths(offset)
            dateOrNull(month.year, month.monthValue, day.value)?.takeIf { it >= today }
        } ?: return null
        return Found(i, i + 1 + day.length, date)
    }

    private fun weekday(i: Int): Found<LocalDate>? {
        val modifier = phrase(i, "this coming", "this", "next")
        val day = WEEKDAYS[at(i + modifier)] ?: return null
        val end = i + modifier + 1
        val daysAhead = (day.value - today.dayOfWeek.value + 7) % 7
        val date = when {
            // "next friday" is the one in next week
            at(i) == "next" ->
                today.plusDays(8L - today.dayOfWeek.value).plusDays(day.value - 1L)
            // someone who means today would say "today", or "this friday"
            daysAhead == 0 && modifier == 0 -> today.plusDays(7)
            else -> today.plusDays(daysAhead.toLong())
        }
        return Found(i, end, date)
    }

    private fun relativeDay(i: Int): Found<LocalDate>? {
        phrase(i, "the day after tomorrow", "day after tomorrow").takeIf { it > 0 }
            ?.let { return Found(i, i + it, today.plusDays(2)) }
        when (at(i)) {
            "today" -> return Found(i, i + 1, today)
            // see [time] for how "tonight" affects the hour
            "tonight" -> return Found(i, i + 1, today)
            "tomorrow" -> return Found(i, i + 1, today.plusDays(1))
        }
        if (at(i) == "in") { // in two weeks
            val (count, unitStart) = count(i + 1) ?: return null
            val date = when (at(unitStart).removeSuffix("s")) {
                "day" -> today.plusDays(count.toLong())
                "week" -> today.plusWeeks(count.toLong())
                "month" -> today.plusMonths(count.toLong())
                else -> return null
            }
            return Found(i, unitStart + 1, date)
        }
        return null
    }

    private fun dateAt(i: Int): Found<LocalDate>? {
        relativeDay(i)?.let { return it }
        monthAndDay(i)?.let { return it }
        weekday(i)?.let { day ->
            // "saturday (the) september fourth": the exact date wins over the weekday
            val exact = monthAndDay(day.end) ?: dayOfMonth(day.end) ?: return day
            return Found(i, exact.end, exact.value)
        }
        // "the fifteenth" alone could be about anything, so it needs "on"
        if (i > 0 && at(i - 1) in setOf("on", "for")) return dayOfMonth(i)
        return null
    }

    /** The last date said, since titles come first and may contain dates, too. */
    fun date(): Found<SpokenDate>? {
        var result: Found<SpokenDate>? = null
        var i = 0
        while (i < words.size) {
            val date = dateAt(i)
            if (date == null) {
                i++
                continue
            }
            var end = date.end
            var lastDay: LocalDate? = null
            if (at(end) in RANGE_WORDS) {
                val until = dateAt(end + 1) ?: number(end + 1 + phrase(end + 1, "the"))
                    // may fourteenth to (the) sixteenth
                    ?.takeIf { it.isOrdinal && it.value > date.value.dayOfMonth }
                    ?.let { day ->
                        dateOrNull(date.value.year, date.value.monthValue, day.value)?.let {
                            Found(end + 1, end + 1 + phrase(end + 1, "the") + day.length, it)
                        }
                    }
                if (until != null && until.value > date.value) {
                    lastDay = until.value
                    end = until.end
                }
            }
            val start = if (at(i - 1) in setOf("on", "for", "from", "starting")) i - 1 else i
            result = Found(start, end, SpokenDate(date.value, lastDay))
            i = end
        }
        return result
    }

    // ---- times ----

    /** @param isPm null if it was not said */
    private data class ClockTime(
        val hour: Int,
        val minute: Int,
        val isPm: Boolean?,
        val isObviouslyTime: Boolean,
    ) {
        fun toLocalTime(assumePm: Boolean? = null): LocalTime {
            val pm = isPm ?: assumePm
            val hour24 = when {
                hour > 12 || hour == 0 -> hour
                pm == true -> if (hour == 12) 12 else hour + 12
                pm == false -> if (hour == 12) 0 else hour
                // nothing said: 7 to 11 are in the morning, 12 to 6 in the afternoon
                hour in 1..6 -> hour + 12
                else -> hour
            }
            return LocalTime.of(hour24 % 24, minute)
        }
    }

    private fun amPm(i: Int): Found<Boolean>? {
        phrase(i, "am", "a m", "in the morning").takeIf { it > 0 }
            ?.let { return Found(i, i + it, false) }
        phrase(i, "pm", "p m", "in the afternoon", "in the evening", "at night")
            .takeIf { it > 0 }?.let { return Found(i, i + it, true) }
        return null
    }

    private fun clockTime(i: Int): Found<ClockTime>? {
        phrase(i, "noon", "midday").takeIf { it > 0 }
            ?.let { return Found(i, i + 1, ClockTime(12, 0, true, true)) }
        if (at(i) == "midnight") return Found(i, i + 1, ClockTime(12, 0, false, true))

        // 7pm, 7:30, 7:30pm, 19:30
        COMPACT_TIME.matchEntire(at(i))?.let { match ->
            val (hour, minute, suffix) = match.destructured
            if (minute.isNotEmpty() || suffix.isNotEmpty()) {
                if (hour.toInt() > 23 || (minute.toIntOrNull() ?: 0) > 59) return null
                val spokenAmPm = if (suffix.isEmpty()) amPm(i + 1) else null
                val isPm = if (suffix.isEmpty()) spokenAmPm?.value else suffix == "pm"
                return Found(
                    i, spokenAmPm?.end ?: (i + 1),
                    ClockTime(hour.toInt(), minute.toIntOrNull() ?: 0, isPm, true),
                )
            }
        }

        // half past seven, quarter to eight, ten after six
        val past = phrase(i, "half past") + phrase(i, "a quarter", "quarter")
        val minutesSaid = if (past == 0) number(i) else null
        val offsetEnd = when {
            at(i) == "half" && past > 0 -> i + 1
            past > 0 -> i + past
            minutesSaid != null -> i + minutesSaid.length
            else -> -1
        }
        if (offsetEnd > 0 && at(offsetEnd) in setOf("past", "after", "to", "till", "of")) {
            val offset = when {
                at(i) == "half" -> 30
                past > 0 -> 15
                else -> minutesSaid!!.value
            }
            val isBefore = at(offsetEnd) in setOf("to", "till", "of")
            // "three to five" is a range, so with numbers only "ten past" style is accepted
            if (past > 0 || !isBefore) {
                val hour = number(offsetEnd + 1)?.takeIf { !it.isOrdinal && it.value in 1..12 }
                if (hour != null && offset in 1..59) {
                    val end = offsetEnd + 1 + hour.length
                    val amPm = amPm(end)
                    val hourValue = if (!isBefore) hour.value
                        else if (hour.value == 1) 12 else hour.value - 1
                    // a quarter to twelve pm is 11:45 am
                    val isPm = amPm?.value?.let { if (isBefore && hour.value == 12) !it else it }
                    return Found(
                        i, amPm?.end ?: end,
                        ClockTime(hourValue, if (isBefore) 60 - offset else offset, isPm, true),
                    )
                }
            }
        }

        val hour = number(i)?.takeIf { !it.isOrdinal && it.value in 1..12 } ?: return null
        var end = i + hour.length
        var minute = 0
        var isObviouslyTime = false
        if (at(end) in setOf("oclock", "o'clock")) {
            end += 1
            isObviouslyTime = true
        } else if (phrase(end, "o clock") > 0) {
            end += 2
            isObviouslyTime = true
        } else if (at(end) in setOf("oh", "o")) { // seven oh five
            number(end + 1)?.takeIf { !it.isOrdinal && it.value in 1..9 }?.let {
                minute = it.value
                end += 1 + it.length
            }
        } else {
            number(end)?.takeIf { !it.isOrdinal && it.value in 10..59 }?.let {
                minute = it.value
                end += it.length
            }
        }
        val amPm = amPm(end)
        return Found(
            i, amPm?.end ?: end,
            ClockTime(hour.value, minute, amPm?.value, isObviouslyTime || amPm != null),
        )
    }

    /** Times need "at" (or similar) before them, or "pm" (or similar) in them. */
    fun time(): Found<SpokenTime>? {
        // "dinner at seven", "at eight tonight"
        val isEvening = words.any { it.norm in EVENING_WORDS }
        val candidates = ArrayList<Pair<Found<SpokenTime>, Boolean>>()
        var i = 0
        while (i < words.size) {
            val start = clockTime(i)
            if (start == null) {
                i++
                continue
            }
            val until = if (at(start.end) in RANGE_WORDS) clockTime(start.end + 1) else null
            val isObvious =
                start.value.isObviouslyTime || until?.value?.isObviouslyTime == true
            val preposition = when {
                phrase(i - 2, "starting at") > 0 -> 2
                at(i - 1) in setOf("at", "from", "around", "by") -> 1
                else -> 0
            }
            if (!isObvious && preposition == 0) {
                i++
                continue
            }

            val evening = if (isEvening) true else null
            var startTime = start.value.toLocalTime(evening)
            var endTime: LocalTime? = null
            if (until != null) {
                endTime = until.value.toLocalTime(evening)
                if (start.value.isPm == null && until.value.isPm != null) {
                    // from three to five pm, from eleven to one pm
                    startTime = start.value.toLocalTime(until.value.isPm)
                    if (startTime >= endTime) {
                        startTime = start.value.toLocalTime(!until.value.isPm)
                    }
                } else if (until.value.isPm == null && endTime <= startTime) {
                    endTime = endTime.plusHours(12) // from nine to eleven, but in the evening
                }
            }
            val end = until?.end ?: start.end
            candidates.add(
                Pair(Found(i - preposition, end, SpokenTime(startTime, endTime)), isObvious)
            )
            i = end
        }
        // in "lunch at five guys at one pm" prefer "one pm"
        return (candidates.lastOrNull { it.second } ?: candidates.lastOrNull())?.first
    }

    /** "until nine", when it's not right after the starting time */
    fun until(): Found<LocalTime>? {
        for (i in words.indices) {
            if (at(i) in setOf("until", "till")) {
                clockTime(i + 1)?.let { return Found(i, it.end, it.value.toLocalTime()) }
            }
        }
        return null
    }

    // ---- durations and reminders ----

    /** A count such as "two" or "a", with the index of what is being counted. */
    private fun count(i: Int): Pair<Int, Int>? {
        if (at(i) in setOf("a", "an")) return Pair(1, i + 1)
        return number(i)?.takeIf { !it.isOrdinal && it.value > 0 }
            ?.let { Pair(it.value, i + it.length) }
    }

    /** A length of time in minutes. */
    private fun minutes(i: Int): Found<Int>? {
        phrase(i, "half an hour", "a half hour", "half hour").takeIf { it > 0 }
            ?.let { return Found(i, i + it, 30) }
        val (count, countEnd) = count(i) ?: return null
        val isAndAHalf = phrase(countEnd, "and a half")
        val unit = UNIT_MINUTES[at(countEnd + isAndAHalf).removeSuffix("s")] ?: return null
        var end = countEnd + isAndAHalf + 1
        var total = count * unit
        if (isAndAHalf > 0) {
            total += unit / 2
        } else if (phrase(end, "and a half") > 0) { // an hour and a half
            total += unit / 2
            end += 3
        } else if (unit == 60) { // one hour (and) thirty minutes
            val minutesStart = end + phrase(end, "and")
            number(minutesStart)?.takeIf {
                !it.isOrdinal && at(minutesStart + it.length) in setOf("minute", "minutes")
            }?.let {
                total += it.value
                end = minutesStart + it.length + 1
            }
        }
        return Found(i, end, total)
    }

    /** "for two hours" */
    fun duration(): Found<Int>? = words.indices.firstNotNullOfOrNull { i ->
        if (at(i) != "for") null
        else minutes(i + 1)?.takeIf { it.value < MINUTES_IN_DAY }?.let { Found(i, it.end, it.value) }
    }

    /** "with a two week reminder", "and remind me an hour before" */
    fun reminders(): Found<List<Int>>? {
        for (i in words.indices) {
            var pos = i
            pos += phrase(pos, "along with", "with", "and", "plus")

            // (a) two week (and a one day) reminder
            val found = ArrayList<Int>()
            var next = pos
            while (true) {
                // the article comes before the count, e.g. a two week
                val hasArticle = at(next) in setOf("a", "an") && number(next + 1) != null
                val length = minutes(if (hasArticle) next + 1 else next) ?: break
                found.add(length.value)
                next = length.end + phrase(length.end, "and")
            }
            if (found.isNotEmpty()) {
                val end = next + phrase(next, "advance", "advanced")
                if (at(end) in setOf("reminder", "reminders")) return Found(i, end + 1, found)
            }

            // remind me two weeks before, a reminder an hour before
            val trigger = phrase(
                pos, "remind me", "a reminder", "reminder", "a reminder set for", "reminder set for"
            )
            if (trigger == 0) continue
            pos += trigger
            if (phrase(pos, "the day before", "a day before", "the night before") > 0) {
                return Found(i, pos + 3, listOf(MINUTES_IN_DAY))
            }
            if (phrase(pos, "the week before") > 0) {
                return Found(i, pos + 3, listOf(7 * MINUTES_IN_DAY))
            }
            pos += phrase(pos, "of")
            minutes(pos)?.let { length ->
                val end = length.end + phrase(
                    length.end, "before hand", "beforehand", "before", "ahead of time", "ahead",
                    "in advance", "prior", "earlier",
                )
                return Found(i, end, listOf(length.value))
            }
        }
        return null
    }

    companion object {
        const val MINUTES_IN_DAY = 24 * 60

        private val DIGITS = Regex("(\\d{1,2})(st|nd|rd|th)?")
        private val YEAR = Regex("20[2-9]\\d")
        private val SLASH_DATE = Regex("(\\d{1,2})/(\\d{1,2})(?:/(\\d{4}|\\d{2}))?")
        private val COMPACT_TIME = Regex("(\\d{1,2})(?::(\\d{2}))?(am|pm)?")
        private val RANGE_WORDS = setOf("to", "through", "thru", "until", "till", "-", "–")

        private val EVENING_WORDS =
            setOf("tonight", "night", "evening", "dinner", "supper", "concert", "movie")

        private val UNITS = listOf(
            "zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten",
            "eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen", "seventeen",
            "eighteen", "nineteen",
        ).withIndex().associate { (value, word) -> word to value }

        private val TENS = mapOf(
            "twenty" to 20, "thirty" to 30, "forty" to 40, "fifty" to 50,
            "sixty" to 60, "seventy" to 70, "eighty" to 80, "ninety" to 90,
        )

        private val ORDINALS = listOf(
            "first", "second", "third", "fourth", "fifth", "sixth", "seventh", "eighth", "ninth",
            "tenth", "eleventh", "twelfth", "thirteenth", "fourteenth", "fifteenth", "sixteenth",
            "seventeenth", "eighteenth", "nineteenth", "twentieth",
        ).withIndex().associate { (index, word) -> word to index + 1 } + ("thirtieth" to 30)

        private val MONTHS = listOf(
            listOf("january", "jan"), listOf("february", "feb"), listOf("march", "mar"),
            listOf("april", "apr"), listOf("may"), listOf("june", "jun"), listOf("july", "jul"),
            listOf("august", "aug"), listOf("september", "sept", "sep"), listOf("october", "oct"),
            listOf("november", "nov"), listOf("december", "dec"),
        ).flatMapIndexed { index, names -> names.map { it to index + 1 } }.toMap()

        private val WEEKDAYS = DayOfWeek.entries.associateBy { it.name.lowercase() }

        private val UNIT_MINUTES = mapOf(
            "minute" to 1, "hour" to 60, "day" to MINUTES_IN_DAY,
            "week" to 7 * MINUTES_IN_DAY, "month" to 30 * MINUTES_IN_DAY,
        )

        /** Whether [word] is part of a number, e.g. to split "twenty-first" */
        fun isNumberWord(word: String) = word in UNITS || word in TENS || word in ORDINALS
    }
}
