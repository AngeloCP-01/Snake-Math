package com.acp.snakemath.feature.game

import com.acp.snakemath.core.model.ClassicState
import com.acp.snakemath.core.ui.drawing.RenderHistory

enum class GamePhase { READY, RUNNING, PAUSED, GAME_OVER, COMPLETED }

data class GameUiState(
    val sessionId: Long,
    val classic: ClassicState,
    val phase: GamePhase,
    val history: RenderHistory,
    val firstInterval: Boolean,
    val interval: GameInterval,
    val foregroundEligible: Boolean,
)
