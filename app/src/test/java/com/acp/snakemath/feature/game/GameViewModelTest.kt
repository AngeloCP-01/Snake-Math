package com.acp.snakemath.feature.game

import androidx.lifecycle.ViewModelStore
import com.acp.snakemath.core.model.*
import com.acp.snakemath.core.ui.drawing.RoutePoint
import com.acp.snakemath.testutil.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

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
        choose: (Int) -> Int = { 0 }): GameViewModel {
        val owner = GameViewModel(config, clock, choose)
        stores += ViewModelStore().apply { put("game", owner) }
        owner.setForegroundEligible(true)
        return owner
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
