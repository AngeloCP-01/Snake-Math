package com.acp.snakemath.feature.game

import androidx.lifecycle.ViewModelStore
import com.acp.snakemath.core.model.*
import com.acp.snakemath.core.ui.drawing.RoutePoint
import com.acp.snakemath.data.repository.BestScoreRepository
import com.acp.snakemath.data.repository.BestScoresState
import com.acp.snakemath.testutil.FakeBestScoreRepository
import com.acp.snakemath.testutil.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import kotlin.random.Random

@OptIn(ExperimentalCoroutinesApi::class)
class GameViewModelTest {
    @get:Rule val main = MainDispatcherRule()
    private val stores = mutableListOf<ViewModelStore>()
    @After fun clearOwners() { stores.forEach { it.clear() } }
    private fun gameTest(body: suspend TestScope.() -> Unit) = runTest {
        try { body() } finally { stores.forEach { it.clear() } }
    }
    private fun owner(config: ClassicConfig = ClassicConfig.phone(),
        clock: () -> Long = { main.dispatcher.scheduler.currentTime },
        choose: (Int) -> Int = { 0 },
        enableCrickets: Boolean = false,
        chooseCricket: (Int) -> Int = { 0 },
        chooseHop: (Int) -> Int = { 0 },
        nextGrassSeed: () -> Long = { 11L },
        bestScores: BestScoreRepository? = null,
    ): GameViewModel = GameViewModel(config, clock, choose, enableCrickets = enableCrickets,
        chooseCricket = chooseCricket, chooseHop = chooseHop, nextGrassSeed = nextGrassSeed,
        bestScores = bestScores).startTestOwner()

    private fun GameViewModel.startTestOwner(): GameViewModel {
        stores += ViewModelStore().apply { put("game", this@startTestOwner) }
        setForegroundEligible(true)
        return this
    }
    private fun GameViewModel.start(direction: Direction = Direction.RIGHT) = turn(direction, uiState.value.sessionId)

