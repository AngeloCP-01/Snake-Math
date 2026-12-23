package com.acp.snakemath.feature.classic

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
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
import com.acp.snakemath.core.ui.components.ForestBackground
import com.acp.snakemath.core.ui.drawing.*
import com.acp.snakemath.core.ui.theme.SnakeMathTheme
import com.acp.snakemath.feature.game.*
import com.acp.snakemath.feature.results.ClassicResultsOverlay
import androidx.compose.ui.Modifier
import com.acp.snakemath.core.model.Direction
import com.acp.snakemath.feature.game.GameUiState

@Composable
fun ClassicGameScreen(state: GameUiState, fraction: () -> Float, onTurn: (Direction) -> Unit,
    onPause: () -> Unit, onResume: () -> Unit, onRestart: () -> Unit, onHome: () -> Unit,
    modifier: Modifier = Modifier) {
    val blocked = state.phase in listOf(GamePhase.PAUSED, GamePhase.GAME_OVER, GamePhase.COMPLETED)
    val dims = SnakeMathTheme.dimens
    ForestBackground {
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
                            GameInstructions(true)
                            Spacer(Modifier.weight(1f))
                        }
                        Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                            ClassicBoard(state, fraction, !blocked, onTurn, Modifier.weight(1f).fillMaxWidth())
                            ReadyHint(state.phase)
                        }
                    }
                } else {
                    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(dims.smallGap)) {
                        GameHeader(state.classic.score, state.best, showLogo, onPause)
                        GameInstructions(details)
                        ClassicBoard(state, fraction, !blocked, onTurn, Modifier.weight(1f).fillMaxWidth())
                        ReadyHint(state.phase)
                    }
                }
            }
            if (blocked) {
                Box(Modifier.fillMaxSize(),contentAlignment = Alignment.Center) {
                    // A sibling catches outside touches without competing with the card's scroll detector.
                    Box(Modifier.matchParentSize().background(SnakeMathTheme.colors.gameScrim)
                    .pointerInput(state.sessionId) {
                        awaitEachGesture {
                            awaitFirstDown().consume()
                            do { val event = awaitPointerEvent(); event.changes.forEach { it.consume() } }
                            while (event.changes.any { it.pressed })
                        }
                    })
                    Box(Modifier.fillMaxSize().safeDrawingPadding().padding(dims.gutter),contentAlignment = Alignment.Center) {
                    if (state.phase == GamePhase.PAUSED) PauseOverlay(onResume, onRestart, onHome)
                    else ClassicResultsOverlay(state.classic.score, state.best, state.phase == GamePhase.COMPLETED,
                        onRestart, onHome)
                    }
                }
            }
        }
    }
}

@Composable
private fun ClassicBoard(state: GameUiState, fraction: () -> Float, enabled: Boolean,
    onTurn: (Direction) -> Unit, modifier: Modifier) {
    val classic = state.classic
    // Queue-only publications retain these cache inputs and never rebuild the route artwork.
    val pose = remember(classic.direction, classic.plannedMove, state.history, state.firstInterval) {
        ClassicRenderAdapter.pose(classic, state.history, state.firstInterval)
    }
    val apples = remember(classic.apple) { classic.apple?.let { listOf(RenderApple(it)) } ?: emptyList() }
    val ambient = state.grassSeed?.let { seed ->
        val grass = remember(classic.config.board, seed) { classicGrass(classic.config.board, seed) }
        val crickets = classic.cricketGroup?.crickets.orEmpty()
        val visibleGrass = remember(grass, classic.snake, classic.plannedMove, classic.apple, crickets) {
            visibleClassicGrass(grass, classic.snake, classic.plannedMove, classic.apple, crickets)
        }
        val hops = remember(crickets) { crickets.map(::ClassicCricketHop) }
        remember(visibleGrass, hops, state.history, state.phase, state.interval.tickMillis) {
            ClassicAmbientBoard(visibleGrass, hops, state::grassTimeMillis)
        }
    }
    val dims = SnakeMathTheme.dimens
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val margin = (dims.boardFrame + dims.boardClearance) * 2
        val cell = minOf((maxWidth - margin) / classic.config.board.columns,
            (maxHeight - margin) / classic.config.board.rows).coerceAtLeast(0.dp)
        GameBoard(pose, apples, fraction,
            Modifier.size(cell * classic.config.board.columns + margin, cell * classic.config.board.rows + margin)
                .testTag("classic_board")
                .boardSwipeInput(state.sessionId, enabled, dims.gameSwipeThreshold, onTurn),
            classicRunning = state.foregroundEligible && state.phase == GamePhase.RUNNING,
            ambient = ambient)
    }
}

