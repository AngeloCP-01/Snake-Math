package com.acp.snakemath.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.acp.snakemath.data.repository.BestScoreRepository
import com.acp.snakemath.data.repository.BestScoresState
import com.acp.snakemath.data.repository.CoinRepository
import com.acp.snakemath.data.repository.CoinsState
import com.acp.snakemath.data.repository.scoresOrNull
import com.acp.snakemath.data.repository.totalOrNull
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

class HomeViewModel(bestScores: BestScoreRepository, coins: CoinRepository? = null) : ViewModel() {
    /** Without a repository the coins show as unavailable. */
    private val coinStates = coins?.state ?: MutableStateFlow(CoinsState.Unavailable)

    val uiState: StateFlow<HomeUiState> = combine(bestScores.state, coinStates, ::homeUiState)
        .stateIn(viewModelScope, SharingStarted.Eagerly,
            homeUiState(bestScores.state.value, coinStates.value))
}

private fun homeUiState(state: BestScoresState, coins: CoinsState): HomeUiState {
    val scores = state.scoresOrNull()
    return HomeUiState(scores?.classic, scores?.mdas, loading = state == BestScoresState.Loading,
        coins = coins.totalOrNull(), coinsLoading = coins == CoinsState.Loading)
}
