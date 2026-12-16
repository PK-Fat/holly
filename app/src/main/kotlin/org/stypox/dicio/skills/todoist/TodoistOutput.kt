package org.stypox.dicio.skills.todoist

import org.dicio.skill.context.SkillContext
import org.dicio.skill.skill.SkillOutput
import org.stypox.dicio.R
import org.stypox.dicio.io.graphical.HeadlineSpeechSkillOutput
import org.stypox.dicio.util.getString

sealed interface TodoistOutput : SkillOutput {
    data class Added(
        val content: String,
        val due: String?, // Todoist's own wording, e.g. "Dec 16 3:00 PM"
    ) : TodoistOutput, HeadlineSpeechSkillOutput {
        override fun getSpeechOutput(ctx: SkillContext): String =
            if (due == null) {
                ctx.getString(R.string.skill_todoist_added, content)
            } else {
                ctx.getString(R.string.skill_todoist_added_due, content, due)
            }
    }

    data object NothingToAdd : TodoistOutput, HeadlineSpeechSkillOutput {
        override fun getSpeechOutput(ctx: SkillContext): String =
            ctx.getString(R.string.skill_todoist_nothing_to_add)
    }

    data object NoToken : TodoistOutput, HeadlineSpeechSkillOutput {
        override fun getSpeechOutput(ctx: SkillContext): String =
            ctx.getString(R.string.skill_todoist_no_token)
    }

    data class Rejected(val code: Int) : TodoistOutput, HeadlineSpeechSkillOutput {
        override fun getSpeechOutput(ctx: SkillContext): String =
            if (code == 401 || code == 403) {
                ctx.getString(R.string.skill_todoist_bad_token)
            } else {
                ctx.getString(R.string.skill_todoist_rejected, code)
            }
    }
}
