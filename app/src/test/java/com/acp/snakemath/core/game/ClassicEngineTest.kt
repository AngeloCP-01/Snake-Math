package com.acp.snakemath.core.game

import com.acp.snakemath.core.model.*
import org.junit.Assert.*
import org.junit.Test

class ClassicEngineTest {
    private val noAppleNeeded: (Int) -> Int = { error("No new apple needed") }

    @Test fun createStartsReadyWithOneApple() {
        for (config in listOf(ClassicConfig.phone(), ClassicConfig.tablet())) {
            var calls = 0
            val state = ClassicEngine.create(config) { count ->
                calls++
                assertEquals(config.board.columns * config.board.rows - 3, count)
                0
            }
            assertSame(config, state.config)
            assertEquals(config.initialSnake, state.snake)
            assertEquals(Direction.RIGHT, state.direction)
            assertEquals(GridPoint(0, 0), state.apple)
            assertEquals(0, state.score)
            assertEquals(ClassicStatus.READY, state.status)
            assertNull(state.plannedMove)
            assertTrue(state.pendingTurns.isEmpty())
            assertEquals(1, calls)
        }
    }

    @Test fun callerListsCannotRewriteCreatedRoundOrSnapshot() {
        val snake = mutableListOf(GridPoint(1, 1), GridPoint(0, 1))
        val config = ClassicConfig(BoardSize(4, 4), snake, Direction.RIGHT)
        val created = ClassicEngine.create(config) { 0 }
        val turns = mutableListOf(Direction.UP)
        val snapshot = ClassicState(config, snake, Direction.RIGHT, turns, GridPoint(0, 0), 0,
            ClassicStatus.RUNNING, PlannedMove(Direction.RIGHT, GridPoint(2, 1), false, false))
        snake.clear()
        turns.clear()
        assertEquals(listOf(GridPoint(1, 1), GridPoint(0, 1)), created.snake)
        assertEquals(created.snake, snapshot.snake)
        assertEquals(listOf(Direction.UP), snapshot.pendingTurns)
    }

    @Test fun readyTickAndFirstReversalAreNoOps() {
        val ready = ClassicEngine.create(ClassicConfig.phone()) { 0 }
        assertSame(ready, ClassicEngine.tick(ready, noAppleNeeded))
        assertSame(ready, ClassicEngine.turn(ready, Direction.LEFT))
    }

    @Test fun firstValidInputPlansWithoutCommitting() {
        for ((direction, destination) in listOf(Direction.RIGHT to GridPoint(8, 10),
            Direction.UP to GridPoint(7, 9), Direction.DOWN to GridPoint(7, 11))) {
            val ready = ClassicEngine.create(ClassicConfig.phone()) { 0 }
            val running = ClassicEngine.turn(ready, direction)
            assertEquals(ClassicStatus.RUNNING, running.status)
            assertEquals(PlannedMove(direction, destination, false, false), running.plannedMove)
            assertEquals(Direction.RIGHT, running.direction)
            assertEquals(ready.snake, running.snake)
            assertEquals(ready.apple, running.apple)
            assertEquals(0, running.score)
            assertTrue(running.pendingTurns.isEmpty())
        }
    }

    @Test fun lateTurnLeavesActivePlanUnchanged() {
        val ready = ClassicEngine.create(ClassicConfig.phone()) { 0 }
        val running = ClassicEngine.turn(ready, Direction.RIGHT)
        val queued = ClassicEngine.turn(running, Direction.UP)
        assertEquals(running.plannedMove, queued.plannedMove)
        assertEquals(ready.snake, queued.snake)
        val moved = ClassicEngine.tick(queued, noAppleNeeded)
        assertEquals(GridPoint(8, 10), moved.snake.first())
        assertEquals(Direction.RIGHT, moved.direction)
        assertEquals(Direction.UP, moved.plannedMove?.direction)
        assertTrue(moved.pendingTurns.isEmpty())
    }

    @Test fun queueRejectsRepeatedReverseAndOverflowInput() {
        val running = ClassicEngine.turn(ClassicEngine.create(ClassicConfig.phone()) { 0 }, Direction.RIGHT)
        assertSame(running, ClassicEngine.turn(running, Direction.RIGHT))
        assertSame(running, ClassicEngine.turn(running, Direction.LEFT))
        val up = ClassicEngine.turn(running, Direction.UP)
        assertSame(up, ClassicEngine.turn(up, Direction.UP))
        assertSame(up, ClassicEngine.turn(up, Direction.DOWN))
        val full = ClassicEngine.turn(up, Direction.LEFT)
        assertEquals(listOf(Direction.UP, Direction.LEFT), full.pendingTurns)
        assertSame(full, ClassicEngine.turn(full, Direction.DOWN))
        assertEquals(running.plannedMove, full.plannedMove)
    }

