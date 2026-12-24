package com.acp.snakemath.feature.game

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.acp.snakemath.feature.classic.ClassicGameScreen

@Composable
fun ClassicGameRoute(viewModel: GameViewModel, onHome: () -> Unit, isCurrent: () -> Boolean,
    modifier: Modifier = Modifier, audio: PauseAudio = PauseAudio()) {
    GameRoute(viewModel, onHome, isCurrent) { state, fraction, actions ->
        ClassicGameScreen(state, fraction, actions.onTurn, actions.onPause, actions.onResume, actions.onRestart,
            actions.onHome, modifier, audio)
    }
}
