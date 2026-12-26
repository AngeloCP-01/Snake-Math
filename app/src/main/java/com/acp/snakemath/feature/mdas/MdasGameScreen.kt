package com.acp.snakemath.feature.mdas

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.acp.snakemath.R
import com.acp.snakemath.core.model.AnsweredQuestion
import com.acp.snakemath.core.model.Direction
import com.acp.snakemath.core.ui.components.BackdropLayout
import com.acp.snakemath.core.ui.components.BoardBackground
import com.acp.snakemath.core.ui.components.LivesPill
import com.acp.snakemath.core.ui.components.QuestionCard
import com.acp.snakemath.core.ui.components.ShortScreenLayout
import com.acp.snakemath.core.ui.components.fruitOf
import com.acp.snakemath.core.ui.components.lineBox
import com.acp.snakemath.core.ui.components.spoken
import com.acp.snakemath.core.ui.components.text
import com.acp.snakemath.core.ui.drawing.GameBoard
import com.acp.snakemath.core.ui.drawing.RenderApple
import com.acp.snakemath.core.ui.drawing.SnakeRenderPose
import com.acp.snakemath.core.ui.theme.BoardColorTheme
import com.acp.snakemath.core.ui.theme.GameDrawingTokens
import com.acp.snakemath.core.ui.theme.SnakeMathTheme
import com.acp.snakemath.feature.game.GameHeader
import com.acp.snakemath.feature.game.GameOverlayHost
import com.acp.snakemath.feature.game.GamePhase
import com.acp.snakemath.feature.game.PauseAudio
import com.acp.snakemath.feature.game.GameUiState
import com.acp.snakemath.feature.game.PauseOverlay
import com.acp.snakemath.feature.game.boardSwipeInput
import com.acp.snakemath.feature.results.MdasResultsOverlay

@Composable
fun MdasGameScreen(state: GameUiState, fraction: () -> Float, onTurn: (Direction) -> Unit,
    onPause: () -> Unit, onResume: () -> Unit, onRestart: () -> Unit, onHome: () -> Unit,
    modifier: Modifier = Modifier, audio: PauseAudio = PauseAudio()) {
    // The screen and its cards take the colours and the scenery of the board in use.
    BoardColorTheme(state.boardTheme) {
        MdasGame(state, fraction, onTurn, onPause, onResume, onRestart, onHome, modifier, audio)
    }
}

