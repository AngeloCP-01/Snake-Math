package com.acp.snakemath.feature.difficulty

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.acp.snakemath.R
import com.acp.snakemath.core.model.MdasDifficulty
import com.acp.snakemath.core.ui.components.EntryPrimaryButton
import com.acp.snakemath.core.ui.components.ForestBackground
import com.acp.snakemath.core.ui.components.ScreenHeader
import com.acp.snakemath.core.ui.components.fixedSize
import com.acp.snakemath.core.ui.components.text
import com.acp.snakemath.core.ui.drawing.rememberPreparedSnakeHead
import com.acp.snakemath.core.ui.theme.SnakeMathTheme

/**
 * Three level cards and PLAY. The names and PLAY always fit. When space is short the snakes go first,
 * then the example questions.
 */
@Composable
fun DifficultyScreen(state: DifficultyUiState, onDifficultySelected: (MdasDifficulty) -> Unit,
    onPlay: () -> Unit, onBackToModes: () -> Unit, modifier: Modifier = Modifier) {
    val dims = SnakeMathTheme.dimens
    // Prepared once for all three snakes.
    val head = rememberPreparedSnakeHead()
    ForestBackground {
        BoxWithConstraints(modifier.fillMaxSize().safeDrawingPadding()) {
            val wide = maxWidth >= dims.modeWideBreakpoint
            val tight = !wide && maxHeight < dims.modeTightHeight
            Column(Modifier.fillMaxSize().padding(horizontal = dims.gutter, vertical = if (tight) 12.dp else dims.gutter),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(if (tight) 8.dp else 12.dp)) {
                ScreenHeader(stringResource(R.string.choose_level), stringResource(R.string.back_modes), onBackToModes)
                val cardGap = if (wide) dims.gap else if (tight) 8.dp else 12.dp
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                    val count = Level.entries.size
                    val fit = levelFit(wide, tight,
                        width = if (wide) (maxWidth - cardGap * (count - 1)) / count else maxWidth,
                        height = if (wide) maxHeight else (maxHeight - cardGap * (count - 1)) / count)
                    val card: @Composable (Level, Modifier) -> Unit = { level, cardModifier ->
                        LevelCard(level, level.difficulty == state.selectedDifficulty,
                            { onDifficultySelected(level.difficulty) }, fit, head, cardModifier)
                    }
                    if (wide) {
                        Row(Modifier.fillMaxSize().selectableGroup(),
                            horizontalArrangement = Arrangement.spacedBy(cardGap)) {
                            Level.entries.forEach { card(it, Modifier.weight(1f).fillMaxHeight()) }
                        }
                    } else {
                        Column(Modifier.fillMaxSize().selectableGroup(),
                            verticalArrangement = Arrangement.spacedBy(cardGap)) {
                            Level.entries.forEach { card(it, Modifier.weight(1f).fillMaxWidth()) }
                        }
                    }
                }
                EntryPrimaryButton(stringResource(R.string.play), onPlay,
                    (if (wide) Modifier.width(dims.levelPlayWidthWide) else Modifier.fillMaxWidth())
                        .height(if (tight) dims.entryPrimaryHeight else dims.levelPlayHeight),
                    playIcon = true, labelStyle = SnakeMathTheme.typography.levelPlay)
            }
        }
    }
}

/** What a card of this [width] and [height] can show. All three cards are alike, so it is decided once. */
@Composable
private fun levelFit(wide: Boolean, tight: Boolean, width: Dp, height: Dp): LevelFit {
    val dims = SnakeMathTheme.dimens
    val look = levelLook(wide, tight)
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val summaries = Level.entries.map { stringResource(it.summary) }
    val questions = Level.entries.map { stringResource(R.string.math_prompt, it.example.text()) }
    val askStyle = look.ask.fixedSize()

    val inner = width - look.padSides * 2
    val summaryWidth = if (wide) inner else inner - (look.sign + dims.levelSignGap) * 4
    with(density) {
        fun line(style: TextStyle) = style.lineHeight.toDp()
        val summaryHeight = summaries.maxOf {
            measurer.measure(it, look.summary,
                constraints = Constraints(maxWidth = summaryWidth.roundToPx().coerceAtLeast(0))).size.height
        }.toDp()
        val top = maxOf(look.dot, line(look.name), line(SnakeMathTheme.typography.levelAges) +
            (look.agesPadEnds + dims.border) * 2)
        val signs = if (wide) summaryHeight + look.signGap + look.sign else maxOf(look.sign, summaryHeight)
        // What is left for the example box.
        val room = height - look.padEnds * 2 - top - signs - look.gap * 2
        val example = room >= line(askStyle) + dims.border * 2 + 4.dp

        val boxWidth = inner - dims.border * 2
        val questionWidth = questions.maxOf { measurer.measure(it, askStyle, softWrap = false).size.width }.toDp()
        val snake = example && if (wide) room >= dims.levelSnakeMinWide else {
            // The longest snake must end before the question starts.
            val cell = minOf(boxWidth / LEVEL_VIEW_WIDTH, (room - dims.border * 2) / LEVEL_VIEW_HEIGHT)
            room >= dims.modePictureMin &&
                cell * LEVEL_LONGEST_SNAKE <= boxWidth - dims.gutter - questionWidth
        }
        // Without the example, large text may still need more than one line for the short text.
        val shortSummary = example || height - look.padEnds * 2 - top - signs - look.gap >= 0.dp
        val summaryLine = if (shortSummary) null
            else (height - look.padEnds * 2 - top - look.gap).coerceIn(0.dp, line(look.summary))
        return LevelFit(look, example, snake, summaryHeight, summaryLine)
    }
}

@Preview(name = "Levels phone", widthDp = 390, heightDp = 844)
@Preview(name = "Levels small phone", widthDp = 320, heightDp = 568)
@Preview(name = "Levels compact maximum text", widthDp = 320, heightDp = 568, fontScale = 2f)
@Preview(name = "Levels tablet", widthDp = 1024, heightDp = 768)
@Composable
private fun DifficultyPreview() {
    SnakeMathTheme { DifficultyScreen(DifficultyUiState(MdasDifficulty.EASY), {}, {}, {}) }
}
