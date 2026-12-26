package org.stypox.dicio.skills.calendar

import org.dicio.skill.context.SkillContext
import org.dicio.skill.skill.AlwaysWorstScore
import org.dicio.skill.skill.Score
import org.dicio.skill.skill.Skill
import org.dicio.skill.skill.SkillInfo
import org.dicio.skill.skill.SkillOutput
import org.dicio.skill.standard.StandardRecognizerData
import org.stypox.dicio.sentences.Sentences
import java.time.LocalDateTime

/**
 * calendar.yml only decides whether a sentence is about adding an event. The sentence is then
 * taken apart by [EventParser], because titles, dates and calendars can come in any order.
 */
class CalendarSkill(
    correspondingSkillInfo: SkillInfo,
    private val data: StandardRecognizerData<Sentences.Calendar>,
    private val yesNoData: StandardRecognizerData<Sentences.UtilYesNo>,
) : Skill<String>(correspondingSkillInfo, data.specificity) {

    override fun score(ctx: SkillContext, input: String): Pair<Score, String> =
        Pair(
            if (EventParser.isQuestion(input)) AlwaysWorstScore else data.score(ctx, input).first,
            input,
        )

    override suspend fun generateOutput(ctx: SkillContext, inputData: String): SkillOutput {
        val event = EventParser.parse(inputData, LocalDateTime.now())
        if (event.title.isBlank()) {
            return CalendarOutput.NoTitle
        }
        // check now, so that a missing calendar is not discovered only after confirming
        val calendarId = CalendarStore.findId(ctx.android, event.calendar)
            ?: return CalendarOutput.CalendarNotFound(event.calendar)

        return if (event.time == null) {
            CalendarOutput.AskWhen(event, calendarId, yesNoData)
        } else {
            CalendarOutput.Confirm(event, calendarId, yesNoData)
        }
    }
}
