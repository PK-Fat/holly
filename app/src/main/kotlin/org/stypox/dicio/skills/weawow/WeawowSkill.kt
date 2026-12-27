package org.stypox.dicio.skills.weawow

import android.content.Intent
import org.dicio.skill.context.SkillContext
import org.dicio.skill.skill.SkillInfo
import org.dicio.skill.skill.SkillOutput
import org.dicio.skill.standard.StandardRecognizerData
import org.dicio.skill.standard.StandardRecognizerSkill
import org.stypox.dicio.sentences.Sentences.Weawow

/**
 * Opens Weawow to show the forecast. The current weather is instead answered by WeatherSkill, which
 * asks [WeawowNotification] first.
 */
class WeawowSkill(correspondingSkillInfo: SkillInfo, data: StandardRecognizerData<Weawow>) :
    StandardRecognizerSkill<Weawow>(correspondingSkillInfo, data) {

    override suspend fun generateOutput(ctx: SkillContext, inputData: Weawow): SkillOutput {
        val intent = ctx.android.packageManager
            .getLaunchIntentForPackage(WeawowNotification.PACKAGE)
            ?: return WeawowOutput.Opened(isInstalled = false)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ctx.android.startActivity(intent)
        return WeawowOutput.Opened(isInstalled = true)
    }
}
