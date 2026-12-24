package com.acp.snakemath.testutil

import com.acp.snakemath.core.model.GameSettings
import com.acp.snakemath.data.repository.SettingsRepository
import com.acp.snakemath.data.repository.SettingsState
import com.acp.snakemath.feature.game.GameFeedback
import com.acp.snakemath.feature.game.GameSounds
import com.acp.snakemath.feature.game.GameVibration
import com.acp.snakemath.feature.game.MusicPlayer
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

class FakeSettingsRepository(settings: GameSettings = GameSettings(), loaded: Boolean = true) : SettingsRepository {
    override val state = MutableStateFlow(SettingsState(settings, loaded))

    override fun change(edit: (GameSettings) -> GameSettings) {
        state.update { it.copy(settings = edit(it.settings)) }
    }
}

class FakeVibration(override val available: Boolean = true) : GameVibration {
    val played: MutableList<GameFeedback> = CopyOnWriteArrayList()

    override fun play(feedback: GameFeedback) {
        played += feedback
    }
}

class FakeSounds : GameSounds {
    val played: MutableList<GameFeedback> = CopyOnWriteArrayList()
    @Volatile var loads = 0
    @Volatile var releases = 0

    override fun load() { loads++ }
    override fun play(feedback: GameFeedback) { played += feedback }
    override fun release() { releases++ }
}

class FakeMusic : MusicPlayer {
    val calls: MutableList<String> = CopyOnWriteArrayList()

    override fun play() { calls += "play" }
    override fun pause() { calls += "pause" }
    override fun release() { calls += "release" }
}
