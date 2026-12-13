package com.acp.snakemath.core.model

import org.junit.Assert.*
import org.junit.Test

class ClassicConfigTest {
    @Test fun profilesHaveExactValidStartingPoses() {
        assertEquals(listOf(GridPoint(7, 8), GridPoint(6, 8), GridPoint(5, 8)), ClassicConfig.phone().initialSnake)
        assertEquals(listOf(GridPoint(11, 8), GridPoint(10, 8), GridPoint(9, 8)), ClassicConfig.tablet().initialSnake)
        for ((config, headX) in listOf(ClassicConfig.phone() to 7, ClassicConfig.tablet() to 11)) {
            assertEquals(if (headX == 7) 12 else 20, config.board.columns)
            assertEquals(16, config.board.rows)
            assertEquals((headX downTo headX - 2).map { GridPoint(it, 8) }, config.initialSnake)
            assertEquals(Direction.RIGHT, config.initialDirection)
            assertEquals(3, config.initialSnake.toSet().size)
            assertTrue(config.initialSnake.all(config.board::contains))
            assertTrue(config.initialSnake.zipWithNext().all { (cell, nextBodyCell) ->
                Direction.entries.any { direction -> config.board.neighbor(nextBodyCell, direction) == cell }
            })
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
