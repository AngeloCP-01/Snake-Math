package com.acp.snakemath.core.model

import org.junit.Assert.*
import org.junit.Test

class ClassicConfigTest {
    @Test fun profilesHaveExactValidStartingPoses() {
        // Classic on phones is 12 x 20 (DD-065); the snake starts in the vertical middle.
        assertEquals(BoardSize(12, 20), ClassicConfig.phone().board)
        assertEquals(BoardSize(20, 16), ClassicConfig.tablet().board)
        assertEquals(listOf(GridPoint(7, 10), GridPoint(6, 10), GridPoint(5, 10)), ClassicConfig.phone().initialSnake)
        assertEquals(listOf(GridPoint(11, 8), GridPoint(10, 8), GridPoint(9, 8)), ClassicConfig.tablet().initialSnake)
        for (config in listOf(ClassicConfig.phone(), ClassicConfig.tablet())) {
            assertEquals(Direction.RIGHT, config.initialDirection)
            assertEquals(3, config.initialSnake.toSet().size)
            assertTrue(config.initialSnake.all(config.board::contains))
            assertTrue(config.initialSnake.zipWithNext().all { (cell, nextBodyCell) ->
                Direction.entries.any { direction -> config.board.neighbor(nextBodyCell, direction) == cell }
            })
        }
    }

    @Test fun mathFruitsKeepsItsOwnBoards() {
        for (difficulty in MdasDifficulty.entries) {
            val phone = MdasConfig.phone(difficulty)
            val tablet = MdasConfig.tablet(difficulty)
            assertEquals(BoardSize(12, 16), phone.board)
            assertEquals(BoardSize(20, 16), tablet.board)
            assertEquals(listOf(GridPoint(7, 8), GridPoint(6, 8), GridPoint(5, 8)), phone.start.initialSnake)
            assertEquals(listOf(GridPoint(11, 8), GridPoint(10, 8), GridPoint(9, 8)), tablet.start.initialSnake)
            assertEquals(Direction.RIGHT, phone.start.initialDirection)
            assertEquals(Direction.RIGHT, tablet.start.initialDirection)
        }
    }

    @Test fun configurationOwnsItsStartingList() {
        val cells = mutableListOf(GridPoint(1, 1), GridPoint(0, 1))
        val config = ClassicConfig(BoardSize(4, 4), cells, Direction.RIGHT)
        cells.clear()
        assertEquals(listOf(GridPoint(1, 1), GridPoint(0, 1)), config.initialSnake)
    }

    @Test fun acceptsWrappedAdjacencyAndHeading() {
        val config = ClassicConfig(BoardSize(4, 4), listOf(GridPoint(0, 1), GridPoint(3, 1)), Direction.RIGHT)
        assertEquals(GridPoint(0, 1), config.initialSnake.first())
    }

    @Test fun rejectsInvalidStartingPoses() {
        val board = BoardSize(4, 4)
        val invalid = listOf(
            emptyList(), listOf(GridPoint(1, 1)),
            listOf(GridPoint(1, 1), GridPoint(1, 1)),
            listOf(GridPoint(4, 1), GridPoint(3, 1)),
            listOf(GridPoint(1, 1), GridPoint(0, 0)),
            listOf(GridPoint(1, 1), GridPoint(0, 1), GridPoint(2, 2)),
        )
        for (cells in invalid) assertThrows(IllegalArgumentException::class.java) {
            ClassicConfig(board, cells, Direction.RIGHT)
        }
        for (heading in listOf(Direction.LEFT, Direction.UP, Direction.DOWN)) {
            assertThrows(IllegalArgumentException::class.java) {
                ClassicConfig(board, listOf(GridPoint(1, 1), GridPoint(0, 1)), heading)
            }
        }
        assertThrows(IllegalArgumentException::class.java) {
            ClassicConfig(BoardSize(2, 2), listOf(GridPoint(1, 0), GridPoint(0, 0), GridPoint(0, 1), GridPoint(1, 1)), Direction.RIGHT)
        }
    }
}