    @Test fun emptyQueueValidatesAgainstActivePlanInsteadOfCommittedHeading() {
        for (config in listOf(ClassicConfig.phone(), ClassicConfig.tablet())) {
            val ready = ClassicEngine.create(config) { 0 }
            val running = ClassicEngine.turn(ready, Direction.UP)
            assertEquals(Direction.RIGHT, running.direction)
            assertEquals(Direction.UP, running.plannedMove?.direction)
            assertTrue(running.pendingTurns.isEmpty())

            assertSame(running, ClassicEngine.turn(running, Direction.DOWN))
            val queued = ClassicEngine.turn(running, Direction.LEFT)
            assertEquals(listOf(Direction.LEFT), queued.pendingTurns)
            assertEquals(running.plannedMove, queued.plannedMove)
            assertEquals(ready.snake, queued.snake)

            val moved = ClassicEngine.tick(queued, noAppleNeeded)
            assertEquals(GridPoint(config.initialSnake.first().x, config.initialSnake.first().y - 1), moved.snake.first())
            assertEquals(Direction.UP, moved.direction)
            assertEquals(Direction.LEFT, moved.plannedMove?.direction)
            assertTrue(moved.pendingTurns.isEmpty())
        }
    }

    @Test fun consumesOnlyOneTurnAtEachBoundary() {
        val ready = ClassicEngine.create(ClassicConfig.phone()) { 0 }
        val running = ClassicEngine.turn(ready, Direction.RIGHT)
        val queued = ClassicEngine.turn(ClassicEngine.turn(running, Direction.UP), Direction.LEFT)
        val first = ClassicEngine.tick(queued, noAppleNeeded)
        assertEquals(GridPoint(8, 10), first.snake.first())
        assertEquals(Direction.UP, first.plannedMove?.direction)
        assertEquals(listOf(Direction.LEFT), first.pendingTurns)
        val second = ClassicEngine.tick(first, noAppleNeeded)
        assertEquals(GridPoint(8, 9), second.snake.first())
        assertEquals(Direction.LEFT, second.plannedMove?.direction)
        assertTrue(second.pendingTurns.isEmpty())
        val third = ClassicEngine.tick(second, noAppleNeeded)
        assertEquals(GridPoint(7, 9), third.snake.first())
        assertEquals(Direction.LEFT, third.plannedMove?.direction)
        assertEquals(listOf(GridPoint(7, 10), GridPoint(6, 10), GridPoint(5, 10)), ready.snake)
        assertTrue(running.pendingTurns.isEmpty())
        assertEquals(listOf(Direction.UP, Direction.LEFT), queued.pendingTurns)
        assertEquals(3, third.snake.size)
        assertEquals(0, third.score)
        assertEquals(GridPoint(0, 0), third.apple)
    }

    @Test fun ordinaryMovesWrapAllFourBordersOnBothProfiles() {
        for (board in listOf(ClassicConfig.phone().board, ClassicConfig.tablet().board)) {
            for ((snake, heading, destination) in wrappedMoveFixtures(board)) {
                val config = ClassicConfig(board, snake, heading)
                val running = ClassicEngine.turn(ClassicEngine.create(config) { 0 }, heading)
                assertEquals(destination, running.plannedMove?.destination)
                val moved = ClassicEngine.tick(running, noAppleNeeded)
                assertEquals(listOf(destination, snake.first()), moved.snake)
                assertSame(config, moved.config)
                assertEquals(ClassicStatus.RUNNING, moved.status)
            }
        }
    }

