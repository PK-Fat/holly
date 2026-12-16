package org.stypox.dicio.skills.todoist

import org.dicio.skill.context.SkillContext
import org.dicio.skill.skill.SkillInfo
import org.dicio.skill.skill.SkillOutput
import org.dicio.skill.standard.StandardRecognizerData
import org.dicio.skill.standard.StandardRecognizerSkill
import org.json.JSONObject
import org.stypox.dicio.BuildConfig
import org.stypox.dicio.sentences.Sentences.Todoist

class TodoistSkill(correspondingSkillInfo: SkillInfo, data: StandardRecognizerData<Todoist>) :
    StandardRecognizerSkill<Todoist>(correspondingSkillInfo, data) {

    override suspend fun generateOutput(ctx: SkillContext, inputData: Todoist): SkillOutput {
        val text = when (inputData) {
            is Todoist.Add -> inputData.task
        }?.trim()

        if (text.isNullOrEmpty()) {
            return TodoistOutput.NothingToAdd
        }

        // Alpha: the token comes from local.properties via BuildConfig.
        // TODO move it to a skill settings screen (like weather's default city).
        val token = BuildConfig.TODOIST_TOKEN
        if (token.isBlank()) {
            return TodoistOutput.NoToken
        }

        // Network failures throw IOException; Holly's evaluator already shows those
        // as "Network error", so they're not caught here.
        val response = TodoistApi.quickAdd(token, text)
        if (response.code !in 200..299) {
            return TodoistOutput.Rejected(response.code)
        }

        val task = JSONObject(response.body)
        val due = task.optJSONObject("due")?.optString("string")?.takeIf { it.isNotBlank() }
        return TodoistOutput.Added(
            content = task.optString("content", text),
            due = due,
        )
    }
}
