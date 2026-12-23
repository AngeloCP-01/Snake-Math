package com.acp.snakemath.testutil

import com.acp.snakemath.core.model.BestScores
import com.acp.snakemath.core.model.GameMode
import com.acp.snakemath.data.repository.BestScoreRepository
import com.acp.snakemath.data.repository.BestScoresState
import com.acp.snakemath.data.repository.scoresOrNull
import kotlinx.coroutines.flow.MutableStateFlow

class FakeBestScoreRepository(initial: BestScoresState = BestScoresState.Ready(BestScores())) : BestScoreRepository {
    override val state = MutableStateFlow(initial)
    val submissions = mutableListOf<Pair<GameMode, Int>>()

    override fun submit(mode: GameMode, score: Int) {
        submissions += mode to score
        val scores = state.value.scoresOrNull() ?: return
        state.value = BestScoresState.Ready(scores.raised(mode, score))
    }
}
