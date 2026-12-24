package com.acp.snakemath.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.acp.snakemath.core.model.GameSettings
import com.acp.snakemath.data.repository.SettingsRepository
import com.acp.snakemath.data.repository.SettingsState
import com.acp.snakemath.feature.game.GameFeedback
import com.acp.snakemath.feature.game.GameVibration
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(val settings: GameSettings = GameSettings(), val vibrationAvailable: Boolean = true,
    val saveFailed: Boolean = false)

class SettingsViewModel(
    private val settings: SettingsRepository,
    private val vibration: GameVibration,
    private val worker: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {
    private val available = MutableStateFlow(true)

    val uiState: StateFlow<SettingsUiState> = combine(settings.state, available, ::settingsUiState)
        .stateIn(viewModelScope, SharingStarted.Eagerly, settingsUiState(settings.state.value, available.value))

    init {
        viewModelScope.launch(worker) { available.value = vibration.available }
    }

    fun setSound(enabled: Boolean) = settings.change { it.copy(sound = enabled) }

    fun setMusic(enabled: Boolean) = settings.change { it.copy(music = enabled) }

    /** Turning it on also gives one buzz, so the player feels what the switch does. */
    fun setVibration(enabled: Boolean) {
        settings.change { it.copy(vibration = enabled) }
        if (enabled) viewModelScope.launch(worker) { vibration.play(GameFeedback.EAT) }
    }
}

private fun settingsUiState(saved: SettingsState, vibrationAvailable: Boolean) =
    SettingsUiState(saved.settings, vibrationAvailable, saved.saveFailed)
