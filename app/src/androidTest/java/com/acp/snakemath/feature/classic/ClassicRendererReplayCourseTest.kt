package com.acp.snakemath.feature.classic

import com.acp.snakemath.core.game.ClassicEngine
import com.acp.snakemath.core.model.ClassicStatus
import com.acp.snakemath.core.model.Direction
import com.acp.snakemath.core.model.GridPoint
import com.acp.snakemath.feature.game.GameViewModel
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class ClassicRendererReplayCourseTest {
    @Test fun matchedPlacementsPreserveEveryMove() {
        val offsets = mapOf(
            "inside" to GridPoint(0, 0),
            "wrap_x" to GridPoint(6, 0),
            "wrap_y" to GridPoint(0, 8),
            "wrap_xy" to GridPoint(6, 8),
        )
        val courses = ClassicRendererReplayCourse.entries.associateBy { it.argument }
        assertEquals("Missing matched placements", emptySet<String>(), offsets.keys - courses.keys)

        val expectedCells = buildList {
            for (x in 2..9) {
                val rows = if (x % 2 == 0) 7 downTo 2 else 2..7
                rows.forEach { add(GridPoint(x, it)) }
            }
            for (x in 9 downTo 2) {
                val rows = if (x % 2 == 1) 8..13 else 13 downTo 8
                rows.forEach { add(GridPoint(x, it)) }
            }
        }
        assertEquals(96, expectedCells.toSet().size)
        fun translate(cell: GridPoint, offset: GridPoint) =
            GridPoint((cell.x + offset.x) % 12, (cell.y + offset.y) % 16)
        fun pointAt(ordinal: Int) = expectedCells[Math.floorMod(ordinal, 96)]
        fun headingAt(ordinal: Int): Direction {
            val from = pointAt(ordinal - 1)
            val to = pointAt(ordinal)
            return Direction.entries.single { it.dx == to.x - from.x && it.dy == to.y - from.y }
        }

        offsets.forEach { (argument, offset) ->
            val course = courses.getValue(argument)
            val apple = translate(GridPoint(0, 0), offset)
            val initial = ClassicEngine.create(course.config) { course.appleIndex }
            assertEquals(apple, initial.apple)
            assertFalse(expectedCells.any { translate(it, offset) == apple })
            assertEquals((0 downTo -31).map { translate(pointAt(it), offset) }, initial.snake)
            assertEquals(Direction.UP, initial.direction)
            val owner = GameViewModel(course.config, { 0L }, { course.appleIndex })
            assertEquals(240L, owner.uiState.value.interval.tickMillis)
            var state = ClassicEngine.turn(initial, course.headingAt(0))
            val crossings = mutableListOf<Pair<Int, Direction>>()
            val spans = IntArray(4)
            // Check two measured laps after the lead-in, including the last partial lap.
            for (moveNumber in 1..224) {
                val move = requireNotNull(state.plannedMove)
                val expectedHeading = headingAt(moveNumber)
                assertEquals(expectedHeading, move.direction)
                assertEquals(headingAt(moveNumber - 1) != expectedHeading, state.direction != move.direction)
                val destination = translate(pointAt(moveNumber), offset)
                assertEquals(destination, move.destination)
                assertFalse(move.grows)
                assertFalse(move.hitsBody)
                val previous = state.snake.first()
                val nextDirection = course.headingAt(moveNumber)
                if (nextDirection != move.direction) state = ClassicEngine.turn(state, nextDirection)
                state = ClassicEngine.tick(state) { error("Replay unexpectedly grew") }
                assertEquals((moveNumber downTo moveNumber - 31).map { translate(pointAt(it), offset) }, state.snake)
                assertEquals(move.direction, state.direction)
                assertEquals(ClassicStatus.RUNNING, state.status)
                assertEquals(0, state.score)
                assertEquals(apple, state.apple)
                val lapMove = (moveNumber - 1) % 96 + 1
                if (abs(destination.x - previous.x) > 1 || abs(destination.y - previous.y) > 1) {
                    crossings.add(lapMove to move.direction)
                }
                val links = state.snake.zipWithNext()
                val x = links.any { (head, tail) -> abs(head.x - tail.x) > 1 }
                val y = links.any { (head, tail) -> abs(head.y - tail.y) > 1 }
                spans[(if (x) 1 else 0) + (if (y) 2 else 0)]++
                if (lapMove == 96) {
                    val expectedCrossings = buildList {
                        if (offset.x != 0) add(24 to Direction.RIGHT)
                        if (offset.y != 0) add(48 to Direction.DOWN)
                        if (offset.x != 0) add(72 to Direction.LEFT)
                        if (offset.y != 0) add(96 to Direction.UP)
                    }
                    assertEquals(argument, expectedCrossings, crossings)
                    val expectedSpans = when (argument) {
                        "inside" -> listOf(96, 0, 0, 0)
                        "wrap_x" -> listOf(34, 62, 0, 0)
                        "wrap_y" -> listOf(34, 0, 62, 0)
                        else -> listOf(0, 34, 34, 28)
                    }
                    assertEquals(argument, expectedSpans, spans.toList())
                    assertEquals(initial.snake, state.snake)
                    crossings.clear()
                    spans.fill(0)
                }
            }
        }
    }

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
