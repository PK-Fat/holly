package org.stypox.dicio.skills.quick_note

/**
 * @param title null if none was said, in which case the note is named after the date and time
 * @param isList whether [lines] are the items of a list
 * @param lines what to write in the note, empty if nothing was said yet
 */
data class ParsedNote(
    val title: String?,
    val isList: Boolean,
    val lines: List<String>,
)

/**
 * Splits a sentence such as "add a note titled groceries with the following list eggs" into title
 * and content.
 */
object NoteParser {
    /** @param withPauses the same words as [input], but with a comma wherever there was a pause */
    fun parse(input: String, withPauses: String = input): ParsedNote {
        var rest = input.trim().replace('’', '\'')
        rest = TRIGGER.replaceFirst(rest, "").trim()
        rest = VAULT.replaceFirst(rest, "").trim()

        var title: String? = null
        TITLE_START.find(rest)?.let { titleStart ->
            val afterStart = rest.substring(titleStart.range.last + 1)
            val quoted = QUOTED.find(afterStart)
            if (quoted != null) {
                title = quoted.groupValues.drop(1).first { it.isNotEmpty() }
                rest = afterStart.substring(quoted.range.last + 1).trim()
            } else {
                // the title goes on until something like "that says"
                val contentStart = CONTENT_START.find(afterStart)
                title = afterStart.substring(0, contentStart?.range?.first ?: afterStart.length)
                rest = contentStart?.let { afterStart.substring(it.range.first).trim() } ?: ""
            }
            title = title?.clean()?.takeIf { it.isNotEmpty() }
        }

        val listStart = LIST_START.find(rest)
        if (listStart != null) {
            // take the same words from the text with pauses, to know where each item ends
            val items = rest.substring(listStart.range.last + 1)
            val itemWordCount = items.split(WHITESPACE).count { it.isNotEmpty() }
            val itemsWithPauses =
                withPauses.trim().split(WHITESPACE).takeLast(itemWordCount).joinToString(" ")
            return ParsedNote(title, true, parseItems(itemsWithPauses))
        }
        val body = BODY_START.replaceFirst(rest, "").clean()
        return ParsedNote(title, false, listOf(body).filter { it.isNotEmpty() })
    }

    /** Splits at each comma, which is either typed, said ("eggs comma bacon") or a pause. */
    fun parseItems(input: String): List<String> = input
        .split(ITEM_SEPARATOR)
        .map { LEADING_AND.replaceFirst(it.trim(), "").clean() }
        .filter { it.isNotEmpty() }

    /** The text for the answer to "What should the note say?" */
    fun parseBody(input: String): String = input.clean()

    /**
     * Looks for "stop" or "that's all" at the end of a list.
     * @return the actual items, and whether the list is finished
     */
    fun splitListEnd(items: List<String>): Pair<List<String>, Boolean> {
        val last = items.lastOrNull() ?: return Pair(items, false)
        if (isListEnd(listOf(last))) return Pair(items.dropLast(1), true)
        // "sausage and that's it" without any pause
        val end = LIST_END_AFTER_ITEM.find(last) ?: return Pair(items, false)
        return Pair(items.dropLast(1) + last.substring(0, end.range.first), true)
    }

    /** @param alternatives everything that the sentence may have been, the most likely first */
    fun isListEnd(alternatives: List<String>): Boolean {
        val said = alternatives.firstOrNull()?.trim()?.lowercase() ?: return false
        return LIST_END.matches(said) || said in SOUNDS_LIKE_DONE ||
                // "done" is often misheard, while e.g. "stock" must not be taken for "stop"
                alternatives.any { it.contains("done") && LIST_END.matches(it.trim()) }
    }

    /** "scratch that" removes the last item of a list. */
    fun isRemoveLast(input: String): Boolean = REMOVE_LAST.matches(input.trim())

    private fun String.clean(): String = joinDigits(this)
        .trim { it.isWhitespace() || it in "\"“”,;:" }
        .replaceFirstChar { it.uppercase() }

