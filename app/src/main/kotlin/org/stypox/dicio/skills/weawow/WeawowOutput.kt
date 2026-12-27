package org.stypox.dicio.skills.weawow

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.dicio.skill.context.SkillContext
import org.dicio.skill.skill.SkillOutput
import org.stypox.dicio.R
import org.stypox.dicio.io.graphical.Body
import org.stypox.dicio.io.graphical.Headline
import org.stypox.dicio.io.graphical.HeadlineSpeechSkillOutput
import org.stypox.dicio.io.graphical.Subtitle
import org.stypox.dicio.util.getString

sealed interface WeawowOutput : SkillOutput {

    class Weather(private val weather: WeawowWeather) : WeawowOutput {
        override fun getSpeechOutput(ctx: SkillContext): String = WeawowText.toSpeech(weather)

        @Composable
        override fun GraphicalOutput(ctx: SkillContext) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Headline(text = listOfNotNull("${weather.current}°", weather.condition).joinToString(" "))
                if (weather.high != null && weather.low != null) {
                    Subtitle(
                        text = ctx.getString(
                            R.string.skill_weawow_high_low, weather.high, weather.low
                        )
                    )
                }
                weather.precipitation?.let {
                    Body(text = ctx.getString(R.string.skill_weawow_precipitation, it))
                }
                if (weather.hours.isNotEmpty()) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                    ) {
                        for ((hour, temperature) in weather.hours) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(text = hour, style = MaterialTheme.typography.bodySmall)
                                Text(
                                    text = "$temperature°",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                            }
                        }
                    }
                }
                Text(
                    text = ctx.getString(R.string.skill_weawow_source),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }

    /** The weather from [output] instead, with an explanation of why it's not from Weawow. */
    class Fallback(
        private val output: SkillOutput,
        private val reason: WeawowNotification.Result,
    ) : WeawowOutput {
        override fun getSpeechOutput(ctx: SkillContext): String = output.getSpeechOutput(ctx)

        @Composable
        override fun GraphicalOutput(ctx: SkillContext) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                output.GraphicalOutput(ctx)
                SelectionContainer {
                    Body(
                        text = when (reason) {
                            is WeawowNotification.Result.NoNotification ->
                                ctx.getString(R.string.skill_weawow_no_notification)
                            is WeawowNotification.Result.NotUnderstood -> ctx.getString(
                                R.string.skill_weawow_not_understood,
                                reason.lines.joinToString("\n"),
                            )
                            else -> ctx.getString(R.string.skill_weawow_no_access)
                        }
                    )
                }
            }
        }
    }

    data class Opened(private val isInstalled: Boolean) : WeawowOutput, HeadlineSpeechSkillOutput {
        override fun getSpeechOutput(ctx: SkillContext): String = ctx.getString(
            if (isInstalled) R.string.skill_weawow_opening else R.string.skill_weawow_not_installed
        )
    }
}
