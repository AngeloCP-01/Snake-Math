package com.acp.snakemath.feature.mdas

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.acp.snakemath.feature.game.GameRoute
import com.acp.snakemath.feature.game.GameViewModel
import com.acp.snakemath.feature.game.PauseAudio

@Composable
fun MdasGameRoute(viewModel: GameViewModel, onHome: () -> Unit, isCurrent: () -> Boolean,
    modifier: Modifier = Modifier, audio: PauseAudio = PauseAudio()) {
    GameRoute(viewModel, onHome, isCurrent) { state, fraction, actions ->
        MdasGameScreen(state, fraction, actions.onTurn, actions.onPause, actions.onResume, actions.onRestart,
            actions.onHome, modifier, audio)
    }
}
