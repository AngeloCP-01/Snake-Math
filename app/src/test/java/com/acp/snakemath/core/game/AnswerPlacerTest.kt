package com.acp.snakemath.core.game

import com.acp.snakemath.core.model.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random

class AnswerPlacerTest {
    private val values = listOf(16, 11, 13)
    // Answers are placed on Math Fruits' boards.
    private val phone = MdasConfig.phone(MdasDifficulty.EASY).start
    private val tablet = MdasConfig.tablet(MdasDifficulty.EASY).start

    @Test fun freshBoardsUseOnlyDistantCells() {
        for ((config, expected) in listOf(
            phone to listOf(167, 166, 165),
            tablet to listOf(295, 294, 293),
        )) {
            val bounds = mutableListOf<Int>()
            val next = config.board.neighbor(config.initialSnake.first(), Direction.RIGHT)
            val apples = AnswerPlacer.place(config.board, config.initialSnake, next, values) { bound ->
                bounds += bound
                0
            }
            assertEquals(expected, bounds)
            assertEquals(values, apples.map { it.value })
        }
    }

    @Test fun distanceCountsAcrossEdges() {
        val board = phone.board
        val snake = listOf(GridPoint(0, 0), GridPoint(1, 0), GridPoint(2, 0))
        for (first in 0 until 167) {
            var draw = 0
            val apples = AnswerPlacer.place(board, snake, GridPoint(11, 0), values) { bound ->
                if (draw++ == 0) {
                    assertEquals(167, bound)
                    first
                } else 0
            }
            for (apple in apples) {
                assertTrue("$apple", moves(board, snake.first(), apple.cell) >= 4)
                assertNotEquals(GridPoint(11, 15), apple.cell)
            }
        }
    }

    @Test fun clearCellsAreUsedFirst() {
        val board = phone.board
        val head = GridPoint(7, 8)
        val next = GridPoint(8, 8)

        val twoClear = listOf(GridPoint(0, 0), GridPoint(7, 10))
        val crowded = crowded(board, head, twoClear)
        val apples = AnswerPlacer.place(board, crowded, next, values) { 0 }
        assertEquals(twoClear, apples.take(2).map { it.cell })
        assertTrue(apples[2].cell in crowded)

        val threeClear = listOf(GridPoint(0, 0), GridPoint(0, 1), GridPoint(7, 10))
        val roomier = crowded(board, head, threeClear)
        val clear = AnswerPlacer.place(board, roomier, next, values) { 0 }
        assertEquals(threeClear.toSet(), clear.map { it.cell }.toSet())
    }

    @Test fun fullBoardStillGetsThreeApples() {
        val board = phone.board
        assertCoveredBoard(board, crowded(board, GridPoint(7, 8), emptyList()))
    }

    @Test fun clearNextCellIsNeverUsed() {
        val board = phone.board
        val head = GridPoint(7, 8)
        val next = GridPoint(8, 8)
        val snake = crowded(board, head, listOf(next))
        for (seed in 0 until 200) {
            val apples = AnswerPlacer.place(board, snake, next, values, Random(seed)::nextInt)
            assertEquals(3, apples.map { it.cell }.toSet().size)
            for (apple in apples) {
                assertNotEquals(next, apple.cell)
                assertNotEquals(head, apple.cell)
                assertTrue("$apple", apple.cell in snake)
            }
        }
    }

    @Test fun bodyLongerThanTheBoardWorks() {
        val board = phone.board
        val once = crowded(board, GridPoint(7, 8), emptyList())
        assertCoveredBoard(board, once + once)
    }

    @Test fun smallestBoardWorks() {
        val board = BoardSize(2, 3)
        val head = GridPoint(0, 0)
        val next = GridPoint(1, 0)
        val snake = crowded(board, head, emptyList())
        for (seed in 0 until 200) {
            val apples = AnswerPlacer.place(board, snake, next, values, Random(seed)::nextInt)
            assertEquals(3, apples.map { it.cell }.toSet().size)
            assertTrue(apples.none { it.cell == head || it.cell == next })
        }
    }

    @Test fun badChoiceIsRejected() {
        val config = phone
        assertThrows(IllegalArgumentException::class.java) {
            AnswerPlacer.place(config.board, config.initialSnake, GridPoint(8, 8), values) { it }
        }
    }

    private fun assertCoveredBoard(board: BoardSize, snake: List<GridPoint>) {
        val head = snake.first()
        val next = GridPoint(8, 8)
        for (seed in 0 until 200) {
            val apples = AnswerPlacer.place(board, snake, next, values, Random(seed)::nextInt)
            assertEquals(3, apples.map { it.cell }.toSet().size)
            for (apple in apples) {
                assertNotEquals(head, apple.cell)
                assertNotEquals(next, apple.cell)
                assertTrue("$apple", moves(board, head, apple.cell) >= 4)
            }
        }
    }

    /** The head, then every other cell of the board except [clear]. */
    private fun crowded(board: BoardSize, head: GridPoint, clear: List<GridPoint>): List<GridPoint> =
        listOf(head) + (0 until board.rows).flatMap { y -> (0 until board.columns).map { x -> GridPoint(x, y) } }
            .filter { it != head && it !in clear }

    private fun moves(board: BoardSize, from: GridPoint, to: GridPoint): Int {
        val dx = abs(from.x - to.x)
        val dy = abs(from.y - to.y)
        return minOf(dx, board.columns - dx) + minOf(dy, board.rows - dy)
    }
}