    @Test fun readyWaitsForAcceptedSwipeOnBothProfiles() = gameTest {
        for (config in listOf(ClassicConfig.phone(), ClassicConfig.tablet())) {
            val vm = owner(config)
            val initial = vm.uiState.value
            val headX = if (config.board.columns == 12) 7 else 11
            assertEquals(listOf(GridPoint(headX, 8), GridPoint(headX - 1, 8), GridPoint(headX - 2, 8)), initial.classic.snake)
            assertEquals(GamePhase.READY, initial.phase)
            assertNull(initial.interval.startedAtMillis)
            assertNull(initial.classic.plannedMove)
            vm.start(Direction.LEFT)
            advanceTimeBy(1000); runCurrent()
            assertSame(initial, vm.uiState.value)
            vm.start()
            advanceTimeBy(239); runCurrent()
            assertEquals(initial.classic.snake, vm.uiState.value.classic.snake)
            advanceTimeBy(1); runCurrent()
            assertEquals(GridPoint(config.initialSnake.first().x + 1, 8), vm.uiState.value.classic.snake.first())
            assertEquals(0L, vm.uiState.value.interval.elapsedAt(currentTime))
            vm.leave(vm.uiState.value.sessionId)
        }
    }
    @Test fun pausePreservesRemainingIntervalAndQueue() = gameTest {
        val vm = owner(); vm.start(); vm.start(Direction.UP)
        advanceTimeBy(90); runCurrent()
        val before = vm.uiState.value
        val id = before.sessionId
        vm.pause(id)
        val paused = vm.uiState.value
        assertEquals(GamePhase.PAUSED, paused.phase)
        assertEquals(.375f, paused.interval.fractionAt(currentTime), 0f)
        assertSame(before.classic, paused.classic); assertSame(before.history, paused.history)
        vm.setForegroundEligible(false); advanceTimeBy(5000); runCurrent()
        vm.resume(id); assertEquals(GamePhase.PAUSED, vm.uiState.value.phase)
        vm.setForegroundEligible(true)
        assertEquals(GamePhase.PAUSED, vm.uiState.value.phase)
        vm.resume(id); advanceTimeBy(149); runCurrent()
        assertSame(before.classic, vm.uiState.value.classic)
        advanceTimeBy(1); runCurrent()
        assertEquals(GridPoint(8, 8), vm.uiState.value.classic.snake.first())
        assertEquals(Direction.UP, vm.uiState.value.classic.plannedMove!!.direction)
    }
    @Test fun pauseReadyResumesWithoutClock() = gameTest {
        val vm = owner(); val id = vm.uiState.value.sessionId
        vm.pause(id); vm.resume(id)
        assertEquals(GamePhase.READY, vm.uiState.value.phase)
        assertNull(vm.uiState.value.interval.startedAtMillis)
        advanceTimeBy(5000); runCurrent()
        assertEquals(GridPoint(7, 8), vm.uiState.value.classic.snake.first())
    }
    @Test fun lateWakeDoesNotCatchUp() = gameTest {
        var clock = 0L
        val vm = owner(clock = { clock }); vm.start(); runCurrent()
        clock = 5000; advanceTimeBy(240); runCurrent()
        assertEquals(GridPoint(8, 8), vm.uiState.value.classic.snake.first())
        assertEquals(5000L, vm.uiState.value.interval.startedAtMillis)
        clock = 5239; advanceTimeBy(239); runCurrent()
        assertEquals(GridPoint(8, 8), vm.uiState.value.classic.snake.first())
        clock = 5240; advanceTimeBy(1); runCurrent()
        assertEquals(GridPoint(9, 8), vm.uiState.value.classic.snake.first())
    }
    @Test fun idealTicksKeepCheckAndExpiryDeadlines() = gameTest {
        val vm = owner(enableCrickets = true)
        vm.start(Direction.LEFT)
        advanceTimeBy(20_000); runCurrent()
        assertEquals(0L, vm.uiState.value.activeMillisAt(currentTime))
        vm.start()

        advanceTimeBy(15_119); runCurrent()
        assertTrue(vm.uiState.value.classic.cricketGroup!!.crickets.isEmpty())
        advanceTimeBy(1); runCurrent()
        assertEquals(15_000L, vm.uiState.value.classic.cricketGroup!!.crickets.single().id)

        advanceTimeBy(10_079); runCurrent()
        assertEquals(1, vm.uiState.value.classic.cricketGroup!!.crickets.size)
        advanceTimeBy(1); runCurrent()
        assertTrue(vm.uiState.value.classic.cricketGroup!!.crickets.isEmpty())

        advanceTimeBy(4_799); runCurrent()
        assertTrue(vm.uiState.value.classic.cricketGroup!!.crickets.isEmpty())
        advanceTimeBy(1); runCurrent()
        assertEquals(30_000L, vm.uiState.value.classic.cricketGroup!!.crickets.single().id)
    }
    @Test fun pauseAcrossDeadline() = gameTest {
        val vm = owner(enableCrickets = true)
        val id = vm.uiState.value.sessionId
        vm.start()
        advanceTimeBy(14_950); runCurrent()
        vm.setForegroundEligible(false)
        val paused = vm.uiState.value
        advanceTimeBy(60_000); runCurrent()
        vm.resume(id)
        assertSame(paused, vm.uiState.value)
        assertEquals(14_950L, paused.activeMillisAt(currentTime))

        vm.setForegroundEligible(true)
        assertEquals(GamePhase.PAUSED, vm.uiState.value.phase)
        vm.resume(id); vm.resume(id)
        advanceTimeBy(169); runCurrent()
        assertTrue(vm.uiState.value.classic.cricketGroup!!.crickets.isEmpty())
        advanceTimeBy(1); runCurrent()
        assertEquals(15_120L, vm.uiState.value.activeMillisAt(currentTime))
        assertEquals(15_000L, vm.uiState.value.classic.cricketGroup!!.crickets.single().id)
        assertEquals(GridPoint(10, 8), vm.uiState.value.classic.snake.first())
    }
    @Test fun lateWakeDoesNotReplayChecks() = gameTest {
        var now = 0L
        var checkAndPlacementDraws = 0
        val vm = owner(clock = { now }, enableCrickets = true, chooseCricket = {
            checkAndPlacementDraws++
            0
        })
        vm.start(); runCurrent()
        now = 28_000L; advanceTimeBy(240); runCurrent()
        val skipped = vm.uiState.value
        assertEquals(0, checkAndPlacementDraws)
        assertEquals(28_000L, skipped.activeMillisAt(now))
        assertEquals(GridPoint(8, 8), skipped.classic.snake.first())
        assertEquals(240.0, skipped.grassTimeMillis(skipped.interval.fractionAt(now)), 0.0)
        assertTrue(skipped.classic.cricketGroup!!.crickets.isEmpty())

        now = 60_500L; advanceTimeBy(240); runCurrent()
        val appeared = vm.uiState.value
        assertEquals(GridPoint(9, 8), appeared.classic.snake.first())
        assertEquals(60_000L, appeared.classic.cricketGroup!!.crickets.single().id)
        assertEquals(3, checkAndPlacementDraws)
        now = 60_740L; advanceTimeBy(240); runCurrent()
        assertEquals(60_000L, vm.uiState.value.classic.cricketGroup!!.crickets.single().id)
        assertEquals(3, checkAndPlacementDraws)
    }
    @Test fun frozenHopSurvivesResume() = gameTest {
        var clockReads = 0
        val vm = owner(clock = { clockReads++; currentTime }, enableCrickets = true,
            chooseHop = { bound -> bound - 1 })
        val id = vm.uiState.value.sessionId
        vm.start()
        advanceTimeBy(15_210); runCurrent()
        val inFlight = vm.uiState.value
        val phaseZero = inFlight.classic.cricketGroup!!.crickets.single()
        assertEquals(0, phaseZero.hopStep)
        assertEquals(GridPoint(1, 0), phaseZero.source)
        assertEquals(GridPoint(2, 1), phaseZero.target)
        val grassBeforePause = inFlight.grassTimeMillis(inFlight.interval.fractionAt(currentTime))

        clockReads = 0
        vm.pause(id)
        assertEquals(1, clockReads)
        advanceTimeBy(5_000); runCurrent()
        val paused = vm.uiState.value
        assertSame(inFlight.classic, paused.classic)
        assertEquals(15_210L, paused.activeMillisAt(currentTime))
        assertEquals(15_210.0, grassBeforePause, 0.0)
        assertEquals(grassBeforePause, paused.grassTimeMillis(paused.interval.fractionAt(currentTime)), 0.0)

        clockReads = 0
        vm.resume(id); vm.resume(id)
        assertEquals(1, clockReads)
        val resumed = vm.uiState.value
        assertSame(paused.classic, resumed.classic)
        assertEquals(.375f, resumed.interval.fractionAt(currentTime), 0f)
        assertEquals(grassBeforePause, resumed.grassTimeMillis(resumed.interval.fractionAt(currentTime)), 0.0)
        advanceTimeBy(150); runCurrent()
        val phaseOne = vm.uiState.value.classic.cricketGroup!!.crickets.single()
        assertEquals(1, phaseOne.hopStep)
        assertEquals(phaseZero.target, phaseOne.target)
    }
    @Test fun retryClearsGrowthAndClock() = gameTest {
        var nextSeed = 11L
        val vm = owner(enableCrickets = true, nextGrassSeed = { nextSeed++ }, chooseCricket = { bound ->
            // At 15,120 ms the head is (10, 8). The next cell (11, 8) is free-cell ordinal 103.
            if (bound == 100) 0 else 103
        })
        val original = vm.uiState.value
        vm.start()
        advanceTimeBy(15_360); runCurrent()
        val grown = vm.uiState.value
        assertEquals(2, grown.classic.score)
        assertEquals(4, grown.classic.snake.size)
        assertEquals(1, grown.classic.pendingGrowth)
        assertEquals(11L, grown.grassSeed)
        assertEquals(original.classic.apple, grown.classic.apple)

        vm.restart(grown.sessionId)
        val fresh = vm.uiState.value
        assertEquals(GamePhase.READY, fresh.phase)
        assertEquals(0, fresh.classic.pendingGrowth)
        assertEquals(3, fresh.classic.snake.size)
        assertEquals(15_000L, fresh.classic.cricketGroup!!.nextCheckMillis)
        assertEquals(12L, fresh.grassSeed)
        assertEquals(0.0, fresh.grassTimeMillis(0f), 0.0)
        vm.turn(Direction.UP, grown.sessionId)
        vm.pause(grown.sessionId); vm.resume(grown.sessionId); vm.restart(grown.sessionId)
        advanceTimeBy(30_000); runCurrent()
        assertSame(fresh, vm.uiState.value)
        assertEquals(0L, fresh.activeMillisAt(currentTime))
        vm.start()
        advanceTimeBy(240); runCurrent()
        assertTrue(vm.uiState.value.classic.cricketGroup!!.crickets.isEmpty())
        assertEquals(240L, vm.uiState.value.activeMillisAt(currentTime))
    }
    @Test fun legacyOwnerDoesNotSpawn() = gameTest {
        val vm = GameViewModel(ClassicConfig.phone(), { currentTime }, { 0 }).startTestOwner()
        vm.start()
        advanceTimeBy(30_000); runCurrent()
        assertEquals(GamePhase.RUNNING, vm.uiState.value.phase)
        assertNull(vm.uiState.value.classic.cricketGroup)
        assertNull(vm.uiState.value.grassSeed)
    }
    @Test fun clearancePreventsUpcomingCricketPublication() = gameTest {
        val vm = owner(enableCrickets = true)
        vm.start()
        advanceTimeBy(15_119); runCurrent()
        stores.last().clear()
        val cleared = vm.uiState.value
        advanceTimeBy(60_000); runCurrent()
        assertSame(cleared, vm.uiState.value)
        assertTrue(cleared.classic.cricketGroup!!.crickets.isEmpty())
    }
    @Test fun slowCollectionCommitStartsNextIntervalAfterTransitionWork() = gameTest {
        var clock = 0L
        var selections = 0
        val vm = owner(clock = { clock }, choose = {
            if (selections++ == 0) 101 else { clock = 1000L; 0 }
        })
        vm.start(); runCurrent()
        clock = 240L; advanceTimeBy(240); runCurrent()
        assertEquals("A slow collection must still commit only one cell", GridPoint(8, 8),
            vm.uiState.value.classic.snake.first())
        assertEquals(10, vm.uiState.value.classic.score)
        assertEquals(1000L, vm.uiState.value.interval.startedAtMillis)
        clock = 1239L; advanceTimeBy(239); runCurrent()
        assertEquals(GridPoint(8, 8), vm.uiState.value.classic.snake.first())
        clock = 1240L; advanceTimeBy(1); runCurrent()
        assertEquals(GridPoint(9, 8), vm.uiState.value.classic.snake.first())
    }
    private class TestClock(var now: Long = 0L)
    /** Wakes the loop so that the pending move is committed [late] ms after it was due. */
    private fun TestScope.commitLate(vm: GameViewModel, clock: TestClock, late: Long) {
        val due = checkNotNull(vm.uiState.value.interval.startedAtMillis) + 240
        val wait = due - clock.now
        clock.now = due + late
        advanceTimeBy(wait); runCurrent()
    }