    /**
     * Turns digits said one by one into a number, e.g. "seven oh four" into "704", and formats it
     * like a phone number if it's long enough for one. Needs at least three digits in a row, so
     * "one two" and "buy two eggs" are not touched.
     */
    internal fun joinDigits(text: String): String {
        val words = text.split(WHITESPACE)
        val result = ArrayList<String>()
        var i = 0
        while (i < words.size) {
            var end = i
            val digits = StringBuilder()
            while (end < words.size) {
                val word = words[end].lowercase()
                digits.append(DIGITS[word] ?: if (word == "oh" || word == "o") "0" else break)
                end++
            }
            // "oh" is zero only inside of a number
            if (end - i >= 3 && words[i].lowercase() in DIGITS) {
                result.add(formatDigits(digits.toString()))
                i = end
            } else {
                result.add(words[i])
                i++
            }
        }
        return result.joinToString(" ")
    }

    private fun formatDigits(digits: String): String = when (digits.length) {
        10 -> "${digits.take(3)}-${digits.substring(3, 6)}-${digits.substring(6)}"
        7 -> "${digits.take(3)}-${digits.substring(3)}"
        else -> digits
    }

    private val DIGITS = mapOf(
        "zero" to "0", "one" to "1", "two" to "2", "three" to "3", "four" to "4",
        "five" to "5", "six" to "6", "seven" to "7", "eight" to "8", "nine" to "9",
    )

    private fun regex(pattern: String) = Regex(pattern, RegexOption.IGNORE_CASE)

    private val WHITESPACE = Regex("\\s+")

    private val TRIGGER = regex(
        // the recognizer sometimes hears a small word before the command, e.g. "the add a note"
        "^((the|a|and|so|uh|um|ok|okay|hey|holly|please) )*((add|make|take|create|write( down)?|start|save|leave|jot down) (me )?" +
                "((a|an|another|the) )?|new |quick )?(new )?(quick )?note( to self)?\\b[,:]?"
    )
    private val VAULT =
        regex("^(to|in|into|on) (my )?(obsidian|quick notes?|notes|vault|scratch ?pad)\\b[,:]?")
    private val TITLE_START = regex("^(titled|entitled|title|called|named|with the title( of)?)\\b:?\\s*")
    private val QUOTED = Regex("^(?:[“\"]([^”\"]+)[”\"]|['‘](.+)['’](?=\\s|[.,;:]|$))")

    /** "list", and what the speech recognizer writes when it mishears it. */
    private const val LIST_WORD = "(lists?|listed|listen|least|lift|lived|lest)"

    /** After "with the following" it must be a list, whatever the next word was heard as. */
    private const val WITH_FOLLOWING = "(with|when|and) ((a|the|this) )?following \\w+"
    private const val LIST =
        "($WITH_FOLLOWING|(that says )?((a|the|this) )?following $LIST_WORD|" +
                "(with|when|and|that has|containing|of) ((a|the|this) )?lists?|" +
                // "the list is on the fridge" is not a list
                "((a|the) )?lists? of|lists?)( of)?( items)?\\b[,:]?"
    private val LIST_START = regex("^$LIST")
    private val CONTENT_START = regex(
        "\\b(that|which) (says|reads|said)\\b|\\bsaying\\b|\\bwith the (text|note|words)\\b|" +
                "\\b(with|when|and|that has|containing) ((a|the|this) )?(following \\w+|lists?)\\b"
    )
    private val BODY_START = regex(
        "^((that|which) (says|reads|said)|saying|with the (text|note|words)|that|to|and|:|-)" +
                "(?=\\s|$)[,:]?\\s*"
    )
    private val ITEM_SEPARATOR = regex(",|\\bcomma\\b|\\bnext item\\b")
    private val LEADING_AND = regex("^(and|then|also)\\s+")
    private const val THATS_ALL = "that's it|that's all|that is it|that is all|that's everything"
    private val LIST_END = regex(
        "(and )?(stop|((i'm|i am|all) )?(done|finished)|$THATS_ALL|" +
                "(stop|end|finish|save)( of)? (the |my )?(list|note)|save it)[.!]?"
    )
    private val LIST_END_AFTER_ITEM = regex("\\s(and )?($THATS_ALL)[.!]?$")

    /** What the small Vosk model writes when "done" is said on its own. */
    private val SOUNDS_LIKE_DONE = setOf("dang", "dinah", "none", "dun", "dawn", "don", "dan")
    private val REMOVE_LAST =
        regex("(no )?(scratch( that)?|undo( that)?|(remove|delete) (that|the last (one|item)))[.!]?")
}
