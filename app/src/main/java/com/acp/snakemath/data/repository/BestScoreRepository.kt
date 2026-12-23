package com.acp.snakemath.data.repository

import com.acp.snakemath.core.model.BestScores
import com.acp.snakemath.core.model.GameMode
import kotlinx.coroutines.flow.StateFlow

sealed interface BestScoresState {
    data object Loading : BestScoresState
    data object Unavailable : BestScoresState
    data class Ready(val scores: BestScores) : BestScoresState
}

/** Non-null only once the stored scores have been read. */
fun BestScoresState.scoresOrNull(): BestScores? = (this as? BestScoresState.Ready)?.scores

interface BestScoreRepository {
    val state: StateFlow<BestScoresState>

    /** Returns at once; safe on the main thread. */
    fun submit(mode: GameMode, score: Int)
}
