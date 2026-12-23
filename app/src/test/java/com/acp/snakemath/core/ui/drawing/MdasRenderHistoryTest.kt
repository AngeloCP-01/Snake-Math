package com.acp.snakemath.core.ui.drawing

import com.acp.snakemath.core.game.MdasEngine
import com.acp.snakemath.core.model.*
import com.acp.snakemath.core.model.Direction.DOWN
import com.acp.snakemath.core.model.Direction.LEFT
import com.acp.snakemath.core.model.Direction.RIGHT
import com.acp.snakemath.core.model.Direction.UP
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.floor
import kotlin.random.Random

class MdasRenderHistoryTest {
    private val config = MdasConfig.phone(MdasDifficulty.HARD)
    private val board = config.board
    private val square = listOf(GridPoint(3, 3), GridPoint(3, 4), GridPoint(4, 4), GridPoint(4, 3))

    /** A 12-cell snake wound three times round one square, with the correct apple in its path. */
    private fun looping(correct: Boolean = true): MdasState {
        val random = Random(25)
        val state = MdasEngine.create(config, random::nextInt, random::nextInt)
        val value = if (correct) state.question.answer else state.question.options.first { it != state.question.answer }
        val others = (state.question.options - value).zip(listOf(GridPoint(0, 0), GridPoint(0, 1)))
            .map { (other, cell) -> AnswerApple(other, cell) }
        return state.copy(snake = List(3) { square }.flatten(), direction = UP,
            answers = listOf(AnswerApple(value, GridPoint(4, 4))) + others)
    }

    @Test fun loopingSnakeKeepsEveryVisit() {
        val random = Random(25)
        val turns = listOf(RIGHT, DOWN, LEFT, UP)
        var history = RenderHistoryReducer.reset(1, board, looping().snake)
        var state = MdasEngine.turn(looping(), turns[0])
        repeat(40) { i ->
            state = MdasEngine.turn(state, turns[(i + 1) % 4])
            history = RenderHistoryReducer.commit(history, checkNotNull(state.plannedMove))
            state = MdasEngine.tick(state, random::nextInt, random::nextInt)

            assertMatches(history, state)
            val geometry = buildSnakeGeometry(
                SnakeRenderPose(history, state.direction, state.plannedMove, false), .5f)
            assertTrue(geometry.samples.all { it.point.x.isFinite() && it.point.y.isFinite() &&
                it.tangentRadians.isFinite() && it.distance.isFinite() })
            assertTrue(geometry.headAngleRadians.isFinite() && geometry.tailDistance.isFinite())
            assertTrue(geometry.tailDistance < geometry.headDistance)
        }
        assertEquals(10, state.score)
        assertEquals(13, state.snake.size)
    }

    @Test fun finalWrongAnswerMatchesTheHistory() {
        val random = Random(25)
        var history = RenderHistoryReducer.reset(1, board, looping(correct = false).snake)
        var state = MdasEngine.turn(looping(correct = false).copy(lives = 1), RIGHT)
        state = MdasEngine.turn(state, DOWN)
        repeat(2) {
            history = RenderHistoryReducer.commit(history, checkNotNull(state.plannedMove))
            state = MdasEngine.tick(state, random::nextInt, random::nextInt)
        }
        assertEquals(MdasStatus.GAME_OVER, state.status)
        assertEquals(GridPoint(4, 4), state.snake.first())
        assertMatches(history, state)
    }

    /** The visits from tail to head, wrapped onto the board, are the snake from tail to head. */
    private fun assertMatches(history: RenderHistory, state: MdasState) {
        val visits = history.visits.filter { it.ordinal in history.tailOrdinal..history.headOrdinal }
        assertEquals(state.snake.asReversed(), visits.map {
            GridPoint(floor(it.point.x).toInt().mod(board.columns), floor(it.point.y).toInt().mod(board.rows))
        })
    }
}
