package org.stypox.dicio.skills.quick_note

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import org.dicio.skill.context.SkillContext
import org.dicio.skill.skill.Skill
import org.dicio.skill.skill.SkillInfo
import org.stypox.dicio.R
import org.stypox.dicio.sentences.Sentences
import org.stypox.dicio.settings.ui.SettingsItem

object QuickNoteInfo : SkillInfo("quick_note") {
    override fun name(context: Context) =
        context.getString(R.string.skill_name_quick_note)

    override fun sentenceExample(context: Context) =
        context.getString(R.string.skill_sentence_example_quick_note)

    @Composable
    override fun icon() =
        rememberVectorPainter(Icons.Default.EditNote)

    override fun build(ctx: SkillContext): Skill<*>? {
        // null for languages without a quick_note.yml, so the skill is simply skipped there
        val data = Sentences.QuickNote[ctx.sentencesLanguage] ?: return null
        return QuickNoteSkill(QuickNoteInfo, data)
    }

    override val renderSettings: @Composable () -> Unit get() = @Composable {
        val context = LocalContext.current
        var folder by remember { mutableStateOf(NoteFolder.get(context)) }
        val pickFolder = rememberFolderPicker { folder = it }

        SettingsItem(
            modifier = Modifier.clickable(onClick = pickFolder),
            title = stringResource(R.string.pref_quick_note_folder),
            description = folder?.let(NoteFolder::describe)
                ?: stringResource(R.string.pref_quick_note_folder_not_set),
        )
    }
}

/**
 * @param onPicked called after the folder has been saved in [NoteFolder]
 * @return a function that opens Android's folder picker
 */
@Composable
internal fun rememberFolderPicker(onPicked: (Uri) -> Unit): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) { // null if the picker was closed
            NoteFolder.set(context, uri)
            onPicked(uri)
        }
    }
    return { launcher.launch(NoteFolder.suggestedUri) }
}