    @Test fun cornerAdjacentTurnsUseWrappedHeadOnBothProfiles() {
        for (board in listOf(ClassicConfig.phone().board, ClassicConfig.tablet().board)) {
            val (columns, rows) = board
            val fixtures = listOf(
                listOf(GridPoint(columns - 1, 0), GridPoint(columns - 2, 0)) to
                    Triple(Direction.RIGHT, Direction.DOWN, GridPoint(0, 1)),
                listOf(GridPoint(0, rows - 1), GridPoint(0, rows - 2)) to
                    Triple(Direction.DOWN, Direction.RIGHT, GridPoint(1, 0)),
                listOf(GridPoint(0, rows - 1), GridPoint(1, rows - 1)) to
                    Triple(Direction.LEFT, Direction.UP, GridPoint(columns - 1, rows - 2)),
                listOf(GridPoint(columns - 1, 0), GridPoint(columns - 1, 1)) to
                    Triple(Direction.UP, Direction.LEFT, GridPoint(columns - 2, rows - 1)),
            )
            for ((snake, turns) in fixtures) {
                val (initialDirection, queuedDirection, expectedHead) = turns
                val ready = createWithApple(ClassicConfig(board, snake, initialDirection), GridPoint(4, 4))
                val queued = ClassicEngine.turn(ClassicEngine.turn(ready, initialDirection), queuedDirection)
                val first = ClassicEngine.tick(queued, noAppleNeeded)
                val second = ClassicEngine.tick(first, noAppleNeeded)
                assertEquals(expectedHead, second.snake.first())
                assertEquals(ClassicStatus.RUNNING, second.status)
                assertEquals(2, second.snake.size)
            }
        }
    }

    @Test fun collectionKeepsGrowthAndPlansOneQueuedTurn() {
        for (config in listOf(ClassicConfig.phone(), ClassicConfig.tablet())) {
            val head = config.initialSnake.first()
            val apple = GridPoint(head.x + 1, head.y)
            val ready = createWithApple(config, apple)
            val running = ClassicEngine.turn(ready, Direction.RIGHT)
            assertEquals(PlannedMove(Direction.RIGHT, apple, true, false), running.plannedMove)
            val queued = ClassicEngine.turn(ClassicEngine.turn(running, Direction.UP), Direction.LEFT)
            var calls = 0
            val grown = ClassicEngine.tick(queued) { count ->
                calls++
                assertEquals(config.board.columns * config.board.rows - 4, count)
                count - 1
            }
            assertEquals(listOf(apple) + ready.snake, grown.snake)
            assertEquals(10, grown.score)
            assertEquals(Direction.RIGHT, grown.direction)
            assertEquals(Direction.UP, grown.plannedMove?.direction)
            assertEquals(listOf(Direction.LEFT), grown.pendingTurns)
            assertEquals(GridPoint(config.board.columns - 1, config.board.rows - 1), grown.apple)
            assertEquals(1, calls)
            val next = ClassicEngine.tick(grown, noAppleNeeded)
            assertEquals(4, next.snake.size)
            assertEquals(10, next.score)
            assertEquals(grown.apple, next.apple)
            assertEquals(config.initialSnake, ready.snake)
            assertEquals(0, queued.score)
            assertEquals(listOf(Direction.UP, Direction.LEFT), queued.pendingTurns)
        }
    }

    @Test fun wrappedAppleCollectionGrowsOnEveryBorderOnBothProfiles() {
        for (board in listOf(ClassicConfig.phone().board, ClassicConfig.tablet().board)) {
            for ((snake, heading, apple) in wrappedMoveFixtures(board)) {
                val ready = createWithApple(ClassicConfig(board, snake, heading), apple)
                val running = ClassicEngine.turn(ready, heading)
                assertEquals(PlannedMove(heading, apple, true, false), running.plannedMove)
                var calls = 0
                val grown = ClassicEngine.tick(running) { count ->
                    calls++
                    assertEquals(board.columns * board.rows - 3, count)
                    0
                }
                assertEquals(listOf(apple) + snake, grown.snake)
                assertEquals(10, grown.score)
                assertEquals(ClassicStatus.RUNNING, grown.status)
                assertFalse(grown.apple in grown.snake)
                assertEquals(1, calls)
            }
        }
    }

    @Test fun bodyCollisionEndsOnlyAtCommitAndFreezesValidPose() {
        val config = ClassicConfig(BoardSize(4, 4), points(1 to 1, 1 to 2, 2 to 2, 2 to 1, 3 to 1), Direction.UP)
        val ready = ClassicEngine.create(config) { 0 }
        val running = ClassicEngine.turn(ready, Direction.RIGHT)
        assertEquals(PlannedMove(Direction.RIGHT, GridPoint(2, 1), false, true), running.plannedMove)
        assertEquals(ClassicStatus.RUNNING, running.status)
        val queued = ClassicEngine.turn(running, Direction.DOWN)
        val lost = ClassicEngine.tick(queued, noAppleNeeded)
        assertEquals(ClassicStatus.GAME_OVER, lost.status)
        assertEquals(Direction.RIGHT, lost.direction)
        assertEquals(ready.snake, lost.snake)
        assertEquals(ready.apple, lost.apple)
        assertEquals(0, lost.score)
        assertTerminalIgnoresCommands(lost)
    }

