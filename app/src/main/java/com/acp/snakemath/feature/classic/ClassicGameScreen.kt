package com.acp.snakemath.feature.classic

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.acp.snakemath.R
import com.acp.snakemath.core.game.ClassicEngine
import com.acp.snakemath.core.model.ClassicConfig
import com.acp.snakemath.core.ui.components.CoinPill
import com.acp.snakemath.core.ui.components.BackdropLayout
import com.acp.snakemath.core.ui.components.BoardBackground
import com.acp.snakemath.core.ui.components.lineDp
import com.acp.snakemath.core.ui.components.sharedStyle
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
                val details = maxHeight > dims.gameDetailsMinHeight && LocalDensity.current.fontScale < 1.5f
                val showLogo = maxWidth >= dims.gameLogoMinWidth && LocalDensity.current.fontScale < 1.4f
                if (rail) {
                    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(dims.gap)) {
                        Column(Modifier.width(dims.gameRailWidth).fillMaxHeight(),
                            verticalArrangement = Arrangement.spacedBy(dims.gap), horizontalAlignment = Alignment.CenterHorizontally) {
                            BasicText(stringResource(R.string.logo_snake) + "\n" + stringResource(R.string.logo_math),
                                style = SnakeMathTheme.typography.gameLogo.copy(color = SnakeMathTheme.colors.lime,
                                    textAlign = TextAlign.Center))
                            GameHeader(state.classic.score, state.best, false, onPause)
                            Spacer(Modifier.weight(1f))
                            GameInstructions(true, state.classic.coins, stacked = true, backdrop.railPart)
                            Spacer(Modifier.weight(1f))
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
                        GameHeader(state.classic.score, state.best, showLogo, onPause)
                        GameInstructions(details, state.classic.coins, stacked = false)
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
    val ambient = remember(crickets) { ClassicAmbientBoard(crickets.map(::ClassicCricketHop)) }
    val dims = SnakeMathTheme.dimens
    val coin = state.boardCoin.let { remember(it) { it } }
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val margin = (dims.boardFrame + dims.boardClearance) * 2
        val cell = minOf((maxWidth - margin) / classic.config.board.columns,
            (maxHeight - margin) / classic.config.board.rows).coerceAtLeast(0.dp)
        GameBoard(pose, apples, fraction,
            Modifier.size(cell * classic.config.board.columns + margin, cell * classic.config.board.rows + margin)
                .then(boardPart)
                .testTag("classic_board")
                .boardSwipeInput(state.sessionId, enabled, dims.gameSwipeThreshold, onTurn),
            classicRunning = state.foregroundEligible && state.phase == GamePhase.RUNNING,
            ambient = ambient, coin = coin, skin = state.skin, theme = state.boardTheme)
    }
}

/** The mode's name with this round's coins, side by side or, in the narrow rail, [stacked]. */
@Composable
private fun GameInstructions(details: Boolean, coins: Int, stacked: Boolean, modifier: Modifier = Modifier) {
    val colors = SnakeMathTheme.colors
    val dims = SnakeMathTheme.dimens
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally,verticalArrangement = Arrangement.spacedBy(dims.smallGap)) {
        val label = SnakeMathTheme.typography.label
        // Both pills are as high as the name alone was, so the board keeps its size.
        val height = label.lineDp() + dims.smallGap * 2
        // With large text the name gives up width to the coins and shrinks instead of breaking.
        val mode: @Composable (Modifier) -> Unit = { modifier ->
            val name = stringResource(R.string.classic_mode)
            BoxWithConstraints(modifier) {
                BasicText(name, Modifier.background(colors.panel,CircleShape)
                    .border(dims.border,colors.border,CircleShape)
                    .padding(horizontal = dims.gutter,vertical = dims.smallGap),
                    style = sharedStyle(listOf(name), label.copy(color = colors.lime,textAlign = TextAlign.Center),
                        maxWidth - dims.gutter * 2), maxLines = 1, softWrap = false)
            }
        }
        val pill: @Composable () -> Unit = {
            CoinPill(stringResource(R.string.coins_added, coins),
                pluralStringResource(R.plurals.coins_this_round_spoken, coins, coins), dims.coinIconGame, height)
        }
        if (stacked) {
            mode(Modifier)
            pill()
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(dims.smallGap),
                verticalAlignment = Alignment.CenterVertically) {
                mode(Modifier.weight(1f, fill = false))
                pill()
            }
        }
        if (details) {
            BasicText(stringResource(R.string.game_collect_hint),style = SnakeMathTheme.typography.title.copy(color = colors.cream,textAlign = TextAlign.Center))
        }
        val helpStyle = if (details) SnakeMathTheme.typography.body else SnakeMathTheme.typography.gameHelp
        BasicText(stringResource(R.string.classic_mode_copy),style = helpStyle.copy(color = colors.cream,textAlign = TextAlign.Center))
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
