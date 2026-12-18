package com.acp.snakemath.feature.classic

import com.acp.snakemath.core.game.ClassicEngine
import com.acp.snakemath.core.model.BoardSize
import com.acp.snakemath.core.model.GridPoint
import org.junit.Assert.*
import org.junit.Test

class ClassicMeshCourseTest {
    @Test fun sameLapOnBothBoards() {
        for (placement in listOf("inside", "wrap_x", "wrap_y", "wrap_xy")) {
            val phone = matchedClassicCourse(BoardSize(12, 16), placement)
            val tablet = matchedClassicCourse(BoardSize(20, 16), placement)
            val previous = ClassicRendererReplayCourse.entries.single { it.argument == placement }
            assertEquals(previous.config.board, phone.config.board)
            assertEquals(previous.config.initialSnake, phone.config.initialSnake)
            assertEquals(previous.config.initialDirection, phone.config.initialDirection)
            assertEquals(previous.apple, phone.apple)
            val phoneMoves = checkedLap(phone)
            val tabletMoves = checkedLap(tablet)
            assertEquals(phoneMoves, tabletMoves)
            assertEquals(previous.expectedCrossings(192, if (placement in listOf("wrap_x", "wrap_xy")) listOf(24, 72) else emptyList()),
                phoneMoves[0])
            assertEquals(previous.expectedCrossings(192, if (placement in listOf("wrap_y", "wrap_xy")) listOf(48, 96) else emptyList()),
                phoneMoves[1])
        }
    }

    private fun checkedLap(course: MatchedClassicCourse): List<List<Int>> {
        val initial = ClassicEngine.create(course.config) { course.appleIndex }
        var state = ClassicEngine.turn(initial, course.headingAt(0))
        val board = course.config.board
        var history = course.config.initialSnake
        val crossing = List(4) { mutableListOf<Int>() }
        for (step in 0 until 192) {
            val direction = course.headingAt(step)
            val destination = board.neighbor(history.first(), direction)
            val next = course.headingAt(step + 1)
            if (next != direction) state = ClassicEngine.turn(state, next)
            assertEquals(direction, state.plannedMove!!.direction)
            assertEquals(destination, state.plannedMove!!.destination)
            assertFalse(state.plannedMove!!.grows || state.plannedMove!!.hitsBody)
            recordCrossing(history.first(), destination, step + 1, crossing[0], crossing[1])
            recordCrossing(history.last(), history[history.lastIndex - 1], step + 1, crossing[2], crossing[3])
            history = listOf(destination) + history.dropLast(1)
            state = ClassicEngine.tick(state) { error("Matched course grew") }
            assertEquals(history, state.snake)
            assertEquals(direction, state.direction)
            assertEquals(course.apple, state.apple)
            assertEquals(0, state.score)
        }
        assertEquals(course.config.initialSnake, state.snake)
        return crossing
    }

    private fun recordCrossing(a: GridPoint, b: GridPoint, step: Int, x: MutableList<Int>, y: MutableList<Int>) {
        if (kotlin.math.abs(a.x - b.x) > 1) x.add(step)
        if (kotlin.math.abs(a.y - b.y) > 1) y.add(step)
    }
}
