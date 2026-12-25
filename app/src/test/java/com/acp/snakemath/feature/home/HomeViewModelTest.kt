package com.acp.snakemath.feature.home

import com.acp.snakemath.core.model.BestScores
import com.acp.snakemath.data.repository.BestScoresState
import com.acp.snakemath.data.repository.CoinsState
import com.acp.snakemath.testutil.FakeBestScoreRepository
import com.acp.snakemath.testutil.FakeCoinRepository
import com.acp.snakemath.testutil.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {
    @get:Rule val main = MainDispatcherRule()

    @Test fun readyScoresAreInTheFirstState() {
        val scores = FakeBestScoreRepository(BestScoresState.Ready(BestScores(120, 340)))
        assertEquals(HomeUiState(120, 340), HomeViewModel(scores).uiState.value)
    }

    @Test fun loadingThenReady() = runTest {
        val scores = FakeBestScoreRepository(BestScoresState.Loading)
        val viewModel = HomeViewModel(scores)
        assertEquals(HomeUiState(loading = true), viewModel.uiState.value)
        scores.state.value = BestScoresState.Ready(BestScores(120, 0))
        runCurrent()
        assertEquals(HomeUiState(120, 0), viewModel.uiState.value)
    }

    @Test fun coinsFollowTheirFile() = runTest {
        val coins = FakeCoinRepository(CoinsState.Loading)
        val viewModel = HomeViewModel(FakeBestScoreRepository(), coins)
        assertEquals(HomeUiState(0, 0, coinsLoading = true), viewModel.uiState.value)
        coins.state.value = CoinsState.Ready(240)
        runCurrent()
        assertEquals(HomeUiState(0, 0, coins = 240), viewModel.uiState.value)
        coins.state.value = CoinsState.Unavailable
        runCurrent()
        assertEquals(HomeUiState(0, 0), viewModel.uiState.value)
    }

    @Test fun unavailableShowsNoScores() {
        val scores = FakeBestScoreRepository(BestScoresState.Unavailable)
        assertEquals(HomeUiState(), HomeViewModel(scores).uiState.value)
    }
}
