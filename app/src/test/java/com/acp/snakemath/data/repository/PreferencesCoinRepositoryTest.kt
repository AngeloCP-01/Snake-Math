package com.acp.snakemath.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.preferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.acp.snakemath.core.model.BoardTheme
import com.acp.snakemath.core.model.ShopKind
import com.acp.snakemath.core.model.SnakeSkin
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

    private fun wallet(total: Int, vararg bought: SnakeSkin, inUse: SnakeSkin = SnakeSkin.LEAFY) =
        CoinsState.Ready(total, bought.toSet(),
            if (inUse == SnakeSkin.LEAFY) emptyMap() else mapOf(ShopKind.SNAKE to inUse))

    @Test fun buyingPaysAndOwnsInOneWriteAndDoesNotPutItInUse() = runTest {
        val preferences = FakePreferences(240)
        val repository = repository(preferences)
        runCurrent()
        repository.buy(SnakeSkin.TIGER)
        runCurrent()
        assertEquals(wallet(90, SnakeSkin.TIGER), repository.state.value)
        assertEquals(90, preferences.coins)
        assertEquals(setOf("tiger"), preferences.snakes)
        assertEquals(null, preferences.snake)
        assertEquals(1, preferences.updates)
    }

    @Test fun aSecondTapDoesNotPayTwice() = runTest {
        val preferences = FakePreferences(500)
        val repository = repository(preferences)
        runCurrent()
        repository.buy(SnakeSkin.TIGER)
        repository.buy(SnakeSkin.TIGER)
        runCurrent()
        repository.buy(SnakeSkin.TIGER)
        runCurrent()
        assertEquals(wallet(350, SnakeSkin.TIGER), repository.state.value)
        assertEquals(350, preferences.coins)
    }

    @Test fun tooFewCoinsBuyNothingAndTheFreeSnakeCostsNothing() = runTest {
        val preferences = FakePreferences(149)
        val repository = repository(preferences)
        runCurrent()
        repository.buy(SnakeSkin.TIGER)
        repository.buy(SnakeSkin.LEAFY)
        runCurrent()
        assertEquals(wallet(149), repository.state.value)
        assertEquals(0, preferences.updates)
        repository.add(1)
        repository.buy(SnakeSkin.TIGER)
        runCurrent()
        assertEquals(wallet(0, SnakeSkin.TIGER), repository.state.value)
        assertEquals(0, preferences.coins)
    }

    @Test fun twoPurchasesCannotSpendTheSameCoins() = runTest {
        val repository = repository(FakePreferences(200))
        runCurrent()
        repository.buy(SnakeSkin.TIGER)
        repository.buy(SnakeSkin.BERRY)
        runCurrent()
        assertEquals(wallet(50, SnakeSkin.TIGER), repository.state.value)
    }

    @Test fun nothingIsBoughtBeforeTheFileIsReadOrWhileItCannotBe() = runTest {
        val preferences = FakePreferences(500)
        preferences.failReads = 100
        val repository = repository(preferences)
        repository.add(900)
        repository.buy(SnakeSkin.BERRY)
        repository.use(SnakeSkin.LEAFY)
        advanceTimeBy(40_000)
        runCurrent()
        repository.buy(SnakeSkin.BERRY)
        runCurrent()
        assertEquals(CoinsState.Unavailable, repository.state.value)
        preferences.failReads = 0
        repository.add(1)
        runCurrent()
        assertEquals(wallet(1401), repository.state.value)
        assertEquals(emptySet<String>(), preferences.snakes)
    }

    @Test fun onlyAnOwnedSnakeCanBePutInUseAndItStays() = runTest {
        val preferences = FakePreferences(300)
        val repository = repository(preferences)
        runCurrent()
        repository.use(SnakeSkin.BERRY)
        runCurrent()
        assertEquals(wallet(300), repository.state.value)
        repository.buy(SnakeSkin.BERRY)
        repository.use(SnakeSkin.BERRY)
        runCurrent()
        assertEquals(wallet(200, SnakeSkin.BERRY, inUse = SnakeSkin.BERRY), repository.state.value)
        assertEquals("berry", preferences.snake)
        repository.use(SnakeSkin.LEAFY)
        runCurrent()
        assertEquals(wallet(200, SnakeSkin.BERRY), repository.state.value)
        assertEquals("leafy", preferences.snake)
    }

    @Test fun aFailedWriteAfterBuyingLeavesBothAsTheyWereUntilTheRetryWritesBoth() = runTest {
        val preferences = FakePreferences(240)
        val repository = repository(preferences)
        runCurrent()
        preferences.failUpdates = 2
        repository.buy(SnakeSkin.TIGER)
        repository.use(SnakeSkin.TIGER)
        runCurrent()
        // What a closed app would find: nothing paid and nothing bought.
        assertEquals(240, preferences.coins)
        assertEquals(emptySet<String>(), preferences.snakes)
        assertEquals(wallet(90, SnakeSkin.TIGER, inUse = SnakeSkin.TIGER), repository.state.value)
        advanceTimeBy(6_001)
        runCurrent()
        assertEquals(90, preferences.coins)
        assertEquals(setOf("tiger"), preferences.snakes)
        assertEquals("tiger", preferences.snake)
    }

    @Test fun aSnakeIsNeverSavedWithoutItsPriceWhenWritesStopPartWay() = runTest {
        val preferences = FakePreferences(240)
        val repository = repository(preferences)
        runCurrent()
        preferences.updatesThatWork = 1
        repository.buy(SnakeSkin.TIGER)
        advanceTimeBy(40_000)
        runCurrent()
        assertEquals(if ("tiger" in preferences.snakes) 90 else 240, preferences.coins)
    }

    @Test fun aWriteThatFailedAfterReachingTheDiskPaysOnce() = runTest {
        val preferences = FakePreferences(240)
        val repository = repository(preferences)
        runCurrent()
        preferences.failAfterWriting = 1
        repository.buy(SnakeSkin.BERRY)
        runCurrent()
        advanceTimeBy(1_001)
        runCurrent()
        repository.add(1)
        runCurrent()
        assertEquals(141, preferences.coins)
        assertEquals(wallet(141, SnakeSkin.BERRY), repository.state.value)
    }

    @Test fun anUnknownIdIsKeptAndDoesNoHarm() = runTest {
        val preferences = FakePreferences(200, snakes = setOf("berry", "from_later"), snake = "from_later")
        val repository = repository(preferences)
        runCurrent()
        assertEquals(wallet(200, SnakeSkin.BERRY), repository.state.value)
        repository.buy(SnakeSkin.TIGER)
        runCurrent()
        assertEquals(setOf("berry", "tiger", "from_later"), preferences.snakes)
        assertEquals("from_later", preferences.snake)
        repository.use(SnakeSkin.TIGER)
        runCurrent()
        assertEquals("tiger", preferences.snake)
    }

    @Test fun aSnakeInUseThatIsNotOwnedFallsBackToLeafyAndIsNotGivenAway() = runTest {
        val preferences = FakePreferences(10, snake = "galaxy")
        val repository = repository(preferences)
        runCurrent()
        assertEquals(wallet(10), repository.state.value)
        assertEquals(SnakeSkin.LEAFY, repository.state.value.snake)
        repository.add(1)
        runCurrent()
        assertEquals(11, preferences.coins)
        assertEquals(emptySet<String>(), preferences.snakes)
    }

    @Test fun aBoardIsBoughtAndUsedWithoutTouchingTheSnakes() = runTest {
        val preferences = FakePreferences(400, snakes = setOf("berry"), snake = "berry")
        val repository = repository(preferences)
        runCurrent()
        repository.buy(BoardTheme.SNOW)
        repository.buy(BoardTheme.SNOW)
        runCurrent()
        assertEquals(300, preferences.coins)
        assertEquals(1, preferences.updates)
        assertEquals(BoardTheme.GRASS, repository.state.value.boardTheme)
        repository.use(BoardTheme.SNOW)
        runCurrent()
        assertEquals(BoardTheme.SNOW, repository.state.value.boardTheme)
        assertEquals(SnakeSkin.BERRY, repository.state.value.snake)
        assertEquals("berry", preferences.snake)
        repository.use(BoardTheme.STONE)
        repository.use(BoardTheme.GRASS)
        runCurrent()
        assertEquals(BoardTheme.GRASS, repository.state.value.boardTheme)
    }

    private class FakePreferences(coins: Int = 0, snakes: Set<String>? = null, snake: String? = null) :
        DataStore<Preferences> {
        private val key = intPreferencesKey("coins")
        private val snakesKey = stringSetPreferencesKey("owned_snakes")
        private val snakeKey = stringPreferencesKey("snake_in_use")
        private var stored: Preferences = preferencesOf(*listOfNotNull(key to coins,
            snakes?.let { snakesKey to it }, snake?.let { snakeKey to it }).toTypedArray())
        var updates = 0
        var failReads = 0
        var failUpdates = 0
        var failAfterWriting = 0
        var updatesThatWork = Int.MAX_VALUE
        var gate: CompletableDeferred<Unit>? = null
        val coins get() = stored[key] ?: 0
        val snakes get() = stored[snakesKey] ?: emptySet()
        val snake get() = stored[snakeKey]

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
            if (updates > updatesThatWork) throw IOException("no more")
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
