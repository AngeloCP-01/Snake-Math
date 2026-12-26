package com.acp.snakemath.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.preferencesOf
import com.acp.snakemath.core.model.GameSettings
import com.acp.snakemath.data.preferences.SettingsStore
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PreferencesSettingsRepositoryTest {
    private val failures = mutableListOf<IOException>()

    private fun TestScope.repository(preferences: FakePreferences) =
        PreferencesSettingsRepository(SettingsStore(preferences), backgroundScope) { failures += it }

    @Test fun savedChoicesLoad() = runTest {
        val saved = GameSettings(sound = false, music = false, vibration = true)
        val preferences = FakePreferences(saved)
        val repository = repository(preferences)
        assertFalse(repository.state.value.loaded)
        runCurrent()
        assertEquals(SettingsState(saved, loaded = true), repository.state.value)
        assertEquals(0, preferences.updates)
    }

    @Test fun choiceAppliesAtOnce() = runTest {
        val preferences = FakePreferences()
        val repository = repository(preferences)
        runCurrent()
        repository.change { it.copy(sound = false) }
        assertEquals(GameSettings(sound = false), repository.state.value.settings)
        assertEquals(0, preferences.updates)
        runCurrent()
        assertEquals(GameSettings(sound = false), preferences.settings)
    }

    @Test fun choiceBeforeLoadingWinsAlone() = runTest {
        val preferences = FakePreferences(GameSettings(sound = true, music = false, vibration = true))
        val repository = repository(preferences)
        repository.change { it.copy(sound = false) }
        assertFalse(repository.state.value.loaded)
        runCurrent()
        val expected = GameSettings(sound = false, music = false, vibration = true)
        assertEquals(SettingsState(expected, loaded = true), repository.state.value)
        assertEquals(expected, preferences.settings)
    }

    @Test fun quickChangesSaveTheLast() = runTest {
        val preferences = FakePreferences()
        val repository = repository(preferences)
        runCurrent()
        val gate = CompletableDeferred<Unit>()
        preferences.gate = gate
        repository.change { it.copy(sound = false) }
        runCurrent()
        repository.change { it.copy(sound = true) }
        repository.change { it.copy(sound = false) }
        runCurrent()
        assertEquals(1, preferences.updates)
        gate.complete(Unit)
        runCurrent()
        assertFalse(preferences.settings.sound)
        assertEquals(2, preferences.updates)
    }

    @Test fun failedSaveIsShownAndTheNextChoiceRetries() = runTest {
        val preferences = FakePreferences()
        val repository = repository(preferences)
        runCurrent()
        preferences.failUpdates = 1
        repository.change { it.copy(music = false) }
        runCurrent()
        assertEquals(SettingsState(GameSettings(music = false), loaded = true, saveFailed = true),
            repository.state.value)
        assertEquals(GameSettings(), preferences.settings)
        assertEquals(1, failures.size)

        repository.change { it.copy(vibration = true) }
        runCurrent()
        val expected = GameSettings(music = false, vibration = true)
        assertEquals(SettingsState(expected, loaded = true), repository.state.value)
        assertEquals(expected, preferences.settings)
        assertEquals(1, failures.size)
    }

    @Test fun unreadableFileUsesDefaults() = runTest {
        val preferences = FakePreferences(GameSettings(sound = false))
        preferences.failReads = 1
        val repository = repository(preferences)
        runCurrent()
        assertEquals(SettingsState(GameSettings(), loaded = true), repository.state.value)
        assertEquals(1, failures.size)
        assertEquals(0, preferences.updates)
        assertFalse(preferences.settings.sound)

        advanceTimeBy(1_000)
        runCurrent()
        assertEquals(SettingsState(GameSettings(sound = false), loaded = true), repository.state.value)
        assertEquals(0, preferences.updates)
    }

    @Test fun choiceAfterFailedReadMergesWithSavedChoices() = runTest {
        val saved = GameSettings(music = false)
        val preferences = FakePreferences(saved)
        preferences.failReads = 1
        val repository = repository(preferences)
        runCurrent()

        repository.change { it.copy(vibration = true) }
        assertEquals(SettingsState(GameSettings(vibration = true), loaded = true, saveFailed = true),
            repository.state.value)
        assertEquals(saved, preferences.settings)
        assertEquals(0, preferences.updates)

        runCurrent()
        val expected = saved.copy(vibration = true)
        assertEquals(SettingsState(expected, loaded = true), repository.state.value)
        assertEquals(expected, preferences.settings)
        assertEquals(1, preferences.updates)
    }

    @Test fun repeatedlyUnreadableFileIsNeverWritten() = runTest {
        val saved = GameSettings(music = false)
        val preferences = FakePreferences(saved)
        preferences.failReads = 100
        val repository = repository(preferences)
        runCurrent()
        for ((index, delay) in listOf(1_000L, 5_000L, 30_000L).withIndex()) {
            advanceTimeBy(delay - 1)
            assertEquals(index + 1, failures.size)
            advanceTimeBy(1)
            runCurrent()
            assertEquals(index + 2, failures.size)
        }
        advanceTimeBy(60_000)
        assertEquals(4, failures.size)

        repository.change { it.copy(vibration = true) }
        runCurrent()
        assertEquals(5, failures.size)
        advanceTimeBy(36_000)
        runCurrent()
        assertEquals(8, failures.size)
        assertEquals(SettingsState(GameSettings(vibration = true), loaded = true, saveFailed = true),
            repository.state.value)
        assertEquals(saved, preferences.settings)
        assertEquals(0, preferences.updates)
    }

    private class FakePreferences(initial: GameSettings = GameSettings()) : DataStore<Preferences> {
        private val soundKey = booleanPreferencesKey("sound_enabled")
        private val musicKey = booleanPreferencesKey("music_enabled")
        private val vibrationKey = booleanPreferencesKey("vibration_enabled")
        private var stored: Preferences = preferencesOf(soundKey to initial.sound, musicKey to initial.music,
            vibrationKey to initial.vibration)
        var updates = 0
        var failReads = 0
        var failUpdates = 0
        var gate: CompletableDeferred<Unit>? = null
        val settings get() = GameSettings(stored[soundKey]!!, stored[musicKey]!!, stored[vibrationKey]!!)

        override val data: Flow<Preferences> = flow {
            if (failReads > 0) {
                failReads--
                throw IOException("read")
            }
            emit(stored)
        }

        override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences {
            updates++
            gate?.await()
            if (failUpdates > 0) {
                failUpdates--
                throw IOException("update")
            }
            return transform(stored).also { stored = it }
        }
    }
}
