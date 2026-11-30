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
import com.acp.snakemath.core.ui.components.PillButton
import com.acp.snakemath.core.ui.theme.SnakeMathTheme
import com.acp.snakemath.core.ui.components.GameOverlayCard

@Composable
fun ClassicResultsOverlay(score: Int, completed: Boolean, onRetry: () -> Unit, onHome: () -> Unit,
    modifier: Modifier = Modifier) {
    GameOverlayCard(stringResource(if (completed) R.string.game_completed else R.string.game_over), modifier) {
        val type = SnakeMathTheme.typography
        val colors = SnakeMathTheme.colors
        BasicText(stringResource(R.string.classic_mode), style = type.title.copy(color = colors.lime))
        BasicText(stringResource(R.string.final_score), style = type.label.copy(color = colors.cream))
        BasicText(score.toString(), style = type.number.copy(color = colors.gold))
        val unavailable = stringResource(R.string.result_best_description)
        Row(Modifier.clearAndSetSemantics { contentDescription = unavailable },
            horizontalArrangement = Arrangement.spacedBy(SnakeMathTheme.dimens.smallGap)) {
            BasicText(stringResource(R.string.final_best), style = type.gameLabel.copy(color = colors.cream))
            BasicText(stringResource(R.string.unavailable_value), style = type.gameLabel.copy(color = colors.gold))
        }
        EntryPrimaryButton(stringResource(R.string.game_retry), onRetry)
        PillButton(stringResource(R.string.game_home), onHome, Modifier.fillMaxWidth())
    }
}
