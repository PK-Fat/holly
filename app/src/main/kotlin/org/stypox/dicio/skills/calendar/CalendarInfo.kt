package org.stypox.dicio.skills.calendar

import android.content.Context
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Event
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import org.dicio.skill.context.SkillContext
import org.dicio.skill.skill.Permission
import org.dicio.skill.skill.Skill
import org.dicio.skill.skill.SkillInfo
import org.stypox.dicio.R
import org.stypox.dicio.sentences.Sentences
import org.stypox.dicio.util.PERMISSION_READ_CALENDAR
import org.stypox.dicio.util.PERMISSION_WRITE_CALENDAR

object CalendarInfo : SkillInfo("calendar") {
    override fun name(context: Context) =
        context.getString(R.string.skill_name_calendar)

    override fun sentenceExample(context: Context) =
        context.getString(R.string.skill_sentence_example_calendar)

    @Composable
    override fun icon() =
        rememberVectorPainter(Icons.Default.Event)

    override val neededPermissions: List<Permission>
            = listOf(PERMISSION_READ_CALENDAR, PERMISSION_WRITE_CALENDAR)

    override fun build(ctx: SkillContext): Skill<*>? {
        // null for languages without a calendar.yml, so the skill is simply skipped there
        val data = Sentences.Calendar[ctx.sentencesLanguage] ?: return null
        val yesNoData = Sentences.UtilYesNo[ctx.sentencesLanguage] ?: return null
        return CalendarSkill(CalendarInfo, data, yesNoData)
    }
}
