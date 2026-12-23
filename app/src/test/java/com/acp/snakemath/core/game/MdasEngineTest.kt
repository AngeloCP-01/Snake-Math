package com.acp.snakemath.core.game

import com.acp.snakemath.core.model.*
import com.acp.snakemath.core.model.Direction.DOWN
import com.acp.snakemath.core.model.Direction.LEFT
import com.acp.snakemath.core.model.Direction.RIGHT
import com.acp.snakemath.core.model.Direction.UP
import com.acp.snakemath.testutil.ScriptedDraws
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class MdasEngineTest {
    private val noDraws: (Int) -> Int = { error("No draw expected") }
    private val question = MathQuestion(
        MathExpression(listOf(5, 3, 2), listOf(MathOperator.ADD, MathOperator.MULTIPLY)), 11, listOf(16, 11, 13))
    private val start = listOf(GridPoint(7, 8), GridPoint(6, 8), GridPoint(5, 8))
    private val elsewhere = GridPoint(0, 2)
    private val loop = listOf(GridPoint(5, 5), GridPoint(5, 6), GridPoint(4, 6), GridPoint(4, 5),
        GridPoint(4, 4), GridPoint(5, 4), GridPoint(6, 4))

    /** A ready round with the apple under test at [at] and the other two out of the way. */
    private fun round(
        underTest: Int = 11,
        at: GridPoint = GridPoint(8, 8),
        snake: List<GridPoint> = start,
        direction: Direction = RIGHT,
        config: MdasConfig = MdasConfig.phone(MdasDifficulty.HARD),
    ): MdasState {
        val random = Random(25)
        val others = (question.options - underTest).zip(listOf(GridPoint(0, 0), GridPoint(0, 1)))
            .map { (value, cell) -> AnswerApple(value, cell) }
        return MdasEngine.create(config, random::nextInt, random::nextInt).copy(snake = snake, direction = direction,
            question = question, answers = listOf(AnswerApple(underTest, at)) + others)
    }

    private fun tick(state: MdasState, seed: Int = 25): MdasState {
        val random = Random(seed)
        return MdasEngine.tick(state, random::nextInt, random::nextInt)
    }

    @Test fun newRoundIsReadyWithFiveLives() {
        for (difficulty in MdasDifficulty.entries) {
            for (config in listOf(MdasConfig.phone(difficulty), MdasConfig.tablet(difficulty))) {
                val random = Random(25)
                val state = MdasEngine.create(config, random::nextInt, random::nextInt)
                assertEquals(MdasStatus.READY, state.status)
                assertEquals(config.start.initialSnake, state.snake)
                assertEquals(5, state.lives)
                assertEquals(0, state.score)
                assertEquals(1, state.questionNumber)
                assertNull(state.plannedMove)
                assertNull(state.lastAnswer)
                assertEquals(state.question.options, state.answers.map { it.value })
            }
        }
    }

    @Test fun correctAnswerScoresAndGrows() {
        val running = MdasEngine.turn(round(), RIGHT)
        assertEquals(PlannedMove(RIGHT, GridPoint(8, 8), grows = true, hitsBody = false, collectsApple = true),
            running.plannedMove)

        val after = tick(running)
        assertEquals(10, after.score)
        assertEquals(5, after.lives)
        assertEquals(listOf(GridPoint(8, 8)) + start, after.snake)
        assertEquals(2, after.questionNumber)
        assertTrue(checkNotNull(after.lastAnswer).isCorrect)
        assertNotEquals(question.expression, after.question.expression)
        assertEquals(after.question.options, after.answers.map { it.value })
        assertEquals(3, after.answers.map { it.cell }.toSet().size)
    }

    @Test fun wrongAnswerCostsOneLife() {
        val running = MdasEngine.turn(round(underTest = 16), RIGHT)
        val plan = checkNotNull(running.plannedMove)
        assertFalse(plan.grows)
        assertTrue(plan.collectsApple)

        val after = tick(running)
        assertEquals(0, after.score)
        assertEquals(4, after.lives)
        assertEquals(listOf(GridPoint(8, 8), GridPoint(7, 8), GridPoint(6, 8)), after.snake)
        assertEquals(2, after.questionNumber)
        assertEquals(AnsweredQuestion(1, question, 16), after.lastAnswer)
        assertEquals(11, checkNotNull(after.lastAnswer).question.answer)
    }

    @Test fun lastWrongAnswerEndsTheRound() {
        val running = MdasEngine.turn(MdasEngine.turn(round(underTest = 16).copy(lives = 1), RIGHT), UP)
        assertEquals(listOf(UP), running.pendingTurns)

        val over = MdasEngine.tick(running, noDraws, noDraws)
        assertEquals(MdasStatus.GAME_OVER, over.status)
        assertEquals(0, over.lives)
        assertEquals(GridPoint(8, 8), over.snake.first())
        assertNull(over.plannedMove)
        assertTrue(over.pendingTurns.isEmpty())
        assertSame(question, over.question)
        assertEquals(1, over.questionNumber)
        assertEquals(running.answers.drop(1), over.answers)
        assertEquals(16, checkNotNull(over.lastAnswer).chosenValue)
        assertSame(over, MdasEngine.turn(over, UP))
        assertSame(over, MdasEngine.tick(over, noDraws, noDraws))
    }

    @Test fun plainMoveChangesOnlyTheSnake() {
        val start = round(at = elsewhere)
        val running = MdasEngine.turn(
            start.copy(score = 30, lives = 3, lastAnswer = AnsweredQuestion(1, start.question, 16)), RIGHT)
        val after = MdasEngine.tick(running, noDraws, noDraws)
        assertEquals(listOf(GridPoint(8, 8), GridPoint(7, 8), GridPoint(6, 8)), after.snake)
        assertSame(running.question, after.question)
        assertEquals(running.answers, after.answers)
        assertEquals(30, after.score)
        assertEquals(3, after.lives)
        assertSame(running.lastAnswer, after.lastAnswer)
    }

    @Test fun answeredQuestionIsNotAskedAgain() {
        // The first five draws rebuild 5 + 3 × 2, so the engine must draw again and get 5 + 3 × 3.
        val draws = ScriptedDraws(0, 0, 4, 1, 0, 0, 0, 4, 1, 1, 0, 0, 0)
        val after = MdasEngine.tick(MdasEngine.turn(round(), RIGHT), draws, { 0 })
        assertEquals(listOf(5, 3, 3), after.question.expression.operands)
        draws.assertSpent()
    }

    @Test fun answersWorkAcrossEveryEdge() {
        for (config in listOf(MdasConfig.phone(MdasDifficulty.HARD), MdasConfig.tablet(MdasDifficulty.HARD))) {
            val right = config.board.columns - 1
            val bottom = config.board.rows - 1
            val edges = listOf(
                Triple(RIGHT, listOf(GridPoint(right, 5), GridPoint(right - 1, 5), GridPoint(right - 2, 5)), GridPoint(0, 5)),
                Triple(LEFT, listOf(GridPoint(0, 5), GridPoint(1, 5), GridPoint(2, 5)), GridPoint(right, 5)),
                Triple(DOWN, listOf(GridPoint(5, bottom), GridPoint(5, bottom - 1), GridPoint(5, bottom - 2)), GridPoint(5, 0)),
                Triple(UP, listOf(GridPoint(5, 0), GridPoint(5, 1), GridPoint(5, 2)), GridPoint(5, bottom)),
            )
            for ((direction, snake, apple) in edges) for (value in listOf(11, 16)) {
                val correct = value == 11
                val running = MdasEngine.turn(round(value, apple, snake, direction, config), direction)
                assertEquals(PlannedMove(direction, apple, grows = correct, hitsBody = false, collectsApple = true),
                    running.plannedMove)
                val after = tick(running)
                assertEquals(apple, after.snake.first())
                assertEquals(if (correct) 4 else 3, after.snake.size)
                assertEquals(if (correct) 10 else 0, after.score)
                assertEquals(if (correct) 5 else 4, after.lives)
            }
        }
    }

    @Test fun bodyIsNotAnObstacle() {
        val running = MdasEngine.turn(round(at = elsewhere, snake = loop, direction = UP), UP)
        assertFalse(checkNotNull(running.plannedMove).hitsBody)

        val after = MdasEngine.tick(running, noDraws, noDraws)
        assertEquals(MdasStatus.RUNNING, after.status)
        assertEquals(7, after.snake.size)
        assertEquals(2, after.snake.count { it == GridPoint(5, 4) })
        assertEquals(running.lives, after.lives)
        assertEquals(running.score, after.score)
        assertSame(running.question, after.question)
    }

    @Test fun answerOnTheBodyCountsOnce() {
        val running = MdasEngine.turn(round(at = GridPoint(5, 4), snake = loop, direction = UP), UP)
        val after = tick(running)
        assertEquals(8, after.snake.size)
        assertEquals(10, after.score)
        assertEquals(2, after.questionNumber)
    }

    @Test fun newApplesAvoidTheQueuedPath() {
        val path = listOf(GridPoint(8, 8), GridPoint(8, 7))
        // With (8, 7) as the only clear cell, only its role as the next cell keeps apples off it.
        val crowded = listOf(start.first()) + (0 until 16).flatMap { y -> (0 until 12).map { x -> GridPoint(x, y) } }
            .filter { it != start.first() && it !in path }
        for (snake in listOf(start, crowded)) {
            val running = MdasEngine.turn(MdasEngine.turn(round(snake = snake), RIGHT), UP)
            for (seed in 0 until 200) {
                val after = tick(running, seed)
                assertEquals(GridPoint(8, 7), checkNotNull(after.plannedMove).destination)
                assertTrue("seed $seed", after.answers.none { it.cell in path })
            }
        }
    }

    @Test fun turnsFollowTheClassicRules() {
        val ready = round(at = elsewhere)
        assertSame(ready, MdasEngine.turn(ready, LEFT))

        val running = MdasEngine.turn(ready, RIGHT)
        assertSame(running, MdasEngine.turn(running, RIGHT))
        assertSame(running, MdasEngine.turn(running, LEFT))
        val once = MdasEngine.turn(running, UP)
        assertSame(once, MdasEngine.turn(once, UP))
        assertSame(once, MdasEngine.turn(once, DOWN))
        val twice = MdasEngine.turn(once, LEFT)
        assertEquals(listOf(UP, LEFT), twice.pendingTurns)
        assertSame(twice, MdasEngine.turn(twice, DOWN))

        val first = MdasEngine.tick(twice, noDraws, noDraws)
        assertEquals(RIGHT, first.direction)
        assertEquals(UP, checkNotNull(first.plannedMove).direction)
        assertEquals(listOf(LEFT), first.pendingTurns)
        val second = MdasEngine.tick(first, noDraws, noDraws)
        assertEquals(UP, second.direction)
        assertEquals(LEFT, checkNotNull(second.plannedMove).direction)
        assertTrue(second.pendingTurns.isEmpty())
    }

    @Test fun snapshotsKeepTheirOwnLists() {
        val source = round()
        val snake = source.snake.toMutableList()
        val turns = mutableListOf(UP)
        val answers = source.answers.toMutableList()
        val state = MdasState(source.config, snake, RIGHT, turns, question, 1, answers, 5, 0,
            MdasStatus.READY, plannedMove = null, lastAnswer = null)
        snake.clear()
        turns.clear()
        answers.clear()
        assertEquals(start, state.snake)
        assertEquals(listOf(UP), state.pendingTurns)
        assertEquals(source.answers, state.answers)
    }

    @Test fun configNeedsLivesAndRoom() {
        val cells = listOf(GridPoint(1, 0), GridPoint(0, 0))
        assertThrows(IllegalArgumentException::class.java) {
            MdasConfig(ClassicConfig.phone(), MdasDifficulty.EASY, startingLives = 0)
        }
        assertThrows(IllegalArgumentException::class.java) {
            MdasConfig(ClassicConfig(BoardSize(2, 2), cells, RIGHT), MdasDifficulty.EASY)
        }
        MdasConfig(ClassicConfig(BoardSize(2, 3), cells, RIGHT), MdasDifficulty.EASY)
    }
}
