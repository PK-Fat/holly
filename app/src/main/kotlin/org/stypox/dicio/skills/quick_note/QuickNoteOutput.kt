package org.stypox.dicio.skills.quick_note

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ElevatedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.dicio.skill.context.SkillContext
import org.dicio.skill.skill.AlwaysWorstScore
import org.dicio.skill.skill.InteractionPlan
import org.dicio.skill.skill.Score
import org.dicio.skill.skill.Skill
import org.dicio.skill.skill.SkillOutput
import org.stypox.dicio.R
import org.stypox.dicio.io.graphical.Body
import org.stypox.dicio.io.graphical.Headline
import org.stypox.dicio.io.graphical.HeadlineSpeechSkillOutput
import org.stypox.dicio.io.graphical.Subtitle
import org.stypox.dicio.skills.cancel.CancelRequest
import org.stypox.dicio.util.RecognizeEverythingSkill
import org.stypox.dicio.util.getString

sealed interface QuickNoteOutput : SkillOutput {

    class Saved(
        private val note: NoteFolder.SavedNote,
        private val text: String,
    ) : QuickNoteOutput {
        override fun getSpeechOutput(ctx: SkillContext): String =
            ctx.getString(R.string.skill_quick_note_saved)

        @Composable
        override fun GraphicalOutput(ctx: SkillContext) = NoteContent(note.name, listOf(text))
    }

    /** "take a note", without saying what to write */
    class AskText(
        private val folder: Uri,
        private val title: String?,
    ) : QuickNoteOutput, HeadlineSpeechSkillOutput {
        override fun getSpeechOutput(ctx: SkillContext): String =
            ctx.getString(R.string.skill_quick_note_ask_text)

        override fun getInteractionPlan(ctx: SkillContext): InteractionPlan {
            val textSkill = object : RecognizeEverythingSkill(QuickNoteInfo) {
                // leave "never mind" and "start over" to CancelSkill
                override fun score(ctx: SkillContext, input: String): Pair<Score, String> =
                    if (CancelRequest.parse(input) == null) super.score(ctx, input)
                    else Pair(AlwaysWorstScore, input)

                override suspend fun generateOutput(
                    ctx: SkillContext,
                    inputData: String,
                ): SkillOutput =
                    QuickNoteSkill.save(ctx, folder, title, NoteParser.parseBody(inputData))
            }
            return InteractionPlan.ReplaceSubInteraction(
                reopenMicrophone = true,
                nextSkills = listOf(textSkill),
            )
        }
    }

    class ListInProgress(
        private val items: List<String>,
        private val itemSkill: Skill<*>,
    ) : QuickNoteOutput {
        // stay silent between items, so that the microphone opens again as soon as possible
        override fun getSpeechOutput(ctx: SkillContext): String =
            if (items.isEmpty()) ctx.getString(R.string.skill_quick_note_ask_items) else ""

        override fun getInteractionPlan(ctx: SkillContext): InteractionPlan =
            InteractionPlan.ReplaceSubInteraction(
                reopenMicrophone = true,
                nextSkills = listOf(itemSkill),
            )

        @Composable
        override fun GraphicalOutput(ctx: SkillContext) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (items.isEmpty()) {
                    Headline(text = stringResource(R.string.skill_quick_note_ask_items))
                } else {
                    Subtitle(text = items.joinToString("\n") { "• $it" })
                }
                Body(text = stringResource(R.string.skill_quick_note_list_hint))
            }
        }
    }

    class ListSaved(
        private val note: NoteFolder.SavedNote,
        private val items: List<String>,
    ) : QuickNoteOutput {
        override fun getSpeechOutput(ctx: SkillContext): String =
            ctx.getString(R.string.skill_quick_note_list_saved, items.size)

        @Composable
        override fun GraphicalOutput(ctx: SkillContext) =
            NoteContent(note.name, items.map { "• $it" })
    }

    data object NothingSaved : QuickNoteOutput, HeadlineSpeechSkillOutput {
        override fun getSpeechOutput(ctx: SkillContext): String =
            ctx.getString(R.string.skill_quick_note_nothing_saved)
    }

    data object Failed : QuickNoteOutput {
        override fun getSpeechOutput(ctx: SkillContext): String =
            ctx.getString(R.string.skill_quick_note_failed)

        @Composable
        override fun GraphicalOutput(ctx: SkillContext) = PickFolder(getSpeechOutput(ctx))
    }

    data object NoFolder : QuickNoteOutput {
        override fun getSpeechOutput(ctx: SkillContext): String =
            ctx.getString(R.string.skill_quick_note_no_folder)

        @Composable
        override fun GraphicalOutput(ctx: SkillContext) = PickFolder(getSpeechOutput(ctx))
    }
}

@Composable
private fun NoteContent(name: String, lines: List<String>) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Headline(text = name)
        for (line in lines) {
            Subtitle(text = line)
        }
    }
}

@Composable
private fun PickFolder(message: String) {
    var isPicked by rememberSaveable { mutableStateOf(false) }
    val pickFolder = rememberFolderPicker { isPicked = true }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        if (isPicked) {
            Headline(text = stringResource(R.string.skill_quick_note_folder_picked))
        } else {
            Headline(text = message)
            ElevatedButton(onClick = pickFolder) {
                Text(text = stringResource(R.string.skill_quick_note_pick_folder))
            }
        }
    }
}
