package com.acp.snakemath.feature.game

import androidx.lifecycle.ViewModelStore
import com.acp.snakemath.core.model.GameSettings
import com.acp.snakemath.data.repository.SettingsState
import com.acp.snakemath.testutil.FakeSettingsRepository
import com.acp.snakemath.testutil.FakeSounds
import com.acp.snakemath.testutil.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SoundsViewModelTest {
    @get:Rule val main = MainDispatcherRule()
    private val sounds = FakeSounds()

    private fun viewModel(settings: FakeSettingsRepository = FakeSettingsRepository()) =
        SoundsViewModel(settings, sounds, main.dispatcher)

    @Test fun loadsOnceWhenAskedAndOffTheCallingThread() = runTest {
        val viewModel = viewModel()
        runCurrent()
        assertEquals("Making it must not load: that would slow the start of the app", 0, sounds.loads)
        viewModel.load()
        assertEquals(0, sounds.loads)
        viewModel.load()
        runCurrent()
        viewModel.load()
        runCurrent()
        assertEquals(1, sounds.loads)
    }

    @Test fun playsOnlyWhenLoadedAndSoundIsOn() = runTest {
        val settings = FakeSettingsRepository(loaded = false)
        val viewModel = viewModel(settings)
        viewModel.play(GameFeedback.EAT)
        runCurrent()
        assertEquals(emptyList<GameFeedback>(), sounds.played)

        settings.state.value = SettingsState(GameSettings(sound = false), loaded = true)
        viewModel.play(GameFeedback.EAT)
        runCurrent()
        assertEquals(emptyList<GameFeedback>(), sounds.played)

        settings.change { it.copy(sound = true) }
        viewModel.play(GameFeedback.TAP)
        assertEquals(emptyList<GameFeedback>(), sounds.played)
        runCurrent()
        assertEquals(listOf(GameFeedback.TAP), sounds.played)
    }

    @Test fun clearingReleasesOnce() = runTest {
        val store = ViewModelStore()
        store.put("sounds", viewModel())
        runCurrent()
        store.clear()
        store.clear()
        runCurrent()
        assertEquals(1, sounds.releases)
    }
}