@Composable
private fun GameHeader(score: Int, best: Int?, logo: Boolean, onPause: () -> Unit) {
    val colors = SnakeMathTheme.colors
    val dims = SnakeMathTheme.dimens
    val type = SnakeMathTheme.typography
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(dims.smallGap)) {
        if (logo) BasicText(stringResource(R.string.logo_snake) + "\n" + stringResource(R.string.logo_math),
            style = type.gameLogo.copy(color = colors.lime))
        Row(Modifier.weight(1f).heightIn(min = dims.gameHudHeight)
            .background(colors.panel,RoundedCornerShape(dims.panelRadius))
            .border(dims.border,colors.border,RoundedCornerShape(dims.panelRadius)).padding(dims.smallGap),
            horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                BasicText(stringResource(R.string.current_score),style = type.gameLabel.copy(color = colors.cream))
                BasicText(score.toString(),style = type.gameScore.copy(color = colors.gold))
            }
            val label = stringResource(R.string.game_best_label)
            val bestDescription = if (best == null) stringResource(R.string.score_unavailable, label)
                else stringResource(R.string.score_description, label, best)
            Column(Modifier.clearAndSetSemantics { contentDescription = bestDescription },horizontalAlignment = Alignment.CenterHorizontally) {
                BasicText(stringResource(R.string.game_best),style = type.gameLabel.copy(color = colors.cream))
                BasicText(best?.toString() ?: stringResource(R.string.unavailable_value),
                    style = type.gameScore.copy(color = colors.gold))
            }
        }
        val description = stringResource(R.string.game_pause)
        Box(Modifier.size(dims.touchMin).background(colors.panel,CircleShape)
            .border(dims.border,colors.leaf,CircleShape).semantics { contentDescription = description }
            .clickable(role = Role.Button,onClick = onPause),contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(dims.gamePauseGlyph)) {
                drawRect(colors.cream,Offset(size.width * .22f,size.height * .2f),Size(size.width * .18f,size.height * .6f))
                drawRect(colors.cream,Offset(size.width * .6f,size.height * .2f),Size(size.width * .18f,size.height * .6f))
            }
        }
    }
}

@Composable
private fun GameInstructions(details: Boolean) {
    val colors = SnakeMathTheme.colors
    val dims = SnakeMathTheme.dimens
    Column(horizontalAlignment = Alignment.CenterHorizontally,verticalArrangement = Arrangement.spacedBy(dims.smallGap)) {
        BasicText(stringResource(R.string.classic_mode),Modifier.background(colors.panel,CircleShape)
            .border(dims.border,colors.border,CircleShape).padding(horizontal = dims.gutter,vertical = dims.smallGap),
            style = SnakeMathTheme.typography.label.copy(color = colors.lime,textAlign = TextAlign.Center))
        if (details) {
            BasicText(stringResource(R.string.game_collect_hint),style = SnakeMathTheme.typography.title.copy(color = colors.cream,textAlign = TextAlign.Center))
        }
        val helpStyle = if (details) SnakeMathTheme.typography.body else SnakeMathTheme.typography.gameHelp
        BasicText(stringResource(R.string.classic_mode_copy),style = helpStyle.copy(color = colors.cream,textAlign = TextAlign.Center))
    }
}

@Composable
private fun ReadyHint(phase: GamePhase) {
    // Retain identical footer allocation so a held contact keeps its board-local origin.
    BasicText(stringResource(R.string.game_ready_hint),
        modifier = if (phase == GamePhase.READY) Modifier else Modifier.alpha(0f).clearAndSetSemantics {},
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
