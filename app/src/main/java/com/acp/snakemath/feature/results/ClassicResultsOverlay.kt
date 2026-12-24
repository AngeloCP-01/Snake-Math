package com.acp.snakemath.feature.results

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import com.acp.snakemath.R
import com.acp.snakemath.core.ui.components.EntryPrimaryButton
import com.acp.snakemath.core.ui.components.HomeIcon
import com.acp.snakemath.core.ui.components.PillButton
import com.acp.snakemath.core.ui.theme.SnakeMathTheme
import com.acp.snakemath.core.ui.components.GameOverlayCard

@Composable
fun ClassicResultsOverlay(score: Int, best: Int?, completed: Boolean, onRetry: () -> Unit, onHome: () -> Unit,
    modifier: Modifier = Modifier) {
    GameOverlayCard(stringResource(if (completed) R.string.game_completed else R.string.game_over), modifier) {
        val type = SnakeMathTheme.typography
        val colors = SnakeMathTheme.colors
        BasicText(stringResource(R.string.classic_mode), style = type.title.copy(color = colors.lime))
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
        EntryPrimaryButton(stringResource(R.string.game_retry), onRetry)
        PillButton(stringResource(R.string.game_home), onHome,
            Modifier.width(SnakeMathTheme.dimens.entryPrimaryWidth),
            icon = { HomeIcon(Modifier.size(SnakeMathTheme.dimens.secondaryIcon)) })
    }
}