@Composable
private fun MdasGame(state: GameUiState, fraction: () -> Float, onTurn: (Direction) -> Unit,
    onPause: () -> Unit, onResume: () -> Unit, onRestart: () -> Unit, onHome: () -> Unit,
    modifier: Modifier, audio: PauseAudio) {
    val mdas = state.mdas
    val blocked = state.phase == GamePhase.PAUSED || state.phase == GamePhase.GAME_OVER
    val acceptsSwipes = state.phase == GamePhase.READY || state.phase == GamePhase.RUNNING
    val dims = SnakeMathTheme.dimens
    val backdrop = remember { BackdropLayout() }
    // The widest lines of each kind that can stand under the board.
    val longest = stringResource(R.string.math_solved, "19 + 81 ÷ 9", 28)
    val hints = listOf(stringResource(R.string.game_ready_hint), stringResource(R.string.mdas_correct, longest),
        stringResource(R.string.mdas_wrong, longest))
    BoardBackground(state.boardTheme, backdrop, hints) {
        Box(modifier.fillMaxSize()) {
            ShortScreenLayout(Modifier.fillMaxSize()
                .then(if (blocked) Modifier.clearAndSetSemantics {} else Modifier), dims.gutter) {
                val fontScale = LocalDensity.current.fontScale
                val rail = maxWidth >= dims.gameRailBreakpoint && maxWidth > maxHeight
                val compact = !rail && !(maxHeight > dims.gameDetailsMinHeight && fontScale < 1.3f)
                val showLogo = maxWidth >= dims.gameLogoMinWidth && fontScale < 1.4f
                val header: @Composable (Boolean) -> Unit = { logo ->
                    GameHeader(mdas.score, state.best, logo, onPause)
                }
                val question: @Composable (Modifier) -> Unit = { part ->
                    val lives = mdas.lives
                    val total = mdas.config.startingLives
                    QuestionCard(mdas.question, mdas.questionNumber, compact, part) {
                        if (compact) LivesPill(lives, total, compact = true) else FindTheAnswer()
                    }
                }
                val play: @Composable ColumnScope.() -> Unit = {
                    MdasBoard(state, fraction, acceptsSwipes, onTurn, Modifier.weight(1f).fillMaxWidth(),
                        backdrop.boardPart)
                }
                if (rail) {
                    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(dims.gap)) {
                        Column(Modifier.width(dims.mdasRailWidth).fillMaxHeight(),
                            verticalArrangement = Arrangement.spacedBy(dims.smallGap),
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            BasicText(stringResource(R.string.logo_snake) + "\n" + stringResource(R.string.logo_math),
                                style = SnakeMathTheme.typography.gameLogo.copy(color = SnakeMathTheme.colors.lime,
                                    textAlign = TextAlign.Center))
                            header(false)
                            ModeChip()
                            LivesPill(mdas.lives, mdas.config.startingLives, compact = false)
                            question(backdrop.railPart)
                        }
                        Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                            play()
                            MessageLine(mdas.lastAnswer, mdas.lives, state.phase, backdrop.hintPart)
                        }
                    }
                } else if (compact) {
                    // Narrow gaps: a 360 × 568 dp screen has no height to spare for 18 dp cells.
                    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                        header(false)
                        Spacer(Modifier.height(dims.mdasCompactGap))
                        question(Modifier)
                        Spacer(Modifier.height(dims.mdasCompactGap))
                        play()
                        MessageLine(mdas.lastAnswer, mdas.lives, state.phase, backdrop.hintPart)
                    }
                } else {
                    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(dims.smallGap)) {
                        header(showLogo)
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(dims.smallGap, Alignment.CenterHorizontally)) {
                            ModeChip(Modifier.weight(1f, fill = false))
                            LivesPill(mdas.lives, mdas.config.startingLives, compact = false)
                        }
                        question(Modifier)
                        play()
                        MessageLine(mdas.lastAnswer, mdas.lives, state.phase, backdrop.hintPart)
                    }
                }
            }
            if (blocked) GameOverlayHost(state.sessionId) {
                if (state.phase == GamePhase.PAUSED) PauseOverlay(state.round, state.best, audio, onResume,
                    onRestart, onHome, skin = state.skin, theme = state.boardTheme)
                else MdasResultsOverlay(mdas.score, state.best, state.beatenBest, mdas.config.difficulty,
                    mdas.lastAnswer, onRestart, onHome, coins = mdas.coins, coinTotal = state.coinTotal)
            }
        }
    }
}

@Composable
private fun MdasBoard(state: GameUiState, fraction: () -> Float, enabled: Boolean,
    onTurn: (Direction) -> Unit, modifier: Modifier, boardPart: Modifier) {
    val mdas = state.mdas
    // Queue-only publications retain these cache inputs and never rebuild the route artwork.
    val pose = remember(mdas.direction, mdas.plannedMove, state.history, state.firstInterval) {
        SnakeRenderPose(state.history, mdas.direction, mdas.plannedMove, state.firstInterval)
    }
    val apples = remember(mdas.question, mdas.answers) {
        mdas.answers.map {
            RenderApple(it.cell, mdas.question.fruitOf(it.value), GameDrawingTokens.ANSWER_FRUIT_SCALE)
        }
    }
    val description = stringResource(R.string.mdas_board_description)
    val board = mdas.config.board
    val dims = SnakeMathTheme.dimens
    val coin = state.boardCoin.let { remember(it) { it } }
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val margin = (dims.boardFrame + dims.boardClearance) * 2
        val cell = minOf((maxWidth - margin) / board.columns, (maxHeight - margin) / board.rows).coerceAtLeast(0.dp)
        GameBoard(pose, apples, fraction,
            Modifier.size(cell * board.columns + margin, cell * board.rows + margin)
                .then(boardPart)
                .testTag("mdas_board")
                .then(if (enabled) Modifier.systemGestureExclusion() else Modifier)
                .boardSwipeInput(state.sessionId, enabled, dims.gameSwipeThreshold, onTurn),
            classicRunning = state.foregroundEligible && state.phase == GamePhase.RUNNING,
            description = description, coin = coin, skin = state.skin, theme = state.boardTheme)
    }
}

