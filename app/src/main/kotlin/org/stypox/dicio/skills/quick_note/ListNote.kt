package org.stypox.dicio.skills.quick_note

import android.net.Uri
import android.os.SystemClock
import org.dicio.skill.context.SkillContext
import org.dicio.skill.skill.AlwaysBestScore
import org.dicio.skill.skill.AlwaysWorstScore
import org.dicio.skill.skill.Score
import org.dicio.skill.skill.Skill
import org.dicio.skill.skill.SkillOutput
import org.dicio.skill.skill.Specificity
import org.stypox.dicio.skills.cancel.CancelOutput
import org.stypox.dicio.skills.cancel.CancelRequest
import org.stypox.dicio.util.SpeechDetails
import java.io.IOException

/**
 * A list that is being dictated. Short pauses separate the items of a sentence, while a longer
 * pause makes the speech recognizer stop, so the microphone is opened again until "stop" is said.
 * Every item is written to the note right away, so nothing is lost if the list is never finished.
 */
class ListNote(private val folder: Uri, private val title: String?) {
    private val items = ArrayList<String>()
    private var note: NoteFolder.SavedNote? = null
    private var lastItemTime = SystemClock.elapsedRealtime()

    /** @param said what was said, already split where there were pauses */
    fun add(ctx: SkillContext, said: List<String>): SkillOutput {
        lastItemTime = SystemClock.elapsedRealtime()
        val (newItems, isFinished) = NoteParser.splitListEnd(said)
        return orFailed {
            if (newItems.isNotEmpty()) {
                val currentNote = note
                if (currentNote == null) {
                    note = NoteFolder.create(ctx.android, folder, title, toText(newItems))
                } else {
                    NoteFolder.append(ctx.android, currentNote, toText(newItems))
                }
                items.addAll(newItems)
            }
            if (isFinished) finish() else inProgress()
        }
    }

    private fun toText(someItems: List<String>) = someItems.joinToString("") { "- $it\n" }

    private fun inProgress(): SkillOutput =
        QuickNoteOutput.ListInProgress(items.toList(), itemSkill)

    private fun finish(): SkillOutput {
        val currentNote = note ?: return QuickNoteOutput.NothingSaved
        return QuickNoteOutput.ListSaved(currentNote, items.toList())
    }

    private fun removeLast(ctx: SkillContext): SkillOutput = orFailed {
        if (items.size <= 1) {
            deleteNote(ctx)
        } else {
            NoteFolder.replace(ctx.android, note!!, toText(items.dropLast(1)))
            items.removeAt(items.size - 1)
        }
        inProgress()
    }

    /** Only ever deletes the note that this list created. */
    private fun deleteNote(ctx: SkillContext) {
        note?.let { NoteFolder.delete(ctx.android, it) }
        note = null
        items.clear()
    }

    private fun orFailed(block: () -> SkillOutput): SkillOutput = try {
        block()
    } catch (_: IOException) {
        QuickNoteOutput.Failed
    }

    /** Takes anything that is said as the next items. */
    private val itemSkill: Skill<String> = object : Skill<String>(QuickNoteInfo, Specificity.HIGH) {
        override fun score(ctx: SkillContext, input: String): Pair<Score, String> {
            // don't mistake a new request for an item if the list was abandoned
            val isAbandoned = SystemClock.elapsedRealtime() - lastItemTime > ABANDONED_MILLIS
            return Pair(if (isAbandoned) AlwaysWorstScore else AlwaysBestScore, input)
        }

        override suspend fun generateOutput(ctx: SkillContext, inputData: String): SkillOutput {
            lastItemTime = SystemClock.elapsedRealtime()
            if (NoteParser.isRemoveLast(inputData)) {
                return removeLast(ctx)
            }
            when (CancelRequest.parse(inputData)) {
                CancelRequest.CANCEL -> return orFailed {
                    deleteNote(ctx)
                    CancelOutput(startOver = false)
                }
                CancelRequest.START_OVER -> return orFailed {
                    deleteNote(ctx)
                    inProgress()
                }
                null -> {}
            }
            if (NoteParser.isListEnd(SpeechDetails.alternativesTo(inputData))) {
                return finish()
            }
            return add(ctx, NoteParser.parseItems(SpeechDetails.withPauses(inputData)))
        }
    }

    companion object {
        private const val ABANDONED_MILLIS = 60_000L
    }
}
