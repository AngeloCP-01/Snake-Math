package com.acp.snakemath.feature.modes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.acp.snakemath.data.repository.BestScoreRepository
import com.acp.snakemath.data.repository.BestScoresState
import com.acp.snakemath.data.repository.scoresOrNull
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

class ModesViewModel(bestScores: BestScoreRepository) : ViewModel() {
    val uiState: StateFlow<ModesUiState> = bestScores.state.map(::modesUiState)
        .stateIn(viewModelScope, SharingStarted.Eagerly, modesUiState(bestScores.state.value))
}

private fun modesUiState(state: BestScoresState): ModesUiState {
    val scores = state.scoresOrNull()
    return ModesUiState(scores?.classic, scores?.mdas)
}
