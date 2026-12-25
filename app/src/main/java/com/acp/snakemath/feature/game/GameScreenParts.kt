package com.acp.snakemath.feature.game

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.modifiers.TextAutoSizeLayoutScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.acp.snakemath.R
import com.acp.snakemath.core.ui.components.CoinIcon
import com.acp.snakemath.core.ui.components.SecondaryCircleButton
import com.acp.snakemath.core.ui.components.fittingScale
import com.acp.snakemath.core.ui.components.scaled
import com.acp.snakemath.core.ui.theme.SnakeMathTheme

/** Stays on one line and shrinks if it must, so that a growing score never moves the board. */
@Composable
private fun ScoreText(text: String) {
    val style = SnakeMathTheme.typography.gameScore
    BasicText(text, style = style.copy(color = SnakeMathTheme.colors.gold), maxLines = 1, softWrap = false,
        autoSize = remember(style) { FullSizeFirst(style.fontSize) })
}

/** StepBased alone can stop one step short of the full size, and it always searches. */
private data class FullSizeFirst(val full: TextUnit) : TextAutoSize {
    private val smaller = TextAutoSize.StepBased(12.sp, full, 1.sp)

    override fun TextAutoSizeLayoutScope.getFontSize(constraints: Constraints, text: AnnotatedString): TextUnit =
        if (!performLayout(constraints, text, full).hasVisualOverflow) full
        else with(smaller) { getFontSize(constraints, text) }
}

/** Logo, score, best and Pause, as both game screens show them. Classic also shows this round's [coins]. */
@Composable
internal fun GameHeader(score: Int, best: Int?, logo: Boolean, onPause: () -> Unit, coins: Int? = null) {
    val dims = SnakeMathTheme.dimens
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(dims.smallGap)) {
        if (logo) BasicText(stringResource(R.string.logo_snake) + "\n" + stringResource(R.string.logo_math),
            style = SnakeMathTheme.typography.gameLogo.copy(color = SnakeMathTheme.colors.lime))
        ScorePanel(score, best, Modifier.weight(1f), coins)
        PauseButton(onPause)
    }
}

/**
 * Score and best, with this round's [coins] before them where given. The three then have columns of fixed
 * width and lines of fixed height, so that nothing moves or is cut off as the numbers grow.
 */
@Composable
internal fun ScorePanel(score: Int, best: Int?, modifier: Modifier = Modifier, coins: Int? = null) {
    val colors = SnakeMathTheme.colors
    val dims = SnakeMathTheme.dimens
    Row(modifier.heightIn(min = dims.gameHudHeight)
        .background(colors.panel,RoundedCornerShape(dims.panelRadius))
        .border(dims.border,colors.border,RoundedCornerShape(dims.panelRadius)).padding(dims.smallGap),
        // Columns of fixed width keep a gap between them, so that long numbers do not read as one.
        horizontalArrangement = if (coins != null) Arrangement.spacedBy(dims.smallGap) else Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically) {
        val fitted = coins != null
        val share = if (fitted) Modifier.weight(1f) else Modifier
        val valueStyle = SnakeMathTheme.typography.gameScore.copy(color = colors.gold)
        if (coins != null) {
            val spoken = pluralStringResource(R.plurals.coins_this_round_spoken, coins, coins)
            Column(Modifier.weight(COINS_SHARE).semantics(mergeDescendants = true) { contentDescription = spoken },
                horizontalAlignment = Alignment.CenterHorizontally) {
                HeaderLabel(stringResource(R.string.game_coins), fitted)
                FullLine(valueStyle) {
                    Row(verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(dims.coinScoreGap)) {
                        CoinIcon(dims.coinIconGame)
                        FittedText(stringResource(R.string.coins_added, coins), valueStyle)
                    }
                }
            }
        }
        Column(share, horizontalAlignment = Alignment.CenterHorizontally) {
            HeaderLabel(stringResource(R.string.current_score), fitted)
            HeaderValue(score.toString(), fitted)
        }
        val label = stringResource(R.string.game_best_label)
        val bestDescription = if (best == null) stringResource(R.string.score_unavailable, label)
            else stringResource(R.string.score_description, label, best)
        Column(share.clearAndSetSemantics { contentDescription = bestDescription },horizontalAlignment = Alignment.CenterHorizontally) {
            HeaderLabel(stringResource(R.string.game_best), fitted)
            HeaderValue(best?.toString() ?: stringResource(R.string.unavailable_value), fitted)
        }
    }
}

