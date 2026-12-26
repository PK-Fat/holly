package org.stypox.dicio.skills.quick_note

import android.net.Uri
import org.dicio.skill.context.SkillContext
import org.dicio.skill.skill.Score
import org.dicio.skill.skill.Skill
import org.dicio.skill.skill.SkillInfo
import org.dicio.skill.skill.SkillOutput
import org.dicio.skill.standard.StandardRecognizerData
import org.stypox.dicio.sentences.Sentences
import org.stypox.dicio.util.SpeechDetails
import java.io.IOException

/**
 * quick_note.yml only decides whether a sentence is about a note. The sentence is then taken apart
 * by [NoteParser].
 */
class QuickNoteSkill(
    correspondingSkillInfo: SkillInfo,
    private val data: StandardRecognizerData<Sentences.QuickNote>,
) : Skill<String>(correspondingSkillInfo, data.specificity) {

    override fun score(ctx: SkillContext, input: String): Pair<Score, String> =
        Pair(data.score(ctx, input).first, input)

    override suspend fun generateOutput(ctx: SkillContext, inputData: String): SkillOutput {
        val note = NoteParser.parse(inputData, SpeechDetails.withPauses(inputData))
        // check now, so that a missing folder is not discovered only after dictating
        val folder = NoteFolder.get(ctx.android)
            ?: return QuickNoteOutput.NoFolder

        return if (note.isList) {
            ListNote(folder, note.title).add(ctx, note.lines)
        } else if (note.lines.isEmpty()) {
            QuickNoteOutput.AskText(folder, note.title)
        } else {
            save(ctx, folder, note.title, note.lines[0])
        }
    }

    companion object {
        fun save(
            ctx: SkillContext,
            folder: Uri,
            title: String?,
            text: String,
        ): SkillOutput = try {
            QuickNoteOutput.Saved(NoteFolder.create(ctx.android, folder, title, "$text\n"), text)
        } catch (_: IOException) {
            QuickNoteOutput.Failed
        }
    }
}
