package org.stypox.dicio.skills.calendar

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import org.dicio.skill.context.SkillContext
import org.dicio.skill.skill.AlwaysBestScore
import org.dicio.skill.skill.AlwaysWorstScore
import org.dicio.skill.skill.InteractionPlan
import org.dicio.skill.skill.Score
import org.dicio.skill.skill.Skill
import org.dicio.skill.skill.SkillOutput
import org.dicio.skill.skill.Specificity
import org.dicio.skill.standard.StandardRecognizerData
import org.stypox.dicio.R
import org.stypox.dicio.io.graphical.Body
import org.stypox.dicio.io.graphical.Headline
import org.stypox.dicio.io.graphical.HeadlineSpeechSkillOutput
import org.stypox.dicio.io.graphical.Subtitle
import org.stypox.dicio.sentences.Sentences
import org.stypox.dicio.util.RecognizeYesNoSkill
import org.stypox.dicio.util.getString
import java.time.LocalDateTime

sealed interface CalendarOutput : SkillOutput {

    /** Reads the event back, and only adds it after a yes. */
    class Confirm(
        private val event: ParsedEvent,
        private val calendarId: Long,
        private val yesNoData: StandardRecognizerData<Sentences.UtilYesNo>,
    ) : CalendarOutput {
        override fun getSpeechOutput(ctx: SkillContext): String {
            val time = EventFormatter.time(event.time!!, LocalDateTime.now())
            return if (event.reminders.isEmpty()) {
                ctx.getString(
                    R.string.skill_calendar_confirm, event.title, event.calendar.displayName, time
                )
            } else {
                ctx.getString(
                    R.string.skill_calendar_confirm_reminder, event.title,
                    event.calendar.displayName, time, EventFormatter.reminders(event),
                )
            }
        }

        override fun getInteractionPlan(ctx: SkillContext): InteractionPlan {
            val yesNoSkill = object : RecognizeYesNoSkill(CalendarInfo, yesNoData) {
                override suspend fun generateOutput(
                    ctx: SkillContext,
                    inputData: Boolean,
                ): SkillOutput = when {
                    !inputData -> NotAdded
                    CalendarStore.insert(ctx.android, calendarId, event) -> Added(event)
                    else -> Failed(event.calendar)
                }
            }
            return InteractionPlan.ReplaceSubInteraction(
                reopenMicrophone = true,
                nextSkills = listOf(yesNoSkill),
            )
        }

        @Composable
        override fun GraphicalOutput(ctx: SkillContext) = EventDetails(event)
    }

    class AskWhen(
        private val event: ParsedEvent,
        private val calendarId: Long,
        private val yesNoData: StandardRecognizerData<Sentences.UtilYesNo>,
    ) : CalendarOutput, HeadlineSpeechSkillOutput {
        override fun getSpeechOutput(ctx: SkillContext): String =
            ctx.getString(R.string.skill_calendar_ask_when, event.title)

        override fun getInteractionPlan(ctx: SkillContext): InteractionPlan {
            val whenSkill = object : Skill<EventTime?>(CalendarInfo, Specificity.HIGH) {
                override fun score(ctx: SkillContext, input: String): Pair<Score, EventTime?> {
                    val time = EventParser.parseTime(input, LocalDateTime.now())
                    return Pair(if (time == null) AlwaysWorstScore else AlwaysBestScore, time)
                }

                override suspend fun generateOutput(
                    ctx: SkillContext,
                    inputData: EventTime?,
                ): SkillOutput {
                    if (inputData == null) return NotAdded // impossible, see score()
                    val eventWithTime = event.copy(
                        time = inputData,
                        reminders = event.reminders.map {
                            EventParser.adaptReminder(it, inputData is EventTime.AllDay)
                        },
                    )
                    return Confirm(eventWithTime, calendarId, yesNoData)
                }
            }
            // allow saying "no" or "never mind"
            val cancelSkill = object : RecognizeYesNoSkill(CalendarInfo, yesNoData) {
                override suspend fun generateOutput(
                    ctx: SkillContext,
                    inputData: Boolean,
                ): SkillOutput =
                    if (inputData) AskWhen(event, calendarId, yesNoData) else NotAdded
            }
            return InteractionPlan.ReplaceSubInteraction(
                reopenMicrophone = true,
                nextSkills = listOf(whenSkill, cancelSkill),
            )
        }
    }

    class Added(private val event: ParsedEvent) : CalendarOutput {
        override fun getSpeechOutput(ctx: SkillContext): String =
            ctx.getString(R.string.skill_calendar_added, event.calendar.displayName)

        @Composable
        override fun GraphicalOutput(ctx: SkillContext) = Headline(text = getSpeechOutput(ctx))
    }

    data object NotAdded : CalendarOutput, HeadlineSpeechSkillOutput {
        override fun getSpeechOutput(ctx: SkillContext): String =
            ctx.getString(R.string.skill_calendar_not_added)
    }

    data object NoTitle : CalendarOutput, HeadlineSpeechSkillOutput {
        override fun getSpeechOutput(ctx: SkillContext): String =
            ctx.getString(R.string.skill_calendar_no_title)
    }

    data class CalendarNotFound(private val calendar: HollyCalendar) :
        CalendarOutput, HeadlineSpeechSkillOutput {
        override fun getSpeechOutput(ctx: SkillContext): String =
            ctx.getString(R.string.skill_calendar_not_found, calendar.displayName)
    }

    data class Failed(private val calendar: HollyCalendar) :
        CalendarOutput, HeadlineSpeechSkillOutput {
        override fun getSpeechOutput(ctx: SkillContext): String =
            ctx.getString(R.string.skill_calendar_failed, calendar.displayName)
    }
}

@Composable
private fun EventDetails(event: ParsedEvent) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Headline(text = event.title)
        Subtitle(text = EventFormatter.time(event.time!!, LocalDateTime.now(), withEnd = true))
        Body(text = event.calendar.displayName)
        if (event.reminders.isNotEmpty()) {
            Body(text = EventFormatter.reminders(event).replaceFirstChar { it.uppercase() })
        }
    }
}
