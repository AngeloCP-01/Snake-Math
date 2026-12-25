package com.acp.snakemath.feature.game

import androidx.lifecycle.ViewModelStore
import com.acp.snakemath.core.model.*
import com.acp.snakemath.data.repository.CoinRepository
import com.acp.snakemath.data.repository.CoinsState
import com.acp.snakemath.testutil.FakeCoinRepository
import com.acp.snakemath.testutil.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CoinViewModelTest {
    @get:Rule val main = MainDispatcherRule()
    private val stores = mutableListOf<ViewModelStore>()

    private fun gameTest(body: suspend TestScope.() -> Unit) = runTest {
        try { body() } finally { stores.forEach { it.clear() } }
    }

    /** A wide board, so a round runs straight for as long as a test needs. */
    private val config = ClassicConfig(BoardSize(12, 16), (7 downTo 5).map { GridPoint(it, 8) }, Direction.RIGHT)

    private fun owner(apple: (Int) -> Int = { 0 }, coins: CoinRepository? = null,
        coin: ((Int) -> Int)? = null): GameViewModel {
        val owner = GameViewModel(config, { main.dispatcher.scheduler.currentTime }, apple,
            enableCrickets = false, chooseCricket = { 0 }, chooseHop = { 0 }, coins = coins, chooseCoin = coin)
        stores += ViewModelStore().apply { put("game", owner) }
        owner.setForegroundEligible(true)
        return owner
    }

    private fun GameViewModel.start() = turn(Direction.RIGHT, uiState.value.sessionId)

    /** The free cell right in front of the starting head, counted row by row past the three snake cells. */
    private val appleAhead = 8 * 12 + 8 - 3

    @Test fun coinsAreReportedAsTheyAreEarnedAndOnlyOnce() = gameTest {
        val coins = FakeCoinRepository(CoinsState.Ready(10))
        var first = true
        val vm = owner(apple = { if (first) appleAhead.also { first = false } else 0 }, coins = coins)
        runCurrent()
        assertEquals(10, vm.uiState.value.coinTotal)
        vm.start()
        advanceTimeBy(240); runCurrent()
        assertEquals(1, vm.uiState.value.classic.coins)
        assertEquals(listOf(1), coins.added)
        assertEquals(11, vm.uiState.value.coinTotal)
        val id = vm.uiState.value.sessionId
        advanceTimeBy(480); runCurrent()
        vm.pause(id); vm.resume(id); vm.restart(id)
        vm.leave(vm.uiState.value.sessionId)
        advanceTimeBy(2_000); runCurrent()
        assertEquals(listOf(1), coins.added)
    }

    @Test fun theTotalLoadingChangesNothingInTheRound() = gameTest {
        val coins = FakeCoinRepository(CoinsState.Loading)
        val vm = owner(coins = coins)
        vm.start()
        advanceTimeBy(100); runCurrent()
        val before = vm.uiState.value
        assertNull(before.coinTotal)
        coins.state.value = CoinsState.Ready(77)
        runCurrent()
        val after = vm.uiState.value
        assertEquals(77, after.coinTotal)
        assertSame(before.round, after.round)
        assertSame(before.history, after.history)
        assertEquals(before.interval, after.interval)
    }

    @Test fun theCoinClockOnlyRunsWhileTheRoundIsPlayed() = gameTest {
        val vm = owner(coin = { 0 })
        val id = vm.uiState.value.sessionId
        // Waiting before the first swipe does not count.
        advanceTimeBy(30_000); runCurrent()
        vm.start()
        advanceTimeBy(10_080); runCurrent()
        vm.pause(id)
        advanceTimeBy(60_000); runCurrent()
        vm.resume(id)
        advanceTimeBy(9_840); runCurrent()
        assertNull(vm.uiState.value.classic.goldCoin)
        advanceTimeBy(240); runCurrent()
        val coin = checkNotNull(vm.uiState.value.classic.goldCoin)
        assertEquals(28_000, coin.expiresAtMillis)

        // Its time left stands still while paused: 28,000 less the 20,160 ms played.
        fun left(fraction: Float) =
            coin.expiresAtMillis - vm.uiState.value.activeMillisAtPhase(fraction)
        assertEquals(7_840, left(0f))
        advanceTimeBy(120); runCurrent()
        vm.pause(id)
        assertEquals(7_720, left(vm.uiState.value.interval.fractionAt(currentTime)))
        advanceTimeBy(60_000); runCurrent()
        assertEquals(7_720, left(vm.uiState.value.interval.fractionAt(currentTime)))
        vm.resume(id)
        assertEquals(7_720, left(vm.uiState.value.interval.fractionAt(currentTime)))
        advanceTimeBy(7_560); runCurrent()
        assertNotNull(vm.uiState.value.classic.goldCoin)
        advanceTimeBy(240); runCurrent()
        assertNull(vm.uiState.value.classic.goldCoin)
    }

    @Test fun aMathRoundHasTheSameClockAndReportsItsCoins() = gameTest {
        val coins = FakeCoinRepository()
        val random = kotlin.random.Random(3)
        val vm = GameViewModel(MdasConfig.phone(MdasDifficulty.EASY),
            { main.dispatcher.scheduler.currentTime }, random::nextInt, random::nextInt, coins = coins,
            chooseCoin = { 0 })
        stores += ViewModelStore().apply { put("game", vm) }
        vm.setForegroundEligible(true)
        vm.turn(Direction.RIGHT, vm.uiState.value.sessionId)
        advanceTimeBy(20_160); runCurrent()
        assertEquals(GamePhase.RUNNING, vm.uiState.value.phase)
        assertEquals(28_000, checkNotNull(vm.uiState.value.mdas.goldCoin).expiresAtMillis)
        assertEquals(vm.uiState.value.mdas.coins, coins.added.sum())
    }
}
