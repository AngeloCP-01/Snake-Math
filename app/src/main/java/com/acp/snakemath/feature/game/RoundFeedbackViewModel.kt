package com.acp.snakemath.feature.game

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.acp.snakemath.data.repository.SettingsRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Signals and music for one visit to a game. It only watches the round's published state. */
class RoundFeedbackViewModel(
    states: StateFlow<GameUiState>,
    settings: SettingsRepository,
    playSound: (GameFeedback) -> Unit,
    vibration: GameVibration,
    openMusic: () -> MusicPlayer,
    worker: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {
    /** Opened the first time music is wanted, and kept while the visit lasts. */
    private var music: MusicPlayer? = null

    init {
        viewModelScope.launch {
            playFeedback(states) { feedback ->
                playSound(feedback)
                val saved = settings.state.value
                if (saved.loaded && saved.settings.vibration) withContext(worker) {
                    if (vibration.available) vibration.play(feedback)
                }
            }
        }
        viewModelScope.launch {
            combine(states, settings.state, ::musicWanted).distinctUntilChanged().collect { wanted ->
                if (wanted) (music ?: openMusic().also { music = it }).play() else music?.pause()
            }
        }
    }

    override fun onCleared() {
        music?.release()
    }
}
