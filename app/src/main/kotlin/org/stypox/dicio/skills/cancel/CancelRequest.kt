package org.stypox.dicio.skills.cancel

/** A way to back out of what is being said or done. */
enum class CancelRequest {
    CANCEL,
    START_OVER,
    ;

    companion object {
        private const val FILLER = "((no|wait|oh|uh|um|ok|okay|hold on|holly) )*"

        // these also work at the end of a sentence, e.g. "add a note with the no wait start over"
        private const val START_OVER_WORDS =
            "(let me )?(start over|start again|start that over|try again|try that again)"
        private const val CANCEL_WORDS = "never ?mind|scratch that|cancel that|forget it|forget that"

        private val IS_START_OVER = Regex("(^|.*\\s)$START_OVER_WORDS")
        private val IS_CANCEL = Regex("(^|.*\\s)($CANCEL_WORDS)|$FILLER(cancel|cancel it|scratch)")

        /** @return null if [input] is not about cancelling */
        fun parse(input: String): CancelRequest? {
            val text = input.lowercase().replace(Regex("[.,!?]"), " ")
                .replace(Regex("\\s+"), " ").trim().removeSuffix(" please")
            return when {
                IS_START_OVER.matches(text) -> START_OVER
                IS_CANCEL.matches(text) -> CANCEL
                else -> null
            }
        }
    }
}
