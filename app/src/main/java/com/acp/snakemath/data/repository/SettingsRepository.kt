package com.acp.snakemath.data.repository

import com.acp.snakemath.core.model.GameSettings
import kotlinx.coroutines.flow.StateFlow

/** [loaded] is false until the file was read, or could not be read. Nothing plays before that. */
data class SettingsState(val settings: GameSettings = GameSettings(), val loaded: Boolean = false,
    val saveFailed: Boolean = false)

interface SettingsRepository {
    val state: StateFlow<SettingsState>

    /** Applies at once; safe on the main thread. */
    fun change(edit: (GameSettings) -> GameSettings)
}