/** The coin beside its number needs more room than a number alone. */
private const val COINS_SHARE = 1.25f

/** A [fitted] label shrinks to its column. */
@Composable
private fun HeaderLabel(text: String, fitted: Boolean) {
    val style = SnakeMathTheme.typography.gameLabel.copy(color = SnakeMathTheme.colors.cream)
    if (fitted) FullLine(style) { FittedText(text, style) }
    else BasicText(text, style = style)
}

/** A [fitted] value shrinks to its column and keeps its line's height. */
@Composable
private fun HeaderValue(text: String, fitted: Boolean) {
    val style = SnakeMathTheme.typography.gameScore.copy(color = SnakeMathTheme.colors.gold)
    if (fitted) FullLine(style) { FittedText(text, style) }
    else ScoreText(text)
}

/** One line at its full size, or as large as there is room for. Its style says the size in use. */
@Composable
private fun FittedText(text: String, style: TextStyle) {
    val measurer = rememberTextMeasurer()
    BoxWithConstraints {
        val room = constraints.maxWidth
        val fitted = remember(measurer, text, style, room) {
            style.scaled(fittingScale(room) { scale ->
                measurer.measure(text, style.scaled(scale), softWrap = false, maxLines = 1).size.width
            })
        }
        BasicText(text, style = fitted, maxLines = 1, softWrap = false)
    }
}

/** As high as one line of [style] at its full size, whatever the text in it shrinks to. */
@Composable
private fun FullLine(style: TextStyle, content: @Composable () -> Unit) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    // Measured: the display font stands higher than the line height its style names.
    val height = remember(measurer, style, density) {
        with(density) { measurer.measure("0", style).size.height.toDp() }
    }
    Box(Modifier.height(height), contentAlignment = Alignment.Center) { content() }
}

@Composable
internal fun PauseButton(onPause: () -> Unit) {
    val colors = SnakeMathTheme.colors
    val dims = SnakeMathTheme.dimens
    val description = stringResource(R.string.game_pause)
    SecondaryCircleButton(description, onPause, Modifier.size(dims.touchMin)) {
        Canvas(Modifier.size(dims.gamePauseGlyph)) {
            drawRect(colors.cream,Offset(size.width * .22f,size.height * .2f),Size(size.width * .18f,size.height * .6f))
            drawRect(colors.cream,Offset(size.width * .6f,size.height * .2f),Size(size.width * .18f,size.height * .6f))
        }
    }
}

/** The scrim over a stopped round. It swallows outside touches and centers its card. */
@Composable
internal fun GameOverlayHost(sessionId: Long, scrim: Color = SnakeMathTheme.colors.resultScrim,
    content: @Composable () -> Unit) {
    val dims = SnakeMathTheme.dimens
    Box(Modifier.fillMaxSize(),contentAlignment = Alignment.Center) {
        // A sibling catches outside touches without competing with the card's scroll detector.
        Box(Modifier.matchParentSize().background(scrim)
            .pointerInput(sessionId) {
                awaitEachGesture {
                    awaitFirstDown().consume()
                    do { val event = awaitPointerEvent(); event.changes.forEach { it.consume() } }
                    while (event.changes.any { it.pressed })
                }
            })
        Box(Modifier.fillMaxSize().safeDrawingPadding().padding(dims.gutter),contentAlignment = Alignment.Center) {
            content()
        }
    }
}
