package com.acp.snakemath.core.model

/** The player's choices for both modes, with their values on first launch. */
data class GameSettings(val sound: Boolean = true, val music: Boolean = true, val vibration: Boolean = false)
