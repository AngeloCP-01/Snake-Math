package com.acp.snakemath.core.ui.drawing

import com.acp.snakemath.core.game.ClassicEngine
import com.acp.snakemath.core.model.*
import org.junit.Assert.*
import org.junit.Test

class ClassicRenderAdapterTest {
    @Test fun queuedInputCannotChangeActivePresentationPlan() {
        val ready = ClassicEngine.create(ClassicConfig.phone()) { 0 }
        val history = RenderHistoryReducer.reset(1, ready.config.board, ready.snake)
        assertNull(ClassicRenderAdapter.pose(ready, history, true).plannedMove)
        val running = ClassicEngine.turn(ready, Direction.RIGHT)
        val queued = ClassicEngine.turn(running, Direction.UP)
        val pose = ClassicRenderAdapter.pose(queued, history, true)
        assertEquals(running.plannedMove, pose.plannedMove)
        assertEquals(Direction.RIGHT, pose.committedHeading)
        assertSame(history, pose.history)
        assertEquals(ready.snake, queued.snake)
        assertEquals(0, queued.score)
        assertEquals(ready.apple, queued.apple)
    }
    @Test fun terminalRetainsAttemptedHeadingAndLastValidBody() {
        val config = ClassicConfig(BoardSize(12, 16), listOf(GridPoint(2, 2), GridPoint(1, 2),
            GridPoint(1, 1), GridPoint(2, 1), GridPoint(3, 1), GridPoint(3, 2)), Direction.RIGHT)
        val ready = ClassicEngine.create(config) { 0 }
        val running = ClassicEngine.turn(ready, Direction.UP)
        assertTrue(running.plannedMove!!.hitsBody)
        val terminal = ClassicEngine.tick(running) { error("No spawn") }
        val history = RenderHistoryReducer.reset(2, config.board, terminal.snake)
        val pose = ClassicRenderAdapter.pose(terminal, history, false)
        assertNull(pose.plannedMove)
        assertEquals(Direction.UP, pose.committedHeading)
        assertEquals(ready.snake, terminal.snake)
    }
}