    @Test fun wrappedBodyCollisionOnBothProfiles() {
        for (board in listOf(ClassicConfig.phone().board, ClassicConfig.tablet().board)) {
            val columns = board.columns
            val snake = points(0 to 1, 0 to 2, columns - 1 to 2, columns - 1 to 1, columns - 2 to 1)
            val ready = ClassicEngine.create(ClassicConfig(board, snake, Direction.UP)) { 0 }
            val running = ClassicEngine.turn(ready, Direction.LEFT)
            assertEquals(PlannedMove(Direction.LEFT, GridPoint(columns - 1, 1), false, true), running.plannedMove)
            val lost = ClassicEngine.tick(running, noAppleNeeded)
            assertEquals(ClassicStatus.GAME_OVER, lost.status)
            assertEquals(snake, lost.snake)
            assertEquals(Direction.LEFT, lost.direction)
        }
    }

    @Test fun nonGrowingTailEntryIsLegalButGrowingTailIsBlocked() {
        val snake = points(1 to 1, 1 to 2, 2 to 2, 2 to 1)
        val tail = GridPoint(2, 1)
        assertFalse(hitsClassicBody(snake, tail, grows = false))
        assertTrue(hitsClassicBody(snake, tail, grows = true))
        val ready = ClassicEngine.create(ClassicConfig(BoardSize(4, 4), snake, Direction.UP)) { 0 }
        val running = ClassicEngine.turn(ready, Direction.RIGHT)
        assertEquals(PlannedMove(Direction.RIGHT, tail, false, false), running.plannedMove)
        val moved = ClassicEngine.tick(running, noAppleNeeded)
        assertEquals(listOf(tail) + snake.dropLast(1), moved.snake)
        assertEquals(4, moved.snake.toSet().size)
        assertEquals(ClassicStatus.RUNNING, moved.status)
    }

    @Test fun wrappedTailEntryIsLegalOnSyntheticAndBothProductionBoards() {
        for ((columns, rows) in listOf(4 to 4, 12 to 20, 20 to 16)) {
            val snake = points(0 to 1, 0 to 2, columns - 1 to 2, columns - 1 to 1)
            val ready = ClassicEngine.create(ClassicConfig(BoardSize(columns, rows), snake, Direction.UP)) { 0 }
            val running = ClassicEngine.turn(ready, Direction.LEFT)
            assertFalse(running.plannedMove!!.hitsBody)
            val moved = ClassicEngine.tick(running, noAppleNeeded)
            assertEquals(listOf(GridPoint(columns - 1, 1)) + snake.dropLast(1), moved.snake)
            assertEquals(ClassicStatus.RUNNING, moved.status)
            assertEquals(0, moved.score)
        }
    }

    @Test fun trappedHeadLosesOnlyOnCollisionCommit() {
        val snake = points(2 to 2, 2 to 1, 3 to 1, 3 to 2, 3 to 3, 2 to 3,
            1 to 3, 1 to 2, 1 to 1, 1 to 0, 2 to 0)
        val ready = ClassicEngine.create(ClassicConfig(BoardSize(5, 5), snake, Direction.DOWN)) { 0 }
        assertEquals(GridPoint(0, 0), ready.apple)
        assertEquals(snake, ready.snake)
        val running = ClassicEngine.turn(ready, Direction.DOWN)
        assertEquals(ClassicStatus.RUNNING, running.status)
        assertTrue(running.plannedMove!!.hitsBody)
        val lost = ClassicEngine.tick(running, noAppleNeeded)
        assertEquals(ClassicStatus.GAME_OVER, lost.status)
        assertEquals(snake, lost.snake)
        assertEquals(ready.apple, lost.apple)
        assertTerminalIgnoresCommands(lost)
    }

    @Test fun lastAppleCompletesWithoutAnotherChoice() {
        val snake = points(1 to 0, 1 to 1, 0 to 1, 0 to 2, 1 to 2, 2 to 2,
            3 to 2, 3 to 1, 2 to 1, 2 to 0, 3 to 0)
        val ready = ClassicEngine.create(ClassicConfig(BoardSize(4, 3), snake, Direction.UP)) { count ->
            assertEquals(1, count)
            0
        }
        assertEquals(GridPoint(0, 0), ready.apple)
        val running = ClassicEngine.turn(ready, Direction.LEFT)
        val queued = ClassicEngine.turn(ClassicEngine.turn(running, Direction.DOWN), Direction.RIGHT)
        val won = ClassicEngine.tick(queued, noAppleNeeded)
        assertEquals(ClassicStatus.COMPLETED, won.status)
        assertEquals(listOf(GridPoint(0, 0)) + snake, won.snake)
        assertEquals(12, won.snake.toSet().size)
        assertEquals(10, won.score)
        assertEquals(Direction.LEFT, won.direction)
        assertNull(won.apple)
        assertTerminalIgnoresCommands(won)
        assertEquals(snake, ready.snake)
    }

