package com.acp.snakemath.core.ui.drawing

import com.acp.snakemath.core.model.BoardSize
import com.acp.snakemath.core.model.Direction
import com.acp.snakemath.core.model.GridPoint
import org.junit.Assert.*
import org.junit.Test

class PacingSceneTest {
    private val boards = listOf(BoardSize(12, 16), BoardSize(20, 16))

    // Follow every turn in the two-axis replay, independently of the placement mask.
    private fun occupied(board: BoardSize) = buildSet {
        var point = GridPoint(board.columns - 4, 15)
        for (leg in 0 until 16) {
            val vertical = if (leg % 2 == leg / 8) Direction.UP else Direction.DOWN
            repeat(5) {
                point = board.neighbor(point, vertical)
                add(point)
            }
            val crossing = when (leg) {
                7 -> Direction.DOWN
                15 -> Direction.UP
                in 0..6 -> Direction.RIGHT
                else -> Direction.LEFT
            }
            point = board.neighbor(point, crossing)
            add(point)
        }
        check(size == 96)
        add(GridPoint(board.columns - 6, 8))
    }

    @Test fun loadCountsAndPlacement() {
        for (board in boards) {
            val route = occupied(board)
            for (scene in "ABC") assertTrue(objectsFor(scene, board).isEmpty())
            for ((scene, multiplier) in listOf('D' to 1, 'E' to 2)) {
                val objects = objectsFor(scene, board)
                assertEquals(14 * multiplier, objects.size)
                assertEquals(objects.size, objects.map { it.cell }.distinct().size)
                assertEquals(6 * multiplier, objects.count { it.moving })
                assertEquals(2 * multiplier, objects.count { it.kind == SpriteKind.CRICKET })
                assertEquals(4 * multiplier, objects.count { it.kind == SpriteKind.SWAY })
                assertEquals(6 * multiplier, objects.filter { it.moving }.map { it.phase }.distinct().size)
                for (item in objects) {
                    assertTrue(board.contains(item.cell))
                    for (dx in -1..1) for (dy in -1..1) {
                        val near = GridPoint((item.cell.x + dx + board.columns) % board.columns,
                            (item.cell.y + dy + board.rows) % board.rows)
                        assertFalse(near in route)
                    }
                }
            }
        }
    }

    @Test fun heavyExtendsLight() {
        for (board in boards) {
            val light = objectsFor('D', board)
            val heavy = objectsFor('E', board)
            assertEquals(14, light.size)
            assertEquals(28, heavy.size)
            assertEquals(light, heavy.take(14))
            assertEquals(heavy, objectsFor('E', board))
        }
    }

    @Test fun spriteBoundsAtAnimationExtrema() {
        for (item in objectsFor('E', boards.first())) {
            assertEquals(item.wave(0L), item.wave(item.periodNs), 0.00001f)
            if (item.moving) assertNotEquals(item.wave(0L), item.wave(item.periodNs / 4), 0.00001f)
            for (wave in listOf(-1f, 0f, 1f)) {
                val left = item.left(wave)
                val top = item.top(wave)
                assertTrue(left > 0f && left + item.width < 1f)
                assertTrue(top > 0f && top + item.height < 1f)
                assertTrue(item.shadowTop > 0f && item.shadowTop + item.shadowHeight < 1f)
            }
            assertEquals(item.moving, item.left(-1f) != item.left(1f) || item.top(-1f) != item.top(1f))
        }
    }

    @Test fun pauseFreezesVisualTime() {
        val clock = VisualClock()
        assertEquals(0L, clock.frame(100))
        assertEquals(50L, clock.frame(150))
        clock.pause()
        assertEquals(50L, clock.frame(10_000))
        assertEquals(75L, clock.frame(10_025))
        assertEquals(0L, VisualClock().frame(10_026))
    }
}
