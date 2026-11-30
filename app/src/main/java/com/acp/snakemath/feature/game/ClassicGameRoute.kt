package com.acp.snakemath.feature.game

import androidx.compose.runtime.Composable
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.activity.compose.BackHandler
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.acp.snakemath.feature.classic.ClassicGameScreen

@Composable
fun ClassicGameRoute(viewModel: GameViewModel, onHome: () -> Unit, isCurrent: () -> Boolean,
    modifier: Modifier = Modifier) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentGuard by rememberUpdatedState(isCurrent)
    DisposableEffect(viewModel, lifecycleOwner) {
        val eligibility = viewModel.attachForegroundOwner()
        val lifecycle = lifecycleOwner.lifecycle
        fun update() = eligibility(currentGuard() && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
        val observer = LifecycleEventObserver { _, _ -> update() }
        lifecycle.addObserver(observer)
        update()
        onDispose { lifecycle.removeObserver(observer); eligibility(false) }
    }

    // Each pose draws against its own interval, including on the boundary frame.
    // Mutable progress is read by Canvas only, leaving HUD composition at tick cadence.
    val progress = remember(state.interval) {
        mutableFloatStateOf(state.interval.fractionAt(viewModel.currentTimeMillis()))
    }
    val interval = state.interval
    LaunchedEffect(interval, state.phase) {
        if (state.phase == GamePhase.RUNNING) {
            while (true) withFrameNanos { progress.floatValue = interval.fractionAt(viewModel.currentTimeMillis()) }
        }
    }
    val fraction = remember(progress) { { progress.floatValue } }
    val sessionId = state.sessionId
    val home = {
        if (isCurrent() && viewModel.leave(sessionId)) onHome()
    }
    BackHandler {
        if (isCurrent()) when (state.phase) {
            GamePhase.READY, GamePhase.RUNNING -> viewModel.pause(sessionId)
            GamePhase.PAUSED -> Unit
            GamePhase.GAME_OVER, GamePhase.COMPLETED -> home()
        }
    }
    ClassicGameScreen(state, fraction,
        onTurn = { if (isCurrent()) viewModel.turn(it,sessionId) },
        onPause = { if (isCurrent()) viewModel.pause(sessionId) },
        onResume = { if (isCurrent()) viewModel.resume(sessionId) },
        onRestart = { if (isCurrent()) viewModel.restart(sessionId) },
        onHome = home, modifier = modifier)
}
