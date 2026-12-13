package com.acp.snakemath.feature.classic

import com.acp.snakemath.core.game.ClassicEngine
import com.acp.snakemath.core.model.ClassicStatus
import com.acp.snakemath.core.model.GridPoint
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class ClassicRendererReplayCourseTest {
    @Test fun denseCourseTurnsAndCrossesAllFourEdgesEachLap() {
        val course = ClassicRendererReplayCourse.TWO_AXIS_WRAP
        val initial = ClassicEngine.create(course.config) { course.appleIndex }
        assertEquals(GridPoint(3, 4), initial.snake.first())
        assertEquals(32, initial.snake.size)
        assertEquals(GridPoint(6, 8), initial.apple)
        var state = ClassicEngine.turn(initial, course.headingAt(0))
        repeat(2) { lap ->
            var horizontal = 0
            var vertical = 0
            val turns = mutableListOf<Int>()
            val wraps = mutableListOf<Int>()

            repeat(42) { step ->
                val commit = lap * 42 + step
                val direction = course.headingAt(commit)
                val nextDirection = course.headingAt(commit + 1)
                val move = requireNotNull(state.plannedMove)
                assertEquals(direction, move.direction)
                assertFalse(move.grows)
                assertFalse(move.hitsBody)
                val previousHead = state.snake.first()
                if (state.direction != direction) turns.add(step)
                if (nextDirection != direction) state = ClassicEngine.turn(state, nextDirection)

                state = ClassicEngine.tick(state) { course.appleIndex }
                val head = state.snake.first()
                assertEquals(move.destination, head)
                assertEquals(ClassicStatus.RUNNING, state.status)
                assertEquals(32, state.snake.size)
                assertEquals(0, state.score)
                assertEquals(initial.apple, state.apple)
                if (abs(head.x - previousHead.x) > 1) {
                    horizontal++
                    wraps.add(step)
                }
                if (abs(head.y - previousHead.y) > 1) {
                    vertical++
                    wraps.add(step)
                }
            }

            assertEquals(2, horizontal)
            assertEquals(2, vertical)
            assertEquals(listOf(0, 9, 21, 30), turns)
            assertEquals(listOf(8, 20, 21, 30), wraps)
            assertEquals(initial.snake, state.snake)
        }
    }
}
