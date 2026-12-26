package com.acp.snakemath.feature.classic

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.acp.snakemath.R
import com.acp.snakemath.core.game.ClassicEngine
import com.acp.snakemath.core.model.ClassicConfig
import com.acp.snakemath.core.ui.components.BackdropLayout
import com.acp.snakemath.core.ui.components.BoardBackground
import com.acp.snakemath.core.ui.drawing.*
import com.acp.snakemath.core.ui.theme.BoardColorTheme
import com.acp.snakemath.core.ui.theme.SnakeMathTheme
import com.acp.snakemath.feature.game.*
import com.acp.snakemath.feature.results.ClassicResultsOverlay
import androidx.compose.ui.Modifier
import com.acp.snakemath.core.model.Direction
import com.acp.snakemath.feature.game.GameUiState

@Composable
fun ClassicGameScreen(state: GameUiState, fraction: () -> Float, onTurn: (Direction) -> Unit,
    onPause: () -> Unit, onResume: () -> Unit, onRestart: () -> Unit, onHome: () -> Unit,
    modifier: Modifier = Modifier, audio: PauseAudio = PauseAudio()) {
    // The screen and its cards take the colours and the scenery of the board in use.
    BoardColorTheme(state.boardTheme) {
        ClassicGame(state, fraction, onTurn, onPause, onResume, onRestart, onHome, modifier, audio)
    }
}

@Composable
private fun ClassicGame(state: GameUiState, fraction: () -> Float, onTurn: (Direction) -> Unit,
    onPause: () -> Unit, onResume: () -> Unit, onRestart: () -> Unit, onHome: () -> Unit,
    modifier: Modifier, audio: PauseAudio) {
    val blocked = state.phase in listOf(GamePhase.PAUSED, GamePhase.GAME_OVER, GamePhase.COMPLETED)
    val dims = SnakeMathTheme.dimens
    val backdrop = remember { BackdropLayout() }
    BoardBackground(state.boardTheme, backdrop, listOf(stringResource(R.string.game_ready_hint))) {
        Box(modifier.fillMaxSize()) {
            BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding().padding(dims.gutter)
                .then(if (blocked) Modifier.clearAndSetSemantics {} else Modifier)) {
                val rail = maxWidth >= dims.gameRailBreakpoint && maxWidth > maxHeight
                val showLogo = maxWidth >= dims.gameLogoMinWidth && LocalDensity.current.fontScale < 1.4f
                if (rail) {
                    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(dims.gap)) {
                        // The rail is too narrow for three values beside Pause, which goes under them.
                        Column(Modifier.width(dims.gameRailWidth).then(backdrop.railPart),
                            verticalArrangement = Arrangement.spacedBy(dims.gap), horizontalAlignment = Alignment.CenterHorizontally) {
                            BasicText(stringResource(R.string.logo_snake) + "\n" + stringResource(R.string.logo_math),
                                style = SnakeMathTheme.typography.gameLogo.copy(color = SnakeMathTheme.colors.lime,
                                    textAlign = TextAlign.Center))
                            ScorePanel(state.classic.score, state.best, Modifier.fillMaxWidth(), state.classic.coins)
                            PauseButton(onPause)
                        }
                        Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                            ClassicBoard(state, fraction, !blocked, onTurn, Modifier.weight(1f).fillMaxWidth(),
                                backdrop.boardPart)
                            ReadyHint(state.phase, backdrop.hintPart)
                        }
                    }
                } else {
                    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(dims.smallGap)) {
                        GameHeader(state.classic.score, state.best, showLogo, onPause, state.classic.coins)
                        ClassicBoard(state, fraction, !blocked, onTurn, Modifier.weight(1f).fillMaxWidth(),
                            backdrop.boardPart)
                        ReadyHint(state.phase, backdrop.hintPart)
                    }
                }
            }
            if (blocked) GameOverlayHost(state.sessionId) {
                if (state.phase == GamePhase.PAUSED) PauseOverlay(state.round, state.best, audio, onResume,
                    onRestart, onHome, skin = state.skin, theme = state.boardTheme)
                else ClassicResultsOverlay(state.classic.score, state.best, state.beatenBest,
                    state.phase == GamePhase.COMPLETED, onRestart, onHome, coins = state.classic.coins,
                    coinTotal = state.coinTotal, skin = state.skin, theme = state.boardTheme)
            }
        }
    }
}

@Composable
private fun ClassicBoard(state: GameUiState, fraction: () -> Float, enabled: Boolean,
    onTurn: (Direction) -> Unit, modifier: Modifier, boardPart: Modifier) {
    val classic = state.classic
    // Queue-only publications retain these cache inputs and never rebuild the route artwork.
    val pose = remember(classic.direction, classic.plannedMove, state.history, state.firstInterval) {
        ClassicRenderAdapter.pose(classic, state.history, state.firstInterval)
    }
    val apples = remember(classic.apple) { classic.apple?.let { listOf(RenderApple(it)) } ?: emptyList() }
    val crickets = classic.cricketGroup?.crickets.orEmpty()
    val ordinal = if (crickets.isEmpty()) 0L else state.history.headOrdinal
    val ambient = remember(crickets, ordinal) { ClassicAmbientBoard(crickets.map { ClassicCricketHop(it, ordinal) }) }
    val dims = SnakeMathTheme.dimens
    val coin = state.boardCoin.let { remember(it) { it } }
    // The phone's board, the upright one, has all but no ring of ground between the cells and the frame:
    // that brings the cells out to the frame, which stands a gutter from the screen's edges.
    val upright = classic.config.board.rows > classic.config.board.columns
    val clearance = if (upright) dims.classicPhoneClearance else dims.boardClearance
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val margin = (dims.boardFrame + clearance) * 2
        val cell = minOf((maxWidth - margin) / classic.config.board.columns,
            (maxHeight - margin) / classic.config.board.rows).coerceAtLeast(0.dp)
        GameBoard(pose, apples, fraction,
            Modifier.size(cell * classic.config.board.columns + margin, cell * classic.config.board.rows + margin)
                .then(boardPart)
                .testTag("classic_board")
                .then(if (enabled) Modifier.systemGestureExclusion() else Modifier)
                .boardSwipeInput(state.sessionId, enabled, dims.gameSwipeThreshold, onTurn),
            classicRunning = state.foregroundEligible && state.phase == GamePhase.RUNNING,
            ambient = ambient, coin = coin, skin = state.skin, theme = state.boardTheme, clearance = clearance)
    }
}

@Composable
private fun ReadyHint(phase: GamePhase, modifier: Modifier) {
    // Retain identical footer allocation so a held contact keeps its board-local origin.
    BasicText(stringResource(R.string.game_ready_hint),
        modifier = modifier.then(if (phase == GamePhase.READY) Modifier
            else Modifier.alpha(0f).clearAndSetSemantics {}),
        style = SnakeMathTheme.typography.label.copy(color = SnakeMathTheme.colors.cream,textAlign = TextAlign.Center))
}

@Preview(name = "Classic ready",widthDp = 390,heightDp = 844)
@Composable
private fun ClassicReadyPreview() {
    val classic = remember { ClassicEngine.create(ClassicConfig.phone()) { 0 } }
    val history = remember { RenderHistoryReducer.reset(1,classic.config.board,classic.snake) }
    SnakeMathTheme { ClassicGameScreen(GameUiState(1,classic,GamePhase.READY,history,true,
        GameInterval(240,0,null),true),{ 0f },{},{},{},{},{}) }
}
