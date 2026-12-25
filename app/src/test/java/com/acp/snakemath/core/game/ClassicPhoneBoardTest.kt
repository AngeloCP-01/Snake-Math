package com.acp.snakemath.core.game

import com.acp.snakemath.core.model.*
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

/** The rules on the phone's board of 12 x 20 squares (DD-065). */
class ClassicPhoneBoardTest {
    private val config = ClassicConfig.phone()
    private val board = config.board

    /** Every cell once, each beside the one before: along the top row, down and back, then up column 0. */
    private val cycle = buildList {
        for (x in 0 until board.columns) add(GridPoint(x, 0))
        for (y in 1 until board.rows) {
            val across = if (y % 2 == 1) board.columns - 1 downTo 1 else 1 until board.columns
            for (x in across) add(GridPoint(x, y))
        }
        for (y in board.rows - 1 downTo 1) add(GridPoint(0, y))
    }

    private fun step(from: GridPoint, to: GridPoint) = Direction.entries.single { board.neighbor(from, it) == to }

    @Test fun theSnakeWrapsBetweenTheTopRowAndRowNineteen() {
        for ((rows, heading, landed) in listOf(
            Triple(listOf(19, 18), Direction.DOWN, 0),
            Triple(listOf(0, 1), Direction.UP, 19),
        )) {
            val start = ClassicConfig(board, rows.map { GridPoint(4, it) }, heading)
            val running = ClassicEngine.turn(ClassicEngine.create(start) { 0 }, heading)
            val moved = ClassicEngine.tick(running) { 0 }
            assertEquals(GridPoint(4, landed), moved.snake.first())
            assertEquals(ClassicStatus.RUNNING, moved.status)
        }
    }

    @Test fun theBoardIsCompleteOnlyWithAll240CellsTaken() {
        assertEquals(240, cycle.toSet().size)
        // All cells but the last two of the cycle, the head first.
        val body = cycle.take(238).asReversed()
        val start = ClassicConfig(board, body, step(body[1], body[0]))
        // Free cells row by row: (0, 1), which the cycle reaches last, then (0, 2).
        var state = ClassicEngine.create(start) { 1 }
        assertEquals(cycle[238], state.apple)
        state = ClassicEngine.tick(ClassicEngine.turn(state, step(cycle[237], cycle[238]))) { 0 }
        assertEquals(ClassicStatus.RUNNING, state.status)
        assertEquals(239, state.snake.size)
        assertEquals(cycle[239], state.apple)
        assertEquals(step(cycle[238], cycle[239]), checkNotNull(state.plannedMove).direction)
        state = ClassicEngine.tick(state) { error("A full board needs no apple") }
        assertEquals(ClassicStatus.COMPLETED, state.status)
        assertEquals(240, state.snake.toSet().size)
        assertNull(state.apple)
    }

    @Test fun cricketsCoinsAndApplesStayOnTheBoardAndReachItsNewRows() {
        val random = Random(7)
        val crickets = mutableSetOf<GridPoint>()
        val coins = mutableSetOf<GridPoint>()
        val apples = mutableSetOf<GridPoint>()
        repeat(60) {
            var state = ClassicEngine.turn(ClassicEngine.create(config, enableCrickets = true,
                enableGoldCoins = true, chooseIndex = random::nextInt), Direction.RIGHT)
            var millis = 0L
            repeat(400) { move ->
                if (state.status != ClassicStatus.RUNNING) return@repeat
                if (move % 7 == 3) state = ClassicEngine.turn(state,
                    if (move % 14 == 3) Direction.DOWN else Direction.RIGHT)
                millis += 240
                state = ClassicEngine.tick(state, millis, random::nextInt, random::nextInt, random::nextInt,
                    random::nextInt)
                for (cricket in state.cricketGroup!!.crickets) crickets += listOf(cricket.source, cricket.target)
                state.goldCoin?.let { coins += it.cell }
                state.apple?.let { apples += it }
            }
        }
        for ((name, seen) in listOf("crickets" to crickets, "coins" to coins, "apples" to apples)) {
            assertTrue("No $name seen", seen.isNotEmpty())
            assertTrue("$name left the board: ${seen.filterNot(board::contains)}", seen.all(board::contains))
            assertTrue("$name never reached the last rows", seen.any { it.y >= 16 })
        }
    }
}