    @Test fun shortDelaysDoNotAddUp() = gameTest {
        val clock = TestClock()
        val vm = owner(clock = { clock.now }); vm.start(); runCurrent()
        for (move in 1..40) {
            commitLate(vm, clock, 35)
            val state = vm.uiState.value
            assertEquals("Head after move $move", GridPoint((7 + move) % 12, 8), state.classic.snake.first())
            assertEquals("Start after move $move", 240L * move, state.interval.startedAtMillis)
            assertEquals("Active time after move $move", clock.now, state.activeMillisAt(clock.now))
        }
    }
    @Test fun slowRulesCountAsDelay() = gameTest {
        var clock = 0L
        var selections = 0
        val vm = owner(clock = { clock }, choose = {
            if (selections++ == 0) 101 else { clock = 275L; 0 }
        })
        vm.start(); runCurrent()
        clock = 240L; advanceTimeBy(240); runCurrent()
        assertEquals(GridPoint(8, 8), vm.uiState.value.classic.snake.first())
        assertEquals(10, vm.uiState.value.classic.score)
        assertEquals(240L, vm.uiState.value.interval.startedAtMillis)
    }
    @Test fun movesNeverRush() = gameTest {
        val clock = TestClock()
        val vm = owner(clock = { clock.now }); vm.start(); runCurrent()
        val random = Random(28)
        val delays = List(500) { random.nextLong(0, 401) }
        val commits = mutableListOf<Long>()
        for (late in delays) {
            commitLate(vm, clock, late)
            // A second move in the same wake is a second commit at the same time.
            while (commits.size < vm.uiState.value.history.headOrdinal - 2) commits += clock.now
        }
        for (i in 1 until commits.size) {
            val gap = commits[i] - commits[i - 1]
            assertTrue("Gap before move ${i + 1} is $gap ms", gap >= 180)
        }
        for (i in commits.indices) for (j in i + 1 until commits.size) {
            val between = commits[j] - commits[i]
            assertTrue("Moves ${i + 1} to ${j + 1} took $between ms", between >= 240L * (j - i) - 60)
        }
        for (i in 0 until commits.size - 1) if (delays[i] > 60) {
            assertTrue("Short move after a delay of ${delays[i]} ms", commits[i + 1] - commits[i] >= 240)
        }
        assertEquals(500, commits.size)
    }
    @Test fun motionFollowsRealTime() = gameTest {
        val clock = TestClock()
        val vm = owner(clock = { clock.now }); vm.start(); runCurrent()
        commitLate(vm, clock, 35)
        val state = vm.uiState.value
        assertEquals(275.0, state.grassTimeMillis(state.interval.fractionAt(275)), 0.01)
    }
    @Test fun pauseAfterAShortDelayKeepsTime() = gameTest {
        val clock = TestClock()
        val vm = owner(clock = { clock.now }); vm.start(); runCurrent()
        val id = vm.uiState.value.sessionId
        commitLate(vm, clock, 35)
        clock.now = 330; vm.pause(id)
        val paused = vm.uiState.value
        assertEquals(.375f, paused.interval.fractionAt(clock.now), 0f)
        assertEquals(330L, paused.activeMillisAt(clock.now))
        clock.now = 5330; vm.resume(id); runCurrent()
        clock.now = 5479; advanceTimeBy(149); runCurrent()
        assertEquals(GridPoint(8, 8), vm.uiState.value.classic.snake.first())
        clock.now = 5480; advanceTimeBy(1); runCurrent()
        assertEquals(GridPoint(9, 8), vm.uiState.value.classic.snake.first())
        assertEquals(480L, vm.uiState.value.activeMillisAt(clock.now))
    }
    @Test fun overduePauseGivesNoShortMove() = gameTest {
        var clock = 0L
        val vm = owner(clock = { clock }); vm.start(); runCurrent()
        val id = vm.uiState.value.sessionId
        clock = 340L; vm.pause(id)
        clock = 1000L; vm.resume(id); runCurrent()
        assertEquals(GridPoint(8, 8), vm.uiState.value.classic.snake.first())
        assertEquals(1000L, vm.uiState.value.interval.startedAtMillis)
        clock = 1239L; advanceTimeBy(239); runCurrent()
        assertEquals(GridPoint(8, 8), vm.uiState.value.classic.snake.first())
        clock = 1240L; advanceTimeBy(1); runCurrent()
        assertEquals(GridPoint(9, 8), vm.uiState.value.classic.snake.first())
    }
    @Test fun restartRejectsOldSessionCommands() = gameTest {
        val vm = owner(); vm.start(); advanceTimeBy(90); runCurrent()
        val old = vm.uiState.value.sessionId
        vm.restart(old)
        val fresh = vm.uiState.value
        assertNotEquals(old, fresh.sessionId)
        vm.turn(Direction.UP, old); vm.pause(old); vm.resume(old); vm.restart(old)
        assertFalse(vm.leave(old))
        advanceTimeBy(1000); runCurrent()
        assertSame(fresh, vm.uiState.value)
        assertEquals(GamePhase.READY, fresh.phase)
        assertTrue(fresh.firstInterval); assertEquals(0, fresh.classic.score)
        assertTrue(fresh.classic.pendingTurns.isEmpty())
        assertEquals(fresh.sessionId, fresh.history.sessionId)
    }
    @Test fun restartAfterGrowthRestoresThreeCellsAndNewHistoryOnBothProfiles() = gameTest {
        for (config in listOf(ClassicConfig.phone(), ClassicConfig.tablet())) {
            // Row-major free-cell ordinal of the cell immediately right of the
            // default head, independently pinned for each three-cell profile.
            var selections = 0
            val vm = owner(config, choose = { if (selections++ == 0) {
                if (config.board.columns == 12) 101 else 169
            } else 0 })
            val original = vm.uiState.value
            vm.start(); advanceTimeBy(240); runCurrent()
            val grown = vm.uiState.value
            assertEquals(10, grown.classic.score)
            assertEquals(4, grown.classic.snake.size)
            vm.start(Direction.UP)
            vm.pause(grown.sessionId)
            vm.restart(grown.sessionId)
            val fresh = vm.uiState.value
            assertEquals(original.classic.snake, fresh.classic.snake)
            assertEquals(3, fresh.classic.snake.size)
            assertEquals(0, fresh.classic.score)
            assertEquals(GamePhase.READY, fresh.phase)
            assertTrue(fresh.classic.pendingTurns.isEmpty())
            assertNotEquals(grown.sessionId, fresh.sessionId)
            assertNotSame(grown.history, fresh.history)
            assertEquals(fresh.sessionId, fresh.history.sessionId)
            assertEquals(2L, fresh.history.headOrdinal)
            assertEquals(0L, fresh.history.tailOrdinal)
            assertTrue(fresh.firstInterval)
            assertEquals(0L, fresh.interval.elapsedAt(currentTime))
            assertNull(fresh.interval.startedAtMillis)
            vm.restart(grown.sessionId); vm.turn(Direction.DOWN, grown.sessionId)
            advanceTimeBy(1000); runCurrent()
            assertSame(fresh, vm.uiState.value)
            vm.leave(fresh.sessionId)
        }
    }
    @Test fun resultsRetryAfterGrowthRestoresDefaultPoseOnBothProfiles() = gameTest {
        for (config in listOf(ClassicConfig.phone(), ClassicConfig.tablet())) {
            val choices = if (config.board.columns == 12) listOf(101, 92, 91, 0) else listOf(169, 152, 151, 0)
            var selection = 0
            val vm = owner(config, choose = { choices.getOrElse(selection++) { 0 } })
            val original = vm.uiState.value
            vm.start(); vm.start(Direction.UP)
            advanceTimeBy(240); runCurrent(); vm.start(Direction.LEFT)
            advanceTimeBy(240); runCurrent(); vm.start(Direction.DOWN)
            advanceTimeBy(480); runCurrent()
            val terminal = vm.uiState.value
            assertEquals(GamePhase.GAME_OVER, terminal.phase)
            assertEquals(30, terminal.classic.score)
            assertEquals(6, terminal.classic.snake.size)
            vm.restart(terminal.sessionId)
            val fresh = vm.uiState.value
            assertEquals(original.classic.snake, fresh.classic.snake)
            assertEquals(3, fresh.classic.snake.size)
            assertEquals(GamePhase.READY, fresh.phase)
            assertEquals(0, fresh.classic.score)
            assertTrue(fresh.classic.pendingTurns.isEmpty())
            assertNull(fresh.classic.plannedMove)
            assertNull(fresh.interval.startedAtMillis)
            assertTrue(fresh.firstInterval)
            assertNotEquals(terminal.sessionId, fresh.sessionId)
            assertNotSame(terminal.history, fresh.history)
            assertEquals(2L, fresh.history.headOrdinal)
            vm.restart(terminal.sessionId)
            advanceTimeBy(1000); runCurrent()
            assertSame(fresh, vm.uiState.value)
            vm.leave(fresh.sessionId)
        }
    }
    @Test fun leaveRejectsQueuedTicksAndActions() = gameTest {
        val vm = owner(); vm.start(); runCurrent()
        val id = vm.uiState.value.sessionId
        assertTrue(vm.leave(id)); val left = vm.uiState.value
        assertFalse(vm.leave(id))
        vm.turn(Direction.UP, id); vm.resume(id); vm.restart(id); vm.setForegroundEligible(true)
        advanceTimeBy(5000); runCurrent()
        assertSame(left, vm.uiState.value)
    }
    @Test fun repeatedResumeHasOneLoop() = gameTest {
        val vm = owner(); vm.start(); advanceTimeBy(90); runCurrent()
        val id = vm.uiState.value.sessionId
        vm.pause(id); vm.resume(id); vm.resume(id)
        advanceTimeBy(150); runCurrent()
        assertEquals(GridPoint(8, 8), vm.uiState.value.classic.snake.first())
        advanceTimeBy(240); runCurrent()
        assertEquals(GridPoint(9, 8), vm.uiState.value.classic.snake.first())
    }
    @Test fun clearingOwnerCancelsLoop() = gameTest {
        val vm = owner(); vm.start(); runCurrent(); stores.last().clear()
        val cleared = vm.uiState.value
        advanceTimeBy(1000); runCurrent()
        assertSame(cleared, vm.uiState.value)
    }
    @Test fun lateTurnKeepsCurrentPlanAndHistory() = gameTest {
        val vm = owner(); vm.start(Direction.UP); advanceTimeBy(90); runCurrent()
        val before = vm.uiState.value
        vm.start(Direction.LEFT)
        assertSame(before.history, vm.uiState.value.history)
        assertSame(before.interval, vm.uiState.value.interval)
        assertTrue(vm.uiState.value.firstInterval)
        assertEquals(Direction.UP, vm.uiState.value.classic.plannedMove!!.direction)
        advanceTimeBy(150); runCurrent()
        val after = vm.uiState.value
        assertEquals(GridPoint(7, 7), after.classic.snake.first())
        assertEquals(RoutePoint(7.5, 7.5), after.history.visits.last().point)
        assertEquals(Direction.LEFT, after.classic.plannedMove!!.direction)
        assertFalse(after.firstInterval)
        assertEquals(0L, after.interval.elapsedAt(currentTime))
    }
    @Test fun growthMovesHeadAndHoldsTail() = gameTest {
        val vm = owner(choose = { 101 }); vm.start()
        val before = vm.uiState.value.history
        advanceTimeBy(240); runCurrent()
        val after = vm.uiState.value
        assertEquals(10, after.classic.score); assertEquals(4, after.classic.snake.size)
        assertEquals(before.tailOrdinal, after.history.tailOrdinal)
        assertEquals(before.headOrdinal + 1, after.history.headOrdinal)
    }
    @Test fun lethalMoveKeepsLastValidBoard() = gameTest {
        val config = ClassicConfig(BoardSize(4, 4), listOf(GridPoint(1,1), GridPoint(0,1),
            GridPoint(0,0), GridPoint(1,0), GridPoint(2,0), GridPoint(2,1)), Direction.RIGHT)
        val vm = owner(config); vm.start(Direction.UP)
        val before = vm.uiState.value
        advanceTimeBy(240); runCurrent()
        val after = vm.uiState.value
        assertEquals(GamePhase.GAME_OVER, after.phase)
        assertEquals(before.classic.snake, after.classic.snake)
        assertSame(before.history, after.history)
        advanceTimeBy(2000); runCurrent(); assertSame(after, vm.uiState.value)
    }
    @Test fun completionPublishesResultsWithoutApple() = gameTest {
        val config = ClassicConfig(BoardSize(3,3), listOf(GridPoint(1,0), GridPoint(0,0),
            GridPoint(0,1), GridPoint(0,2), GridPoint(1,2), GridPoint(2,2), GridPoint(2,1), GridPoint(1,1)), Direction.RIGHT)
        val vm = owner(config); vm.start(); advanceTimeBy(240); runCurrent()
        val after = vm.uiState.value
        assertEquals(GamePhase.COMPLETED, after.phase)
        assertEquals(10, after.classic.score); assertNull(after.classic.apple)
        assertEquals(RoutePoint(2.5, .5), after.history.visits.last().point)
    }
    /** Free-cell choice 101 puts the apple directly ahead of the default phone snake. */
    private fun oneAppleAhead(): (Int) -> Int {
        var selection = 0
        return { if (selection++ == 0) 101 else 0 }
    }

