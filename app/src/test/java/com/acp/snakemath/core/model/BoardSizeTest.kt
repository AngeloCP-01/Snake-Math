package com.acp.snakemath.core.model

import org.junit.Assert.*
import org.junit.Test

class BoardSizeTest {
    @Test fun neighborsWrapEveryEdgeAndCornerOnBothProfiles() {
        for (columns in listOf(12, 20)) {
            val board = BoardSize(columns, 16)
            val cases = listOf(
                Triple(GridPoint(0, 0), Direction.UP, GridPoint(0, 15)),
                Triple(GridPoint(0, 15), Direction.DOWN, GridPoint(0, 0)),
                Triple(GridPoint(0, 0), Direction.LEFT, GridPoint(columns - 1, 0)),
                Triple(GridPoint(columns - 1, 15), Direction.RIGHT, GridPoint(0, 15)),
                Triple(GridPoint(1, 1), Direction.UP, GridPoint(1, 0)),
                Triple(GridPoint(1, 1), Direction.RIGHT, GridPoint(2, 1)),
                Triple(GridPoint(1, 1), Direction.DOWN, GridPoint(1, 2)),
                Triple(GridPoint(1, 1), Direction.LEFT, GridPoint(0, 1)),
            )
            for ((point, direction, expected) in cases) {
                assertEquals(expected, board.neighbor(point, direction))
            }
        }
    }

    @Test fun containsExcludesEveryOutsideEdge() {
        val board = BoardSize(12, 16)
        for (point in listOf(GridPoint(0, 0), GridPoint(11, 15))) assertTrue(board.contains(point))
        for (point in listOf(GridPoint(-1, 0), GridPoint(12, 0), GridPoint(0, -1), GridPoint(0, 16))) {
            assertFalse(board.contains(point))
        }
    }

    @Test fun rejectsDegenerateOrOverflowingBoard() {
        for ((columns, rows) in listOf(0 to 16, 12 to 1, -2 to 16, 1 to 2, Int.MAX_VALUE to 2)) {
            assertThrows(IllegalArgumentException::class.java) { BoardSize(columns, rows) }
        }
    }

    @Test fun directionsHaveCardinalDeltasAndOpposites() {
        assertEquals(listOf(0 to -1, 1 to 0, 0 to 1, -1 to 0), Direction.entries.map { it.dx to it.dy })
        assertEquals(listOf(Direction.DOWN, Direction.LEFT, Direction.UP, Direction.RIGHT), Direction.entries.map { it.opposite() })
    }
}
