package com.acp.snakemath.feature.game

import androidx.lifecycle.ViewModelStore
import com.acp.snakemath.core.model.BoardSize
import com.acp.snakemath.core.model.ClassicConfig
import com.acp.snakemath.core.model.Direction
import com.acp.snakemath.core.model.GameSettings
import com.acp.snakemath.core.model.GridPoint
import com.acp.snakemath.data.repository.SettingsState
import com.acp.snakemath.testutil.FakeMusic
import com.acp.snakemath.testutil.FakeSettingsRepository
import com.acp.snakemath.testutil.FakeVibration
import com.acp.snakemath.testutil.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.*
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RoundFeedbackViewModelTest {
    @get:Rule val main = MainDispatcherRule()
    private val stores = mutableListOf<ViewModelStore>()
    private val heard = mutableListOf<GameFeedback>()
    private val music = FakeMusic()
    private var musicOpened = 0
    private val openMusic = { musicOpened++; music }
    private fun roundTest(body: suspend TestScope.() -> Unit) = runTest {
        try { body() } finally { stores.forEach { it.clear() } }
    }

    private fun <T : androidx.lifecycle.ViewModel> T.keep(): T = also { viewModel ->
        stores += ViewModelStore().apply { put("kept", viewModel) }
    }

    /** Free-cell choice 101 puts every apple directly ahead of the phone snake. */
    private fun game(): GameViewModel = GameViewModel(ClassicConfig.across(BoardSize(12, 16), headX = 7),
        { main.dispatcher.scheduler.currentTime }, { 101 }).keep().also { it.setForegroundEligible(true) }

    private fun feedback(game: GameViewModel, settings: FakeSettingsRepository, vibration: FakeVibration) =
        RoundFeedbackViewModel(game.uiState, settings, { heard += it }, vibration, openMusic, main.dispatcher).keep()

    private fun TestScope.move() { advanceTimeBy(240); runCurrent() }

    private fun GameViewModel.start() = turn(Direction.RIGHT, uiState.value.sessionId)

    private fun vibrating(loaded: Boolean = true) = FakeSettingsRepository(GameSettings(vibration = true), loaded)

    @Test fun oneAppleIsOneSoundAndOneBuzz() = roundTest {
        val game = game()
        val vibration = FakeVibration()
        feedback(game, vibrating(), vibration)
        runCurrent()
        game.start(); move()
        assertEquals(10, game.uiState.value.classic.score)
        assertEquals(listOf(GameFeedback.EAT), heard)
        assertEquals(listOf(GameFeedback.EAT), vibration.played)
    }

    @Test fun vibrationNeedsOnLoadedAndAvailable() = roundTest {
        for ((settings, available) in listOf(FakeSettingsRepository() to true, vibrating(loaded = false) to true,
            vibrating() to false)) {
            heard.clear()
            val game = game()
            val vibration = FakeVibration(available)
            feedback(game, settings, vibration)
            runCurrent()
            game.start(); move()
            assertEquals(listOf(GameFeedback.EAT), heard)
            assertEquals(emptyList<GameFeedback>(), vibration.played)
            game.pause(game.uiState.value.sessionId)
        }
    }

    @Test fun turningVibrationOnBetweenApplesBuzzesOnce() = roundTest {
        val game = game()
        val settings = FakeSettingsRepository()
        val vibration = FakeVibration()
        feedback(game, settings, vibration)
        runCurrent()
        game.start(); move()
        settings.change { it.copy(vibration = true) }
        move()
        assertEquals(20, game.uiState.value.classic.score)
        assertEquals(listOf(GameFeedback.EAT, GameFeedback.EAT), heard)
        assertEquals(listOf(GameFeedback.EAT), vibration.played)
    }

    /** A round that ends on itself one move after a first swipe up. */
    private fun shortGame(): GameViewModel = GameViewModel(ClassicConfig(BoardSize(4, 4), listOf(GridPoint(1,1),
        GridPoint(0,1), GridPoint(0,0), GridPoint(1,0), GridPoint(2,0), GridPoint(2,1)), Direction.RIGHT),
        { main.dispatcher.scheduler.currentTime }, { 0 }).keep().also { it.setForegroundEligible(true) }

    private fun TestScope.assertMusic(vararg calls: String) {
        runCurrent()
        assertEquals(calls.toList(), music.calls.toList())
        music.calls.clear()
    }

    @Test fun musicFollowsTheRound() = roundTest {
        val game = shortGame()
        feedback(game, FakeSettingsRepository(), FakeVibration())
        val id = game.uiState.value.sessionId
        assertMusic()
        game.turn(Direction.UP, id)
        assertMusic("play")
        game.pause(id)
        assertMusic("pause")
        game.resume(id)
        assertMusic("play")
        game.setForegroundEligible(false)
        assertMusic("pause")
        game.setForegroundEligible(true)
        assertMusic()
        game.resume(id)
        assertMusic("play")
        advanceTimeBy(240)
        assertMusic("pause")
        assertEquals(GamePhase.GAME_OVER, game.uiState.value.phase)
        game.restart(id)
        assertMusic()
        assertEquals(1, musicOpened)
    }

    @Test fun musicWaitsForTheSavedChoice() = roundTest {
        val settings = FakeSettingsRepository(loaded = false)
        val game = game()
        feedback(game, settings, FakeVibration())
        game.start()
        assertMusic()
        assertEquals(0, musicOpened)
        settings.state.value = SettingsState(GameSettings(), loaded = true)
        assertMusic("play")
        game.pause(game.uiState.value.sessionId)

        val off = FakeSettingsRepository(GameSettings(music = false), loaded = false)
        val quiet = game()
        musicOpened = 0
        feedback(quiet, off, FakeVibration())
        quiet.start()
        runCurrent()
        off.state.value = SettingsState(GameSettings(music = false), loaded = true)
        runCurrent()
        assertEquals(0, musicOpened)
        quiet.pause(quiet.uiState.value.sessionId)
    }

    @Test fun switchStopsMusic() = roundTest {
        val settings = FakeSettingsRepository()
        val game = game()
        feedback(game, settings, FakeVibration())
        game.start()
        assertMusic("play")
        settings.change { it.copy(music = false) }
        assertMusic("pause")
        game.pause(game.uiState.value.sessionId)
    }

    /** The pause card changes the saved choice while the round is stopped. */
    @Test fun switchingWhilePausedStaysSilentUntilResume() = roundTest {
        val settings = FakeSettingsRepository()
        val game = game()
        feedback(game, settings, FakeVibration())
        val id = game.uiState.value.sessionId
        game.start()
        assertMusic("play")
        game.pause(id)
        assertMusic("pause")
        for (on in listOf(false, true, false)) {
            settings.change { it.copy(music = on) }
            assertMusic()
        }
        game.resume(id)
        assertMusic()
        game.pause(id)
        assertMusic()
        settings.change { it.copy(music = true) }
        assertMusic()
        game.resume(id)
        assertMusic("play")
        game.pause(id)
    }

    @Test fun leavingReleasesOnce() = roundTest {
        val game = game()
        val store = ViewModelStore()
        store.put("round", RoundFeedbackViewModel(game.uiState, FakeSettingsRepository(), {}, FakeVibration(),
            openMusic, main.dispatcher))
        game.start()
        assertMusic("play")
        store.clear()
        store.clear()
        assertMusic("release")

        val unopened = ViewModelStore()
        unopened.put("round", RoundFeedbackViewModel(this@RoundFeedbackViewModelTest.game().uiState,
            FakeSettingsRepository(), {}, FakeVibration(), openMusic, main.dispatcher))
        runCurrent()
        unopened.clear()
        assertMusic()
        game.pause(game.uiState.value.sessionId)
    }
}