    @Test fun scoreIncreaseIsSubmittedOnce() = gameTest {
        val scores = FakeBestScoreRepository()
        val vm = owner(choose = oneAppleAhead(), bestScores = scores)
        vm.start(); advanceTimeBy(240); runCurrent()
        assertEquals(listOf(GameMode.CLASSIC to 10), scores.submissions)
        assertEquals(10, vm.uiState.value.best)
        advanceTimeBy(240); runCurrent()
        assertEquals(listOf(GameMode.CLASSIC to 10), scores.submissions)
    }
    @Test fun lowerScoreKeepsTheSavedBest() = gameTest {
        val scores = FakeBestScoreRepository(BestScoresState.Ready(BestScores(classic = 500)))
        val vm = owner(choose = oneAppleAhead(), bestScores = scores)
        assertEquals(500, vm.uiState.value.best)
        vm.start(); advanceTimeBy(240); runCurrent()
        assertEquals(10, vm.uiState.value.classic.score)
        assertEquals(500, vm.uiState.value.best)
    }
    @Test fun gameOverKeepsEverySubmittedScore() = gameTest {
        val scores = FakeBestScoreRepository()
        val choices = listOf(101, 92, 91, 0)
        var selection = 0
        val vm = owner(choose = { choices.getOrElse(selection++) { 0 } }, bestScores = scores)
        vm.start(); vm.start(Direction.UP)
        advanceTimeBy(240); runCurrent(); vm.start(Direction.LEFT)
        advanceTimeBy(240); runCurrent(); vm.start(Direction.DOWN)
        advanceTimeBy(480); runCurrent()
        assertEquals(GamePhase.GAME_OVER, vm.uiState.value.phase)
        assertEquals(listOf(10, 20, 30).map { GameMode.CLASSIC to it }, scores.submissions)
        assertEquals(30, vm.uiState.value.best)
        vm.restart(vm.uiState.value.sessionId)
        assertEquals(0, vm.uiState.value.classic.score)
        assertEquals(30, vm.uiState.value.best)
    }
    @Test fun completedBoardSubmitsItsFinalScore() = gameTest {
        val scores = FakeBestScoreRepository()
        val config = ClassicConfig(BoardSize(3,3), listOf(GridPoint(1,0), GridPoint(0,0),
            GridPoint(0,1), GridPoint(0,2), GridPoint(1,2), GridPoint(2,2), GridPoint(2,1), GridPoint(1,1)), Direction.RIGHT)
        val vm = owner(config, bestScores = scores); vm.start(); advanceTimeBy(240); runCurrent()
        assertEquals(GamePhase.COMPLETED, vm.uiState.value.phase)
        assertEquals(listOf(GameMode.CLASSIC to 10), scores.submissions)
        assertEquals(10, vm.uiState.value.best)
    }
    @Test fun leavingKeepsTheScoreAlreadySubmitted() = gameTest {
        val scores = FakeBestScoreRepository()
        val vm = owner(choose = oneAppleAhead(), bestScores = scores)
        vm.start(); advanceTimeBy(240); runCurrent()
        assertTrue(vm.leave(vm.uiState.value.sessionId))
        advanceTimeBy(1000); runCurrent()
        assertEquals(listOf(GameMode.CLASSIC to 10), scores.submissions)
    }
    @Test fun bestLoadedDuringAMoveDoesNotDisturbIt() = gameTest {
        val scores = FakeBestScoreRepository(BestScoresState.Loading)
        val vm = owner(bestScores = scores); vm.start()
        advanceTimeBy(90); runCurrent()
        val before = vm.uiState.value
        assertNull(before.best)
        scores.state.value = BestScoresState.Ready(BestScores(classic = 40))
        runCurrent()
        val loaded = vm.uiState.value
        assertEquals(40, loaded.best)
        assertSame(before.classic, loaded.classic)
        assertSame(before.history, loaded.history)
        assertEquals(before.interval, loaded.interval)
        advanceTimeBy(149); runCurrent()
        assertSame(before.classic, vm.uiState.value.classic)
        advanceTimeBy(1); runCurrent()
        assertEquals(GridPoint(8, 8), vm.uiState.value.classic.snake.first())
    }
    @Test fun oldBestIsTheSavedScoreFromBeforeTheRound() = gameTest {
        val scores = FakeBestScoreRepository(BestScoresState.Ready(BestScores(classic = 5, mdas = 900)))
        val vm = owner(choose = oneAppleAhead(), bestScores = scores)
        assertEquals(5, vm.uiState.value.previousBest)
        vm.start(); advanceTimeBy(240); runCurrent()
        assertEquals(10, vm.uiState.value.best)
        assertEquals(5, vm.uiState.value.previousBest)
        assertEquals(5, vm.uiState.value.beatenBest)
    }
    @Test fun scoresThatLoadBeforeTheFirstPointGiveTheOldBest() = gameTest {
        val scores = FakeBestScoreRepository(BestScoresState.Loading)
        val vm = owner(choose = oneAppleAhead(), bestScores = scores)
        assertNull(vm.uiState.value.previousBest)
        vm.start(); advanceTimeBy(90); runCurrent()
        scores.state.value = BestScoresState.Ready(BestScores(classic = 40))
        runCurrent()
        assertEquals(40, vm.uiState.value.previousBest)
        advanceTimeBy(150); runCurrent()
        assertEquals(10, vm.uiState.value.classic.score)
        assertEquals(40, vm.uiState.value.previousBest)
    }
    @Test fun scoresThatLoadAfterAPointLeaveTheOldBestUnknown() = gameTest {
        val scores = FakeBestScoreRepository(BestScoresState.Loading)
        val vm = owner(choose = oneAppleAhead(), bestScores = scores)
        vm.start(); advanceTimeBy(240); runCurrent()
        assertEquals(10, vm.uiState.value.classic.score)
        // As the repository does it: the file's score raised to what this round submitted.
        scores.state.value = BestScoresState.Ready(BestScores(classic = 10))
        runCurrent()
        assertEquals(10, vm.uiState.value.best)
        assertNull(vm.uiState.value.previousBest)
        assertNull(vm.uiState.value.beatenBest)
    }
    @Test fun unreadableScoresGiveNoOldBest() = gameTest {
        val vm = owner(choose = oneAppleAhead(), bestScores = FakeBestScoreRepository(BestScoresState.Unavailable))
        vm.start(); advanceTimeBy(240); runCurrent()
        assertNull(vm.uiState.value.previousBest)
        assertNull(vm.uiState.value.beatenBest)
    }
    @Test fun restartTakesTheOldBestAgain() = gameTest {
        val scores = FakeBestScoreRepository(BestScoresState.Ready(BestScores(classic = 5)))
        val vm = owner(choose = oneAppleAhead(), bestScores = scores)
        vm.start(); advanceTimeBy(240); runCurrent()
        vm.restart(vm.uiState.value.sessionId)
        assertEquals(10, vm.uiState.value.previousBest)
        assertNull(vm.uiState.value.beatenBest)
    }
    @Test fun onlyAHigherScoreThanAKnownOldBestBeatsIt() = gameTest {
        val state = owner().uiState.value
        fun beaten(old: Int?, score: Int) =
            state.copy(round = state.classic.copy(score = score), previousBest = old).beatenBest
        assertEquals(120, beaten(120, 150))
        assertNull("A tie is not a new best", beaten(120, 120))
        assertNull(beaten(120, 80))
        assertNull("Unknown is not beaten", beaten(null, 150))
        assertNull(beaten(0, 0))
        assertEquals("The first best score", 0, beaten(0, 10))
    }
    @Test fun wrapHistoryAdvancesWithoutReset() = gameTest {
        val vm = owner(); vm.start(); advanceTimeBy(1200); runCurrent()
        val after = vm.uiState.value
        assertEquals(GridPoint(0, 8), after.classic.snake.first())
        assertEquals(RoutePoint(12.5, 8.5), after.history.visits.last().point)
        assertEquals(7L, after.history.headOrdinal)
    }
    @Test fun obsoleteLifecycleAttachmentCannotPauseReplacement() = gameTest {
        val vm = owner()
        val old = vm.attachForegroundOwner()
        old(true); vm.resume(vm.uiState.value.sessionId); vm.start()
        advanceTimeBy(90); runCurrent()
        val current = vm.attachForegroundOwner()
        current(true)
        assertEquals(GamePhase.PAUSED,vm.uiState.value.phase)
        vm.resume(vm.uiState.value.sessionId)
        old(false)
        assertEquals(GamePhase.RUNNING,vm.uiState.value.phase)
        assertTrue(vm.uiState.value.foregroundEligible)
    }
}
