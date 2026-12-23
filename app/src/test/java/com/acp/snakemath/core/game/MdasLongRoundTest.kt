package com.acp.snakemath.core.game

import com.acp.snakemath.core.model.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random

class MdasLongRoundTest {
    private val config = MdasConfig.phone(MdasDifficulty.HARD)
    private val board = config.board

    @Test fun longBodyKeepsEveryRuleForTwentyThousandMoves() {
        // Walk from the tail, stepping down every fifth move, then put the head first.
        val steps = List(399) { if (it % 5 == 4) Direction.DOWN else Direction.RIGHT }
        val snake = steps.runningFold(GridPoint(0, 0), board::neighbor).asReversed()
        assertEquals(400, snake.size)
        play(snake, steps.last(), ticks = 20_000)
    }

    @Test fun fullyCoveredBoardKeepsEveryRule() {
        val snake = (0 until board.rows).flatMap { y ->
            (0 until board.columns).map { x -> GridPoint(if (y % 2 == 0) x else board.columns - 1 - x, y) }
        }.asReversed()
        assertEquals(192, snake.toSet().size)
        play(snake, Direction.LEFT, ticks = 2_000)
    }

    private fun play(snake: List<GridPoint>, heading: Direction, ticks: Int) {
        assertNeighbors(snake)
        val random = Random(25)
        var state = MdasEngine.turn(MdasEngine.create(config, random::nextInt, random::nextInt)
            .copy(snake = snake, direction = heading), heading)
        var correct = 0
        var wrong = 0
        var wrapped = 0
        repeat(ticks) {
            state = MdasEngine.turn(state.copy(lives = 5), Direction.entries[random.nextInt(4)])
            val before = state
            state = MdasEngine.tick(before, random::nextInt, random::nextInt)

            val answered = state.questionNumber != before.questionNumber
            val gained = answered && checkNotNull(state.lastAnswer).isCorrect
            if (gained) correct++ else if (answered) wrong++
            val from = before.snake.first()
            val to = state.snake.first()
            if (abs(from.x - to.x) > 1 || abs(from.y - to.y) > 1) wrapped++

            assertEquals(before.snake.size + if (gained) 1 else 0, state.snake.size)
            assertEquals(10 * correct, state.score)
            assertEquals(if (answered && !gained) 4 else 5, state.lives)
            assertNeighbors(state.snake)
            val cells = state.answers.map { it.cell }
            assertEquals(3, cells.toSet().size)
            assertEquals(state.question.options, state.answers.map { it.value })
            val plan = checkNotNull(state.plannedMove)
            if (answered) {
                assertFalse(state.snake.first() in cells)
                assertFalse(plan.destination in cells)
            }
            assertFalse(plan.hitsBody)
            assertEquals(MdasStatus.RUNNING, state.status)
        }
        assertTrue("$correct correct, $wrong wrong, $wrapped wrapped", correct > 0 && wrong > 0 && wrapped > 0)
    }

    private fun assertNeighbors(snake: List<GridPoint>) {
        for (i in 1 until snake.size) {
            assertTrue("Body entries $i", Direction.entries.any { board.neighbor(snake[i], it) == snake[i - 1] })
        }
    }
}