/** "MATH FRUITS" as a chip, with the second word in lime. It shrinks on narrow phones. */
@Composable
private fun ModeChip(modifier: Modifier = Modifier) {
    val colors = SnakeMathTheme.colors
    val dims = SnakeMathTheme.dimens
    val type = SnakeMathTheme.typography
    val name = stringResource(R.string.mdas_mode)
    Box(modifier.height(dims.modeChipHeight).background(colors.panel, CircleShape)
        .border(dims.border, colors.border, CircleShape).padding(horizontal = dims.modeChipPadding),
        contentAlignment = Alignment.Center) {
        BasicText(buildAnnotatedString {
            append(name.substringBefore(' '))
            append(' ')
            withStyle(SpanStyle(color = colors.lime)) { append(name.substringAfter(' ')) }
        }, style = type.title.copy(color = colors.cream), maxLines = 1, softWrap = false,
            autoSize = TextAutoSize.StepBased(10.sp, type.title.fontSize, 1.sp))
    }
}

@Composable
private fun FindTheAnswer() {
    val type = SnakeMathTheme.typography
    val height = with(LocalDensity.current) { type.title.lineHeight.toDp() }
    BasicText(stringResource(R.string.mdas_find_answer), Modifier.semantics {}.lineBox(height),
        style = type.title.copy(color = SnakeMathTheme.colors.cream, textAlign = TextAlign.Center),
        maxLines = 1, softWrap = false, autoSize = TextAutoSize.StepBased(10.sp, type.title.fontSize, 1.sp))
}

/** The last solved question, else the swipe hint. It keeps its height in every state. */
@Composable
private fun MessageLine(last: AnsweredQuestion?, lives: Int, phase: GamePhase, modifier: Modifier) {
    val colors = SnakeMathTheme.colors
    var color = colors.cream
    var spoken: String? = null
    val message = if (last != null) {
        val question = last.question
        val solved = stringResource(R.string.math_solved, question.expression.text(), question.answer)
        val solvedSpoken = stringResource(R.string.math_solved_spoken, question.expression.spoken(), question.answer)
        if (last.isCorrect) {
            color = colors.gold
            spoken = stringResource(R.string.mdas_correct_spoken, solvedSpoken)
            stringResource(R.string.mdas_correct, solved)
        } else {
            val livesLeft = pluralStringResource(R.plurals.mdas_lives_left_spoken, lives, lives)
            spoken = stringResource(R.string.mdas_wrong_spoken, solvedSpoken, livesLeft)
            stringResource(R.string.mdas_wrong, solved)
        }
    } else if (phase == GamePhase.READY) stringResource(R.string.game_ready_hint) else ""
    val lines = if (LocalDensity.current.fontScale < 1.4f) 1 else 2
    val style = SnakeMathTheme.typography.label
    val height = with(LocalDensity.current) { style.lineHeight.toDp() } * lines
    BasicText(message, modifier.testTag("mdas_message").semantics {
        liveRegion = LiveRegionMode.Polite
        spoken?.let { contentDescription = it }
    }.lineBox(height), style = style.copy(color = color, textAlign = TextAlign.Center),
        minLines = lines, maxLines = lines)
}
