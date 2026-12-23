package com.acp.snakemath.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.preferencesOf
import com.acp.snakemath.core.model.BestScores
import com.acp.snakemath.core.model.GameMode
import com.acp.snakemath.data.preferences.BestScoreStore
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.*
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PreferencesBestScoreRepositoryTest {
    private val failures = mutableListOf<IOException>()

    private fun TestScope.repository(preferences: FakePreferences) =
        PreferencesBestScoreRepository(BestScoreStore(preferences), backgroundScope) { failures += it }

    private fun ready(classic: Int = 0, mdas: Int = 0) = BestScoresState.Ready(BestScores(classic, mdas))

    @Test fun firstLaunchGoesFromLoadingToZero() = runTest {
        val repository = repository(FakePreferences())
        assertEquals(BestScoresState.Loading, repository.state.value)
        runCurrent()
        assertEquals(ready(), repository.state.value)
    }

    @Test fun higherScoreShowsAndSaves() = runTest {
        val preferences = FakePreferences(classic = 50)
        val repository = repository(preferences)
        runCurrent()
        repository.submit(GameMode.CLASSIC, 60)
        runCurrent()
        assertEquals(ready(60), repository.state.value)
        assertEquals(60, preferences.classic)
        assertEquals(1, preferences.updates)
    }

    @Test fun lowerScoreWritesNothing() = runTest {
        val preferences = FakePreferences(classic = 50)
        val repository = repository(preferences)
        runCurrent()
        repository.submit(GameMode.CLASSIC, 30)
        runCurrent()
        assertEquals(ready(50), repository.state.value)
        assertEquals(0, preferences.updates)
    }

    @Test fun modesStaySeparate() = runTest {
        val preferences = FakePreferences()
        val repository = repository(preferences)
        repository.submit(GameMode.CLASSIC, 10)
        repository.submit(GameMode.MDAS, 20)
        runCurrent()
        assertEquals(ready(10, 20), repository.state.value)
        assertEquals(10, preferences.classic)
        assertEquals(20, preferences.mdas)
    }

    @Test fun scoreEarnedBeforeLoadingIsMerged() = runTest {
        for ((saved, expected) in listOf(50 to 50, 10 to 30)) {
            val preferences = FakePreferences(classic = saved)
            val repository = repository(preferences)
            repository.submit(GameMode.CLASSIC, 30)
            assertEquals(BestScoresState.Loading, repository.state.value)
            runCurrent()
            assertEquals(ready(expected), repository.state.value)
            assertEquals(expected, preferences.classic)
        }
    }

    @Test fun burstDuringAWriteSavesOnlyTheLatest() = runTest {
        val preferences = FakePreferences()
        val repository = repository(preferences)
        runCurrent()
        val gate = CompletableDeferred<Unit>()
        preferences.gate = gate
        repository.submit(GameMode.CLASSIC, 10)
        runCurrent()
        repository.submit(GameMode.CLASSIC, 20)
        repository.submit(GameMode.CLASSIC, 30)
        runCurrent()
        assertEquals(ready(30), repository.state.value)
        assertEquals(1, preferences.updates)
        gate.complete(Unit)
        runCurrent()
        assertEquals(30, preferences.classic)
        assertEquals(2, preferences.updates)
    }

    @Test fun failedWriteKeepsTheBestAndRetries() = runTest {
        val preferences = FakePreferences()
        val repository = repository(preferences)
        runCurrent()
        preferences.failUpdates = 1
        repository.submit(GameMode.CLASSIC, 10)
        runCurrent()
        assertEquals(ready(10), repository.state.value)
        assertEquals(0, preferences.classic)
        assertEquals(1, failures.size)
        advanceTimeBy(1_000)
        runCurrent()
        assertEquals(10, preferences.classic)
    }

    @Test fun unreadableFileIsUnavailableAndNotOverwritten() = runTest {
        val preferences = FakePreferences(classic = 50)
        preferences.failReads = 4
        val repository = repository(preferences)
        advanceTimeBy(36_000)
        runCurrent()
        assertEquals(BestScoresState.Unavailable, repository.state.value)
        assertEquals(4, failures.size)
        assertEquals(0, preferences.updates)
        repository.submit(GameMode.CLASSIC, 30)
        runCurrent()
        assertEquals(ready(50), repository.state.value)
        assertEquals(0, preferences.updates)
    }

    private class FakePreferences(classic: Int = 0) : DataStore<Preferences> {
        private val classicKey = intPreferencesKey("classic_best_score")
        private val mdasKey = intPreferencesKey("mdas_best_score")
        private var stored: Preferences = preferencesOf(classicKey to classic)
        var updates = 0
        var failReads = 0
        var failUpdates = 0
        var gate: CompletableDeferred<Unit>? = null
        val classic get() = stored[classicKey] ?: 0
        val mdas get() = stored[mdasKey] ?: 0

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
