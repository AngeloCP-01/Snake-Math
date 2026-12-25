package com.acp.snakemath.feature.results

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
    coins: Int = 0, coinTotal: Int? = null, explanation: @Composable (RoundCardLook) -> Unit) {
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
        if (coins > 0 || coinTotal != null) CardCoins(coins, coinTotal, look, Modifier.droppableLast())
        explanation(look)
        CardPrimaryButton(stringResource(R.string.game_retry), onRetry, look) {
            RestartIcon(Modifier.size(SnakeMathTheme.dimens.secondaryIcon), SnakeMathTheme.colors.onPrimary)
        }
        CardSecondaryButton(stringResource(R.string.game_home), onHome, look, Modifier.fillMaxWidth()) {
            HomeIcon(Modifier.size(SnakeMathTheme.dimens.secondaryIcon))
        }
    }
}

/** The coins of this round and all the player has. A total that is not known is left out. */
@Composable
private fun CardCoins(coins: Int, total: Int?, look: RoundCardLook, modifier: Modifier) {
    val colors = SnakeMathTheme.colors
    val dims = SnakeMathTheme.dimens
    val type = SnakeMathTheme.typography
    val earned = coins.takeIf { it > 0 }
    val spoken = listOfNotNull(
        earned?.let { pluralStringResource(R.plurals.coins_this_round_spoken, it, it) },
        total?.let { pluralStringResource(R.plurals.coins_total_spoken, it, it) },
    ).let { if (it.size == 2) stringResource(R.string.result_coins_spoken, it[0], it[1]) else it.single() }
    val shape = RoundedCornerShape(dims.panelRadius)
    Row(modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = spoken }
        .testTag("result_coins").background(colors.questionCard, shape)
        .border(dims.border, colors.coinEdge, shape)
        .padding(horizontal = dims.gutter + dims.border,
            vertical = (if (look.tight) dims.smallGap else dims.coinLineEnds) + dims.border),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(dims.coinLineGap)) {
        CoinIcon(if (look.tight) dims.coinIconResultTight else dims.coinIconResult)
        BoxWithConstraints(Modifier.weight(1f)) {
            val width = maxWidth
            Column {
                if (earned != null) {
                    val amount = pluralStringResource(R.plurals.result_coins, earned, earned)
                    val style = (if (look.tight) type.cardCoinsTight else type.cardCoins).copy(color = colors.gold)
                    BasicText(amount, Modifier.lineBox(style.lineDp()),
                        style = sharedStyle(listOf(amount), style, width), maxLines = 1, softWrap = false)
                }
                if (total != null) BasicText(stringResource(R.string.result_coins_total, total),
                    style = type.cardCoinsTotal.copy(color = colors.cream))
            }
        }
    }
}

/** A sentence on the card. It wraps. */
@Composable
internal fun ResultsNote(text: String) {
    BasicText(text, style = SnakeMathTheme.typography.cardNote
        .copy(color = SnakeMathTheme.colors.cream, textAlign = TextAlign.Center))
}
