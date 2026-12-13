package com.acp.snakemath.core.ui.drawing

import com.acp.snakemath.core.game.ClassicEngine
import com.acp.snakemath.core.model.BoardSize
import com.acp.snakemath.core.model.ClassicConfig
import com.acp.snakemath.core.model.Direction
import com.acp.snakemath.core.model.GridPoint
import com.acp.snakemath.feature.game.GameInterval
import com.acp.snakemath.feature.game.GamePhase
import com.acp.snakemath.feature.game.GameUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ClassicTraceFactsTest {
    private val board = BoardSize(12, 16)

    @Test fun acceptedRunningTurnsTargetThePlanAfterAlreadyScheduledTurns() {
        val before = start(5)
        val running = before.copy(history = rebaseToForty(before.history))
        val one = running.copy(classic = ClassicEngine.turn(running.classic, Direction.RIGHT))
        val two = one.copy(classic = ClassicEngine.turn(one.classic, Direction.DOWN))
        val first = ClassicTraceFacts.swipeOutcome(running, Direction.RIGHT, one.classic)
        val second = ClassicTraceFacts.swipeOutcome(one, Direction.DOWN, two.classic)
        assertEquals(41L, first.affectedPlan)
        assertEquals(42L, second.affectedPlan)
        assertEquals(0, first.queueDepth)
        assertEquals(1, second.queueDepth)
        assertEquals("queued", first.outcome)
        assertEquals("queued", second.outcome)
        assertNull(ClassicTraceFacts.swipeOutcome(running, Direction.DOWN, running.classic).affectedPlan)
        assertNull(ClassicTraceFacts.swipeOutcome(two, Direction.LEFT, two.classic).affectedPlan)
    }

    @Test fun readyAndRejectedSwipesHaveSeparateOutcomes() {
        val ready = ready(5)
        val started = ClassicEngine.turn(ready.classic, Direction.RIGHT)
        val accepted = ClassicTraceFacts.swipeOutcome(ready, Direction.RIGHT, started)
        assertEquals("ready", accepted.outcome)
        assertEquals(ready.history.headOrdinal, accepted.affectedPlan)
        val rejected = ClassicTraceFacts.swipeOutcome(ready, Direction.DOWN, ready.classic)
        assertEquals("rejected", rejected.outcome)
        assertNull(rejected.affectedPlan)
    }

    private fun rebaseToForty(history: RenderHistory): RenderHistory {
        val delta = 40 - history.headOrdinal
        return RenderHistory(history.sessionId, history.board,
            history.visits.map { it.copy(ordinal = it.ordinal + delta) },
            history.tailOrdinal + delta, 40)
    }

    @Test fun straightHeadWrapUsesTheSelectedPlanAndExecutedOrdinals() {
        val before = start(0)
        val plan = checkNotNull(ClassicTraceFacts.plan(before))
        val move = checkNotNull(ClassicTraceFacts.commit(before, tick(before)))

        assertEquals(7L, plan.session)
        assertEquals(10L, plan.head)
        assertEquals(Direction.UP, plan.direction)
        assertEquals(11, plan.length)
        assertFalse(plan.turn)
        assertTrue(plan.headWrap)
        assertEquals(plan, move.plan)
        assertEquals(11L, move.head)
        assertEquals(11, move.length)
        assertTrue(move.headWrap)
        assertFalse(move.tailWrap)
    }

    @Test fun perpendicularInteriorTurnHasNoCrossing() {
        val before = start(5, applied = Direction.RIGHT)
        val move = checkNotNull(ClassicTraceFacts.commit(before, tick(before)))

        assertEquals(Direction.RIGHT, move.plan.direction)
        assertTrue(move.plan.turn)
        assertFalse(move.plan.headWrap)
        assertFalse(move.headWrap)
        assertFalse(move.tailWrap)
    }

    @Test fun turnAfterCrossingDoesNotReportAnotherLogicalWrap() {
        val first = start(0)
        val queued = first.copy(classic = ClassicEngine.turn(first.classic, Direction.RIGHT))
        assertEquals(ClassicTraceFacts.plan(first), ClassicTraceFacts.plan(queued))
        val before = tick(queued)
        assertEquals(GridPoint(6, 15), before.classic.snake.first())
        assertEquals(0.5, before.history.visits.dropLast(1).last().point.y, 0.0)
        assertEquals(-0.5, before.history.visits.last().point.y, 0.0)

        val move = checkNotNull(ClassicTraceFacts.commit(before, tick(before)))
        assertTrue(move.plan.turn)
        assertFalse(move.headWrap)
        assertFalse(move.tailWrap)
    }

    @Test fun tailCanCrossWhileHeadStaysOnTheSameSide() {
        val before = start(6, tailY = 0)
        val move = checkNotNull(ClassicTraceFacts.commit(before, tick(before)))

        assertFalse(move.headWrap)
        assertTrue(move.tailWrap)
    }

    @Test fun growthHoldsTheTailEvenIfItsNextVisitCrosses() {
        val before = start(6, tailY = 0, apple = GridPoint(6, 5))
        val after = tick(before)
        val move = checkNotNull(ClassicTraceFacts.commit(before, after))

        assertEquals(12, move.length)
        assertEquals(before.history.tailOrdinal, after.history.tailOrdinal)
        assertFalse(move.tailWrap)
    }

    @Test fun rejectedInputHasNoPlanActivationOrCommittedMove() {
        val running = start(5)
        val rejected = running.copy(classic = ClassicEngine.turn(running.classic, Direction.DOWN))
        assertEquals(ClassicTraceFacts.plan(running), ClassicTraceFacts.plan(rejected))
        assertNull(ClassicTraceFacts.commit(running, rejected))

        val ready = ready(5)
        val rejectedStart = ready.copy(classic = ClassicEngine.turn(ready.classic, Direction.DOWN))
        assertNull(ClassicTraceFacts.plan(rejectedStart))
        assertNull(ClassicTraceFacts.commit(ready, rejectedStart))
    }

    private fun start(headY: Int, tailY: Int = (headY + 10) % 16,
        apple: GridPoint = GridPoint(0, 8), applied: Direction = Direction.UP): GameUiState {
        val ready = ready(headY, tailY, apple)
        return ready.copy(classic = ClassicEngine.turn(ready.classic, applied), phase = GamePhase.RUNNING)
    }

    private fun ready(headY: Int, tailY: Int = (headY + 10) % 16,
        apple: GridPoint = GridPoint(0, 8)): GameUiState {
        val snake = List(11) { GridPoint(6, (headY + it) % 16) }
        assertEquals(tailY, snake.last().y)
        val appleIndex = (0 until 192).map { GridPoint(it % 12, it / 12) }
            .filterNot(snake::contains).indexOf(apple)
        val classic = ClassicEngine.create(ClassicConfig(board, snake, Direction.UP)) { appleIndex }
        return GameUiState(7, classic, GamePhase.READY, RenderHistoryReducer.reset(7, board, snake),
            true, GameInterval(240, 0, null), true)
    }

    private fun tick(state: GameUiState): GameUiState = state.copy(
        classic = ClassicEngine.tick(state.classic) { 0 },
        history = RenderHistoryReducer.commit(state.history, checkNotNull(state.classic.plannedMove)),
        firstInterval = false,
    )
}
