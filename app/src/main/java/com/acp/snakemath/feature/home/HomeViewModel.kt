package com.acp.snakemath.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.acp.snakemath.data.repository.BestScoreRepository
import com.acp.snakemath.data.repository.BestScoresState
import com.acp.snakemath.data.repository.scoresOrNull
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

class HomeViewModel(bestScores: BestScoreRepository) : ViewModel() {
    val uiState: StateFlow<HomeUiState> = bestScores.state.map(::homeUiState)
        .stateIn(viewModelScope, SharingStarted.Eagerly, homeUiState(bestScores.state.value))
}

private fun homeUiState(state: BestScoresState): HomeUiState {
    val scores = state.scoresOrNull()
    return HomeUiState(scores?.classic, scores?.mdas, loading = state == BestScoresState.Loading)
}
