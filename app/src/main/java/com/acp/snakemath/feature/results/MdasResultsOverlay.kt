package com.acp.snakemath.feature.results

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import com.acp.snakemath.R
import com.acp.snakemath.core.model.AnsweredQuestion
import com.acp.snakemath.core.model.MdasDifficulty
import com.acp.snakemath.core.ui.components.EntryPrimaryButton
import com.acp.snakemath.core.ui.components.GameOverlayCard
import com.acp.snakemath.core.ui.components.HomeIcon
import com.acp.snakemath.core.ui.components.PillButton
import com.acp.snakemath.core.ui.components.spoken
import com.acp.snakemath.core.ui.components.text
import com.acp.snakemath.core.ui.theme.SnakeMathTheme
import com.acp.snakemath.feature.modes.labelResource

/** The final score, then the question that cost the last life and what the player picked. */
@Composable
fun MdasResultsOverlay(score: Int, best: Int?, difficulty: MdasDifficulty, lastAnswer: AnsweredQuestion?,
    onRetry: () -> Unit, onHome: () -> Unit, modifier: Modifier = Modifier) {
    GameOverlayCard(stringResource(R.string.game_over), modifier) {
        val type = SnakeMathTheme.typography
        val colors = SnakeMathTheme.colors
        BasicText(stringResource(R.string.mdas_mode_level, stringResource(R.string.mdas_mode),
            stringResource(difficulty.labelResource())),
            style = type.title.copy(color = colors.lime, textAlign = TextAlign.Center))
        BasicText(stringResource(R.string.final_score), style = type.label.copy(color = colors.cream))
        BasicText(score.toString(), style = type.number.copy(color = colors.gold))
        val label = stringResource(R.string.result_best_label)
        val description = if (best == null) stringResource(R.string.score_unavailable, label)
            else stringResource(R.string.score_description, label, best)
        Row(Modifier.clearAndSetSemantics { contentDescription = description },
            horizontalArrangement = Arrangement.spacedBy(SnakeMathTheme.dimens.smallGap)) {
            BasicText(stringResource(R.string.final_best), style = type.gameLabel.copy(color = colors.cream))
            BasicText(best?.toString() ?: stringResource(R.string.unavailable_value),
                style = type.gameLabel.copy(color = colors.gold))
        }
        if (lastAnswer != null) {
            val question = lastAnswer.question
            val spoken = stringResource(R.string.math_solved_spoken, question.expression.spoken(), question.answer)
            Column(horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(SnakeMathTheme.dimens.smallGap)) {
                BasicText(stringResource(R.string.math_solved, question.expression.text(), question.answer),
                    Modifier.semantics { contentDescription = spoken },
                    style = type.gameScore.copy(color = colors.titleCreamBottom, textAlign = TextAlign.Center))
                BasicText(stringResource(R.string.mdas_picked, lastAnswer.chosenValue),
                    style = type.label.copy(color = colors.cream, textAlign = TextAlign.Center))
            }
        }
        EntryPrimaryButton(stringResource(R.string.game_retry), onRetry)
        PillButton(stringResource(R.string.game_home), onHome,
            Modifier.width(SnakeMathTheme.dimens.entryPrimaryWidth),
            icon = { HomeIcon(Modifier.size(SnakeMathTheme.dimens.secondaryIcon)) })
    }
}
