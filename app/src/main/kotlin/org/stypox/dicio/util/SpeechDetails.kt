package org.stypox.dicio.util

/** A word along with when it was said, in seconds. */
data class TimedWord(val text: String, val start: Double, val end: Double)

/**
 * What the speech recognizer knows about the last thing that was said, besides the text itself.
 * Skills only receive plain text, so the ones that need more can look it up here. For typed text
 * there are no details, and the text is returned as it is.
 */
object SpeechDetails {
    /** A silence between two words counts as a pause from this many seconds. */
    private const val MIN_PAUSE_SECONDS = 0.2

    private class Utterance(val text: String, val withPauses: String)

    // the possible interpretations of the last sentence, the most likely first
    @Volatile
    private var lastUtterances: List<Utterance> = listOf()

    fun set(utterances: List<Pair<String, List<TimedWord>>>) {
        lastUtterances = utterances.map { (text, words) ->
            Utterance(text, if (words.isEmpty()) text else joinWithPauses(words))
        }
    }

    /** @return [text] with a comma wherever there was a pause */
    fun withPauses(text: String): String =
        lastUtterances.firstOrNull { it.text == text }?.withPauses ?: text

    /** @return everything that [text] may have been according to the recognizer, itself included */
    fun alternativesTo(text: String): List<String> =
        lastUtterances.map { it.text }.takeIf { text in it } ?: listOf(text)

    internal fun joinWithPauses(words: List<TimedWord>): String = buildString {
        words.forEachIndexed { i, word ->
            if (i > 0) {
                val isPause = word.start - words[i - 1].end >= MIN_PAUSE_SECONDS
                append(if (isPause) ", " else " ")
            }
            append(word.text)
        }
    }
}
