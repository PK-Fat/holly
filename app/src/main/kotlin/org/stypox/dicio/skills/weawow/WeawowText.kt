package org.stypox.dicio.skills.weawow

/**
 * @param current the current temperature, and similarly the others, without the degree sign
 * @param condition e.g. "Cloudy"
 * @param precipitation for the whole day, e.g. "0.3 in", or null if none is expected
 * @param hours the time (e.g. "11pm") and temperature of the next hours
 */
data class WeawowWeather(
    val current: Int,
    val condition: String?,
    val high: Int?,
    val low: Int?,
    val precipitation: String?,
    val hours: List<Pair<String, Int>>,
)

/**
 * Makes sense of the texts in Weawow's notification, which are in this order: "52°", "/", "31°",
 * "0", "in/d", the address, "35°", "Current: Cloudy", "11pm", "34°", "in", "12am", "33°", "in"...
 */
object WeawowText {
    private val TEMPERATURE = Regex("([-−–]?)(\\d{1,3})\\s?(?:°\\s?[CF]?|℃|℉)")
    private val CONDITION = Regex("current\\s*:\\s*(.*)", RegexOption.IGNORE_CASE)
    private val HOUR = Regex("\\d{1,2}(:\\d{2})?\\s?[ap]m|\\d{1,2}:\\d{2}", RegexOption.IGNORE_CASE)
    private val NUMBER = Regex("\\d+([.,]\\d+)?")
    private val PER_DAY = Regex("(\\p{L}+)/\\p{L}+")

    /** @return null if the current temperature is not where it is expected */
    fun parse(lines: List<String>): WeawowWeather? {
        val conditionIndex = lines.indexOfFirst { CONDITION.matches(it) }
        if (conditionIndex < 0) return null
        val currentIndex = (conditionIndex - 1 downTo 0)
            .firstOrNull { temperature(lines[it]) != null } ?: return null

        // the high and low are the two temperatures around a slash
        val slash = lines.indices.firstOrNull {
            lines[it] == "/" && it > 0 && it + 1 < lines.size &&
                    temperature(lines[it - 1]) != null && temperature(lines[it + 1]) != null
        }
        // never take the high or low for the current temperature
        if (slash != null && currentIndex in slash - 1..slash + 1) return null

        return WeawowWeather(
            current = temperature(lines[currentIndex])!!,
            condition = CONDITION.matchEntire(lines[conditionIndex])!!.groupValues[1].trim()
                .takeIf { it.isNotEmpty() },
            high = slash?.let { temperature(lines[it - 1]) },
            low = slash?.let { temperature(lines[it + 1]) },
            precipitation = precipitation(lines),
            hours = hours(lines.drop(conditionIndex + 1)),
        )
    }

    private fun temperature(line: String): Int? = TEMPERATURE.matchEntire(line)?.let {
        val value = it.groupValues[2].toInt()
        if (it.groupValues[1].isEmpty()) value else -value
    }

    private fun precipitation(lines: List<String>): String? {
        val unitIndex = lines.indexOfFirst { PER_DAY.matches(it) }
        val amount = lines.getOrNull(unitIndex - 1)?.takeIf { NUMBER.matches(it) } ?: return null
        if (amount.none { it in '1'..'9' }) return null // 0 or 0.0
        return "$amount ${PER_DAY.matchEntire(lines[unitIndex])!!.groupValues[1]}"
    }

    private fun hours(lines: List<String>): List<Pair<String, Int>> {
        // the same hours are both in the small and in the expanded notification
        val hours = LinkedHashMap<String, Int>()
        lines.forEachIndexed { i, line ->
            if (HOUR.matches(line)) {
                val temperature = lines.drop(i + 1).takeWhile { !HOUR.matches(it) }
                    .firstNotNullOfOrNull { temperature(it) }
                if (temperature != null) hours.putIfAbsent(line, temperature)
            }
        }
        return hours.toList()
    }

    fun clean(lines: List<String>): List<String> =
        lines.map { it.replace(Regex("\\s+"), " ").trim() }.filter { it.isNotEmpty() }

    /** e.g. "35 degrees and cloudy. Today's high is 52 and the low is 31." */
    fun toSpeech(weather: WeawowWeather): String = buildString {
        append("It's ${spoken(weather.current)} degrees")
        weather.condition?.let { append(" and ${it.lowercase()}") }
        append(".")
        if (weather.high != null && weather.low != null) {
            append(" Today's high is ${spoken(weather.high)}")
            append(" and the low is ${spoken(weather.low)}.")
        }
        weather.precipitation?.let {
            val amount = it.replace(Regex("\\bin$"), "inches").replace(Regex("\\bmm$"), "millimeters")
            append(" Expect $amount of precipitation.")
        }
    }

    private fun spoken(temperature: Int) =
        if (temperature < 0) "minus ${-temperature}" else "$temperature"

    /**
     * Drops the words that are not part of a place, e.g. "right now" or "charlotte right now".
     * @return null if no place is left
     */
    fun cleanPlace(place: String?): String? = place
        ?.trim()
        ?.replace(NOT_A_PLACE, "")
        ?.trim()
        ?.takeIf { it.isNotEmpty() }

    private val NOT_A_PLACE = Regex(
        "(^|\\s+)((like|right|now|currently|today|outside|at the moment|at this moment|here|" +
                "around here|please)(\\s+|$))+$",
        RegexOption.IGNORE_CASE,
    )
}
