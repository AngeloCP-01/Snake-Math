package com.acp.snakemath.feature.modes

import com.acp.snakemath.core.model.BestScores
import com.acp.snakemath.data.repository.BestScoresState
import com.acp.snakemath.testutil.FakeBestScoreRepository
import com.acp.snakemath.testutil.MainDispatcherRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class ModesViewModelTest {
    @get:Rule val main = MainDispatcherRule()

    private fun uiState(state: BestScoresState) = ModesViewModel(FakeBestScoreRepository(state)).uiState.value

    @Test fun readyScoresAreInTheFirstState() {
        assertEquals(ModesUiState(120, 340), uiState(BestScoresState.Ready(BestScores(120, 340))))
    }

    @Test fun unavailableShowsNoScores() {
        assertEquals(ModesUiState(), uiState(BestScoresState.Unavailable))
    }

    @Test fun modesTreatsLoadingAsUnavailable() {
        assertEquals(ModesUiState(), uiState(BestScoresState.Loading))
    }
}