    @Test fun scriptedRoundsPreserveInvariantsThroughGrowthWrapAndTerminal() {
        // This script's terminal turn requires the original six-cell body.
        // Keep it as an explicit engine fixture, independent of round defaults.
        for ((columns, headX) in listOf(12 to 7, 20 to 11)) {
            val config = ClassicConfig(BoardSize(columns, 16),
                (headX downTo headX - 5).map { GridPoint(it, 8) }, Direction.RIGHT)
            var state = createWithApple(config, GridPoint(config.initialSnake.first().x + 1, 8))
            state = ClassicEngine.turn(state, Direction.RIGHT)
            fun commit() {
                val before = state
                val oldSnake = before.snake.toList()
                val oldTurns = before.pendingTurns.toList()
                state = ClassicEngine.tick(before) { 0 }
                assertEquals(oldSnake, before.snake)
                assertEquals(oldTurns, before.pendingTurns)
                assertSame(config, state.config)
                assertTrue(state.snake.all(config.board::contains))
                assertEquals(state.snake.size, state.snake.toSet().size)
                assertTrue(state.snake.zipWithNext().all { (cell, nextBodyCell) ->
                    Direction.entries.any { direction -> config.board.neighbor(nextBodyCell, direction) == cell }
                })
                assertEquals(6 + state.score / 10, state.snake.size)
                assertFalse(state.apple in state.snake)
                assertTrue(config.board.contains(state.apple!!))
                val collected = before.plannedMove!!.grows && !before.plannedMove.hitsBody
                assertEquals(before.score + if (collected) 10 else 0, state.score)
                assertEquals(before.snake.size + if (collected) 1 else 0, state.snake.size)
                assertEquals(state.status == ClassicStatus.RUNNING, state.plannedMove != null)
            }
            repeat(config.board.columns + 2) { commit() }
            state = ClassicEngine.turn(ClassicEngine.turn(state, Direction.UP), Direction.LEFT)
            commit()
            state = ClassicEngine.turn(state, Direction.DOWN)
            repeat(3) { commit() }
            assertEquals(ClassicStatus.GAME_OVER, state.status)
            assertEquals(10, state.score)
            assertTerminalIgnoresCommands(state)
        }
    }

    private data class WrappedMoveFixture(
        val snake: List<GridPoint>,
        val heading: Direction,
        val destination: GridPoint,
    )

    private fun wrappedMoveFixtures(board: BoardSize): List<WrappedMoveFixture> {
        val (columns, rows) = board
        return listOf(
        WrappedMoveFixture(points(0 to 2, 1 to 2), Direction.LEFT, GridPoint(columns - 1, 2)),
        WrappedMoveFixture(points(columns - 1 to 2, columns - 2 to 2), Direction.RIGHT, GridPoint(0, 2)),
        WrappedMoveFixture(points(2 to 0, 2 to 1), Direction.UP, GridPoint(2, rows - 1)),
        WrappedMoveFixture(points(2 to rows - 1, 2 to rows - 2), Direction.DOWN, GridPoint(2, 0)),
        )
    }

    private fun assertTerminalIgnoresCommands(state: ClassicState) {
        assertNull(state.plannedMove)
        assertTrue(state.pendingTurns.isEmpty())
        repeat(3) {
            for (direction in Direction.entries) assertSame(state, ClassicEngine.turn(state, direction))
            assertSame(state, ClassicEngine.tick(state, noAppleNeeded))
        }
    }

    private fun points(vararg coordinates: Pair<Int, Int>): List<GridPoint> =
        coordinates.map { (x, y) -> GridPoint(x, y) }

    private fun createWithApple(config: ClassicConfig, apple: GridPoint): ClassicState {
        val freeCells = (0 until config.board.rows).flatMap { y ->
            (0 until config.board.columns).map { x -> GridPoint(x, y) }
        }.filterNot { it in config.initialSnake }
        val appleIndex = freeCells.indexOf(apple)
        require(appleIndex >= 0)
        return ClassicEngine.create(config) { appleIndex }.also { assertEquals(apple, it.apple) }
    }
}
