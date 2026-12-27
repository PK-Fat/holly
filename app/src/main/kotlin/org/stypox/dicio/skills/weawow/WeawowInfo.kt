package org.stypox.dicio.skills.weawow

import android.content.Context
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import org.dicio.skill.context.SkillContext
import org.dicio.skill.skill.Skill
import org.dicio.skill.skill.SkillInfo
import org.stypox.dicio.R
import org.stypox.dicio.sentences.Sentences

object WeawowInfo : SkillInfo("weawow") {
    override fun name(context: Context) =
        context.getString(R.string.skill_name_weawow)

    override fun sentenceExample(context: Context) =
        context.getString(R.string.skill_sentence_example_weawow)

    @Composable
    override fun icon() =
        rememberVectorPainter(Icons.Default.WbSunny)

    override fun build(ctx: SkillContext): Skill<*>? {
        // null for languages without a weawow.yml, so the skill is simply skipped there
        val data = Sentences.Weawow[ctx.sentencesLanguage] ?: return null
        return WeawowSkill(WeawowInfo, data)
    }
}
