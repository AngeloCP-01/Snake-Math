package com.acp.snakemath.core.ui.drawing

import com.acp.snakemath.core.game.ClassicEngine
import com.acp.snakemath.core.model.*
import org.junit.Assert.*
import org.junit.Test

class RenderHistoryTest {
    private val board = BoardSize(12, 16)
    private fun initial() = RenderHistoryReducer.reset(7, board,
        listOf(GridPoint(0, 8), GridPoint(11, 8), GridPoint(10, 8)))

    @Test fun safeWrappedCommitKeepsUnwrappedTravel() {
        val old = initial()
        assertEquals(listOf(10.5, 11.5, 12.5), old.visits.map { it.point.x })
        val next = RenderHistoryReducer.commit(old, PlannedMove(Direction.RIGHT, GridPoint(1, 8), false, false))
        assertEquals(13.5, next.visits.last().point.x, 1e-8)
        assertEquals(1L, next.tailOrdinal)
        assertEquals(0L, old.tailOrdinal)
    }
    @Test fun growthHoldsTailAndLethalAppendsNothing() {
        val old = initial()
        val grown = RenderHistoryReducer.commit(old, PlannedMove(Direction.RIGHT, GridPoint(1, 8), true, false))
        assertEquals(0L, grown.tailOrdinal)
        assertEquals(3L, grown.headOrdinal)
        assertSame(old, RenderHistoryReducer.commit(old, PlannedMove(Direction.UP, GridPoint(0, 7), false, true)))
    }
    @Test fun cricketCatchAndDeferredGrowthHoldTheSameTailOrdinal() {
        val cells = listOf(GridPoint(11, 8), GridPoint(10, 8), GridPoint(9, 8))
        val config = ClassicConfig(board, cells, Direction.RIGHT)
        val ready = ClassicEngine.create(config, enableCrickets = true) { 0 }
            .copy(cricketGroup = CricketGroup(listOf(Cricket(1, GridPoint(0, 8)))))
        val running = ClassicEngine.turn(ready, Direction.RIGHT)
        val noDraw: (Int) -> Int = { error("Unexpected draw") }
        val caught = ClassicEngine.tick(running, 240, noDraw, noDraw, noDraw)
        val grown = ClassicEngine.tick(caught, 480, noDraw, noDraw, noDraw)
        val initialHistory = RenderHistoryReducer.reset(7, board, cells)
        val catchHistory = RenderHistoryReducer.commit(initialHistory, checkNotNull(running.plannedMove))
        val growthHistory = RenderHistoryReducer.commit(catchHistory, checkNotNull(caught.plannedMove))

        assertEquals(0L, catchHistory.tailOrdinal)
        assertEquals(0L, growthHistory.tailOrdinal)
        assertEquals(3L, catchHistory.headOrdinal)
        assertEquals(4L, growthHistory.headOrdinal)
        assertEquals(13.5, growthHistory.visits.last().point.x, 1e-8)
        assertEquals(grown.snake.size.toLong(), growthHistory.headOrdinal - growthHistory.tailOrdinal + 1)
        assertEquals(20, grown.score)
    }
    @Test fun snapshotsOwnListsAndResetReplacesIdentity() {
        val cells = mutableListOf(GridPoint(2, 3), GridPoint(1, 3))
        val history = RenderHistoryReducer.reset(10, board, cells)
        cells.clear()
        assertEquals(2, history.visits.size)
        val visits = history.visits.toMutableList()
        val copied = RenderHistory(11, board, visits, 0, 1)
        visits.clear()
        assertEquals(2, copied.visits.size)
        assertEquals(12L, RenderHistoryReducer.reset(12, board, listOf(GridPoint(6, 3))).sessionId)
    }
    @Test fun longTravelRetainsOnlyVisibleRouteAndTailPredecessor() {
        var history = initial()
        repeat(10000) { i -> history = RenderHistoryReducer.commit(history,
            PlannedMove(Direction.RIGHT, GridPoint((i + 1) % 12, 8), false, false)) }
        assertEquals(4, history.visits.size)
        assertEquals(history.tailOrdinal - 1, history.visits.first().ordinal)
        assertEquals(10002L, history.headOrdinal)
    }
    @Test fun repeatedRouteLongerThanBoardAreaRetainsEveryVisit() {
        val cells = (0..300).map { GridPoint((11 - it % 12), 8) }
        val history = RenderHistoryReducer.reset(1, board, cells)
        assertEquals(301, history.visits.size)
        assertEquals(301, history.visits.map { it.ordinal }.distinct().size)
        assertEquals(300.0, history.visits.last().point.x - history.visits.first().point.x, 1e-8)
    }
}
