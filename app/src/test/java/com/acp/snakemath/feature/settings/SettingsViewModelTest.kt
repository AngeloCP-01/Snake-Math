package com.acp.snakemath.feature.settings

import com.acp.snakemath.core.model.GameSettings
import com.acp.snakemath.data.repository.SettingsState
import com.acp.snakemath.feature.game.GameFeedback
import com.acp.snakemath.testutil.FakeSettingsRepository
import com.acp.snakemath.testutil.FakeVibration
import com.acp.snakemath.testutil.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {
    @get:Rule val main = MainDispatcherRule()
    private val repository = FakeSettingsRepository()
    private val vibration = FakeVibration()

    private fun viewModel(device: FakeVibration = vibration) = SettingsViewModel(repository, device, main.dispatcher)

    @Test fun stateFollowsTheRepository() = runTest {
        val viewModel = viewModel()
        runCurrent()
        assertEquals(SettingsUiState(), viewModel.uiState.value)
        val saved = GameSettings(sound = false, music = false, vibration = true)
        repository.state.value = SettingsState(saved, loaded = true, saveFailed = true)
        runCurrent()
        assertEquals(SettingsUiState(saved, vibrationAvailable = true, saveFailed = true), viewModel.uiState.value)
    }

    @Test fun missingVibratorIsReported() = runTest {
        val viewModel = viewModel(FakeVibration(available = false))
        runCurrent()
        assertFalse(viewModel.uiState.value.vibrationAvailable)
    }

    @Test fun eachSwitchChangesOnlyItself() = runTest {
        val viewModel = viewModel()
        viewModel.setSound(false)
        assertEquals(GameSettings(sound = false), repository.state.value.settings)
        viewModel.setMusic(false)
        assertEquals(GameSettings(sound = false, music = false), repository.state.value.settings)
        viewModel.setVibration(true)
        assertEquals(GameSettings(sound = false, music = false, vibration = true), repository.state.value.settings)
    }

    @Test fun turningVibrationOnPlaysOnce() = runTest {
        viewModel().setVibration(true)
        assertEquals(emptyList<GameFeedback>(), vibration.played.toList())
        runCurrent()
        assertEquals(listOf(GameFeedback.EAT), vibration.played.toList())
    }

    @Test fun turningItOffPlaysNothing() = runTest {
        val viewModel = viewModel()
        viewModel.setVibration(false)
        viewModel.setSound(false)
        viewModel.setMusic(false)
        runCurrent()
        assertEquals(emptyList<GameFeedback>(), vibration.played.toList())
    }
}
