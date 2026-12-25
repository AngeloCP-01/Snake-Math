package com.acp.snakemath.feature.game

import com.acp.snakemath.core.model.ClassicState
import com.acp.snakemath.core.model.MdasState
import com.acp.snakemath.data.repository.SettingsState
import kotlinx.coroutines.flow.Flow

/** What can be heard or felt. One event gives one of these. */
enum class GameFeedback { EAT, CRICKET, MISTAKE, GAME_OVER, COMPLETED, TAP }

interface GameVibration {
    val available: Boolean

    /** Ignores TAP. Call it off the main thread. */
    fun play(feedback: GameFeedback)
}

/** Safe from any thread. */
interface GameSounds {
    fun load()

    /** Silent if that file is not ready. */
    fun play(feedback: GameFeedback)

    /** Later calls do nothing. */
    fun release()
}

/** The tune of one visit to a game. Each call returns at once, from any thread. */
interface MusicPlayer {
    fun play()
    fun pause()
    fun release()
}

class GameDevices(val vibration: GameVibration, val openSounds: () -> GameSounds, val openMusic: () -> MusicPlayer)

/** Music sounds only during a running round, and never before the saved choice is known. */
internal fun musicWanted(game: GameUiState, saved: SettingsState): Boolean =
    saved.loaded && saved.settings.music && game.foregroundEligible && game.phase == GamePhase.RUNNING

/** What the change from one published state to the next should signal, if anything. */
internal fun feedbackFor(before: GameUiState, after: GameUiState): GameFeedback? {
    if (before.sessionId != after.sessionId) return null
    if (before.phase != after.phase) {
        if (after.phase == GamePhase.GAME_OVER) return GameFeedback.GAME_OVER
        if (after.phase == GamePhase.COMPLETED) return GameFeedback.COMPLETED
    }
    val round = after.round
    val rise = round.score - before.round.score
    return when {
        round is MdasState && round.lives < before.mdas.lives -> GameFeedback.MISTAKE
        // Only the gold coin gives coins without points.
        rise <= 0 -> GameFeedback.CRICKET.takeIf { round.coins > before.round.coins }
        // An eaten apple is gone from its cell. When it still lies there, the points came from a cricket.
        round is ClassicState && round.apple == before.classic.apple -> GameFeedback.CRICKET
        else -> GameFeedback.EAT
    }
}

/** The first state seen never plays, so joining a round late is silent. */
internal suspend fun playFeedback(states: Flow<GameUiState>, play: suspend (GameFeedback) -> Unit) {
    var last: GameUiState? = null
    states.collect { state ->
        val feedback = last?.let { feedbackFor(it, state) }
        last = state
        if (feedback != null) play(feedback)
    }
}
