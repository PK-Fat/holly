package org.stypox.dicio.skills.cancel

import org.dicio.skill.context.SkillContext
import org.dicio.skill.skill.AlwaysBestScore
import org.dicio.skill.skill.AlwaysWorstScore
import org.dicio.skill.skill.InteractionPlan
import org.dicio.skill.skill.Score
import org.dicio.skill.skill.Skill
import org.dicio.skill.skill.SkillInfo
import org.dicio.skill.skill.SkillOutput
import org.dicio.skill.skill.Specificity
import org.stypox.dicio.R
import org.stypox.dicio.io.graphical.HeadlineSpeechSkillOutput
import org.stypox.dicio.util.getString

/**
 * Handles "never mind" and "start over". It must be the first in SkillHandler's list, so that it
 * wins over the skill the rest of the sentence was meant for.
 */
class CancelSkill(correspondingSkillInfo: SkillInfo) :
    Skill<CancelRequest?>(correspondingSkillInfo, Specificity.HIGH) {

    override fun score(ctx: SkillContext, input: String): Pair<Score, CancelRequest?> {
        val request = CancelRequest.parse(input)
        return Pair(if (request == null) AlwaysWorstScore else AlwaysBestScore, request)
    }

    override suspend fun generateOutput(
        ctx: SkillContext,
        inputData: CancelRequest?,
    ): SkillOutput = CancelOutput(startOver = inputData == CancelRequest.START_OVER)
}

data class CancelOutput(private val startOver: Boolean) : HeadlineSpeechSkillOutput {
    override fun getSpeechOutput(ctx: SkillContext): String = ctx.getString(
        if (startOver) R.string.skill_cancel_start_over else R.string.skill_cancel_canceled
    )

    override fun getInteractionPlan(ctx: SkillContext): InteractionPlan =
        if (startOver) InteractionPlan.Continue(reopenMicrophone = true)
        else InteractionPlan.FinishInteraction
}
