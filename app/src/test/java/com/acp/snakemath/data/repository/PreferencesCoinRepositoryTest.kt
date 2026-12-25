package com.acp.snakemath.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.preferencesOf
import com.acp.snakemath.data.preferences.CoinStore
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.*
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PreferencesCoinRepositoryTest {
    private val failures = mutableListOf<IOException>()

    private fun TestScope.repository(preferences: FakePreferences) =
        PreferencesCoinRepository(CoinStore(preferences), backgroundScope) { failures += it }

    private fun ready(total: Int) = CoinsState.Ready(total)

    @Test fun firstLaunchGoesFromLoadingToZeroAndWritesNothing() = runTest {
        val preferences = FakePreferences()
        val repository = repository(preferences)
        assertEquals(CoinsState.Loading, repository.state.value)
        runCurrent()
        assertEquals(ready(0), repository.state.value)
        assertEquals(0, preferences.updates)
    }

    @Test fun earnedCoinsAreAddedAndSaved() = runTest {
        val preferences = FakePreferences(240)
        val repository = repository(preferences)
        runCurrent()
        repository.add(5)
        repository.add(1)
        runCurrent()
        assertEquals(ready(246), repository.state.value)
        assertEquals(246, preferences.coins)
        repository.add(0)
        runCurrent()
        assertEquals(246, preferences.coins)
    }

    @Test fun coinsEarnedBeforeTheFileIsReadAreAddedToIt() = runTest {
        val preferences = FakePreferences(100)
        val repository = repository(preferences)
        repository.add(3)
        assertEquals(CoinsState.Loading, repository.state.value)
        runCurrent()
        assertEquals(ready(103), repository.state.value)
        assertEquals(103, preferences.coins)
    }

    @Test fun coinsEarnedDuringAWriteAreSavedOnce() = runTest {
        val preferences = FakePreferences(10)
        val repository = repository(preferences)
        runCurrent()
        val gate = CompletableDeferred<Unit>()
        preferences.gate = gate
        repository.add(1)
        runCurrent()
        repository.add(2)
        repository.add(3)
        runCurrent()
        assertEquals(ready(16), repository.state.value)
        gate.complete(Unit)
        runCurrent()
        assertEquals(16, preferences.coins)
    }

    @Test fun aFailedWriteIsRepeatedAndCountsOnce() = runTest {
        val preferences = FakePreferences(10)
        val repository = repository(preferences)
        runCurrent()
        preferences.failUpdates = 2
        repository.add(5)
        runCurrent()
        assertEquals(ready(15), repository.state.value)
        assertEquals(10, preferences.coins)
        advanceTimeBy(6_001)
        runCurrent()
        assertEquals(15, preferences.coins)
        assertEquals(ready(15), repository.state.value)
    }

    @Test fun aWriteThatFailedAfterReachingTheDiskIsNotCountedTwice() = runTest {
        val preferences = FakePreferences(10)
        val repository = repository(preferences)
        runCurrent()
        preferences.failAfterWriting = 1
        repository.add(5)
        runCurrent()
        assertEquals(15, preferences.coins)
        advanceTimeBy(1_001)
        runCurrent()
        assertEquals(15, preferences.coins)
        repository.add(1)
        runCurrent()
        assertEquals(16, preferences.coins)
        assertEquals(ready(16), repository.state.value)
    }

    @Test fun anUnreadableFileIsNeverOverwrittenAndTheCoinsWaitForIt() = runTest {
        val preferences = FakePreferences(500)
        preferences.failReads = 100
        val repository = repository(preferences)
        repository.add(2)
        advanceTimeBy(40_000)
        runCurrent()
        assertEquals(CoinsState.Unavailable, repository.state.value)
        assertEquals(4, failures.size)
        repository.add(3)
        advanceTimeBy(40_000)
        runCurrent()
        assertEquals(0, preferences.updates)
        assertEquals(500, preferences.coins)

        preferences.failReads = 0
        repository.add(1)
        runCurrent()
        assertEquals(506, preferences.coins)
        assertEquals(ready(506), repository.state.value)
    }

    private class FakePreferences(coins: Int = 0) : DataStore<Preferences> {
        private val key = intPreferencesKey("coins")
        private var stored: Preferences = preferencesOf(key to coins)
        var updates = 0
        var failReads = 0
        var failUpdates = 0
        var failAfterWriting = 0
        var gate: CompletableDeferred<Unit>? = null
        val coins get() = stored[key] ?: 0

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
            stored = transform(stored)
            if (failAfterWriting > 0) {
                failAfterWriting--
                throw IOException("after writing")
            }
            return stored
        }
    }
}
