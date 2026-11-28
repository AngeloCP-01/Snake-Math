package com.acp.snakemath.core.game

import com.acp.snakemath.core.model.BoardSize
import com.acp.snakemath.core.model.GridPoint
import org.junit.Assert.*
import org.junit.Test

class ClassicAppleSpawnerTest {
    @Test fun fullBoardDoesNotCallChooser() {
        assertNull(ClassicAppleSpawner.spawn(BoardSize(2, 2), listOf(
            GridPoint(0, 0), GridPoint(1, 0), GridPoint(0, 1), GridPoint(1, 1),
        )) { error("Full board cannot select an apple") })
    }

    @Test fun exactlyOneFreeCellIsSelectedOnce() {
        var calls = 0
        val apple = ClassicAppleSpawner.spawn(BoardSize(2, 2), listOf(
            GridPoint(0, 0), GridPoint(1, 0), GridPoint(0, 1),
        )) { count -> calls++; assertEquals(1, count); 0 }
        assertEquals(GridPoint(1, 1), apple)
        assertEquals(1, calls)
    }

    @Test fun everyFreeCellHasOneRowMajorIndex() {
        val snake = listOf(GridPoint(1, 0), GridPoint(0, 0))
        val expected = listOf(GridPoint(2, 0), GridPoint(0, 1), GridPoint(1, 1), GridPoint(2, 1))
        for ((index, point) in expected.withIndex()) {
            var calls = 0
            assertEquals(point, ClassicAppleSpawner.spawn(BoardSize(3, 2), snake) { count ->
                calls++
                assertEquals(4, count)
                index
            })
            assertEquals(1, calls)
        }
    }

    @Test fun rejectsOutOfRangeChoice() {
        for (index in listOf(-1, 4)) assertThrows(IllegalArgumentException::class.java) {
            ClassicAppleSpawner.spawn(BoardSize(2, 2), emptyList()) { index }
        }
    }

    @Test fun spawnIncludesCellsBlockedOffFromHead() {
        val snake = listOf(2 to 2, 2 to 1, 3 to 1, 3 to 2, 3 to 3, 2 to 3,
            1 to 3, 1 to 2, 1 to 1, 1 to 0, 2 to 0).map { (x, y) -> GridPoint(x, y) }
        assertEquals(GridPoint(0, 0), ClassicAppleSpawner.spawn(BoardSize(5, 5), snake) { count ->
            assertEquals(14, count)
            0
        })
        assertEquals(GridPoint(2, 2), snake.first())
        assertEquals(11, snake.size)
    }
}
