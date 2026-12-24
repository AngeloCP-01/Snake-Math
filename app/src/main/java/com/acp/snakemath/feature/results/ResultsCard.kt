package com.acp.snakemath.feature.results

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import com.acp.snakemath.R
import com.acp.snakemath.core.ui.components.*
import com.acp.snakemath.core.ui.theme.SnakeMathTheme

/**
 * The card of a finished round, as both modes show it. [beatenBest] is the old best if this score is
 * higher; that and a full board get the gold look. [explanation] stands between the scores and the buttons.
 */
@Composable
internal fun ResultsCard(completed: Boolean, score: Int, best: Int?, beatenBest: Int?, mode: String,
    level: String?, onRetry: () -> Unit, onHome: () -> Unit, modifier: Modifier = Modifier,
    explanation: @Composable (RoundCardLook) -> Unit) {
    val win = completed || beatenBest != null
    val title = stringResource(when {
        completed -> R.string.game_completed
        beatenBest != null -> R.string.result_new_best
        else -> R.string.game_over
    })
    RoundCard(title, win, modifier) { look ->
        if (win) Box(Modifier.testTag("result_trophy")) { Trophy(Modifier.size(look.winTrophy)) }
        CardTitle(title, win, look)
        CardModeChip(mode, level, look)
        CardScores(look, { CardScore(score, look, it) }) { column ->
            val label = stringResource(if (beatenBest != null) R.string.result_old_best_label
                else R.string.result_best_label)
            val shown = beatenBest ?: best
            val spoken = if (shown == null) stringResource(R.string.score_unavailable, label)
                else stringResource(R.string.score_description, label, shown)
            CardBest(stringResource(if (beatenBest != null) R.string.result_old_best else R.string.game_best),
                spoken, shown, trophy = beatenBest == null, look, column)
        }
        if (beatenBest != null) {
            val gained = score - beatenBest
            ResultsNote(if (beatenBest == 0) stringResource(R.string.result_first_best)
                else pluralStringResource(R.plurals.result_beat_by, gained, gained))
        }
        explanation(look)
        CardPrimaryButton(stringResource(R.string.game_retry), onRetry, look) {
            RestartIcon(Modifier.size(SnakeMathTheme.dimens.secondaryIcon), SnakeMathTheme.colors.onPrimary)
        }
        CardSecondaryButton(stringResource(R.string.game_home), onHome, look, Modifier.fillMaxWidth()) {
            HomeIcon(Modifier.size(SnakeMathTheme.dimens.secondaryIcon))
        }
    }
}

/** A sentence on the card. It wraps. */
@Composable
internal fun ResultsNote(text: String) {
    BasicText(text, style = SnakeMathTheme.typography.cardNote
        .copy(color = SnakeMathTheme.colors.cream, textAlign = TextAlign.Center))
}
