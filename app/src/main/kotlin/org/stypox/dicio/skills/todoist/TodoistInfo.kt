package org.stypox.dicio.skills.todoist

import android.content.Context
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import org.dicio.skill.context.SkillContext
import org.dicio.skill.skill.Skill
import org.dicio.skill.skill.SkillInfo
import org.stypox.dicio.R
import org.stypox.dicio.sentences.Sentences

object TodoistInfo : SkillInfo("todoist") {
    override fun name(context: Context) =
        context.getString(R.string.skill_name_todoist)

    override fun sentenceExample(context: Context) =
        context.getString(R.string.skill_sentence_example_todoist)

    @Composable
    override fun icon() =
        rememberVectorPainter(Icons.Default.TaskAlt)

    override fun build(ctx: SkillContext): Skill<*>? {
        // null for languages without a todoist.yml, so the skill is simply skipped there
        val data = Sentences.Todoist[ctx.sentencesLanguage] ?: return null
        return TodoistSkill(TodoistInfo, data)
    }
}
