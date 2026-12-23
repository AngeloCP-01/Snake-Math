package com.acp.snakemath.core.game

import com.acp.snakemath.core.math.QuestionGenerator
import com.acp.snakemath.core.model.AnswerApple
import com.acp.snakemath.core.model.AnsweredQuestion
import com.acp.snakemath.core.model.Direction
import com.acp.snakemath.core.model.GridPoint
import com.acp.snakemath.core.model.MathQuestion
import com.acp.snakemath.core.model.MdasConfig
import com.acp.snakemath.core.model.MdasState
import com.acp.snakemath.core.model.MdasStatus
import com.acp.snakemath.core.model.PlannedMove

/** Stateless MDAS rules. The caller owns the snapshot, clock and random sources. */
object MdasEngine {
    fun create(config: MdasConfig, chooseMath: (Int) -> Int, chooseCell: (Int) -> Int): MdasState {
        val snake = config.start.initialSnake
        val direction = config.start.initialDirection
        val question = QuestionGenerator.next(config.difficulty, previous = null, chooseMath)
        return MdasState(
            config = config,
            snake = snake,
            direction = direction,
            pendingTurns = emptyList(),
            question = question,
            questionNumber = 1,
            answers = placeAnswers(config, snake, direction, question, chooseCell),
            lives = config.startingLives,
            score = 0,
            status = MdasStatus.READY,
            plannedMove = null,
            lastAnswer = null,
        )
    }

    fun turn(state: MdasState, direction: Direction): MdasState = when (state.status) {
        MdasStatus.READY -> {
            if (direction == state.direction.opposite()) state
            else state.copy(status = MdasStatus.RUNNING, plannedMove = plan(state, direction))
        }
        MdasStatus.RUNNING -> {
            val turns = queueTurn(state.pendingTurns, checkNotNull(state.plannedMove).direction, direction)
            if (turns === state.pendingTurns) state else state.copy(pendingTurns = turns)
        }
        MdasStatus.GAME_OVER -> state
    }

    fun tick(state: MdasState, chooseMath: (Int) -> Int, chooseCell: (Int) -> Int): MdasState {
        if (state.status != MdasStatus.RUNNING) return state
        val move = checkNotNull(state.plannedMove)
        val snake = listOf(move.destination) + if (move.grows) state.snake else state.snake.dropLast(1)
        val nextDirection = state.pendingTurns.firstOrNull() ?: move.direction
        val eaten = state.answers.firstOrNull { it.cell == move.destination }
        var moved = state.copy(snake = snake, direction = move.direction)
        if (eaten != null) moved = answer(moved, eaten, nextDirection, chooseMath, chooseCell)
        if (moved.status == MdasStatus.GAME_OVER) return moved
        return moved.copy(
            pendingTurns = moved.pendingTurns.drop(1),
            plannedMove = plan(moved, nextDirection),
        )
    }

    /** Scores the eaten apple and, unless it cost the last life, asks the next question. */
    private fun answer(
        state: MdasState,
        eaten: AnswerApple,
        nextDirection: Direction,
        chooseMath: (Int) -> Int,
        chooseCell: (Int) -> Int,
    ): MdasState {
        val answered = AnsweredQuestion(state.questionNumber, state.question, eaten.value)
        val scored = state.copy(
            score = state.score + if (answered.isCorrect) SCORE_PER_ANSWER else 0,
            lives = state.lives - if (answered.isCorrect) 0 else 1,
            lastAnswer = answered,
        )
        if (scored.lives == 0) return scored.copy(
            pendingTurns = emptyList(),
            answers = scored.answers - eaten,
            status = MdasStatus.GAME_OVER,
            plannedMove = null,
        )
        val question = QuestionGenerator.next(scored.config.difficulty, scored.question.expression, chooseMath)
        return scored.copy(
            question = question,
            questionNumber = scored.questionNumber + 1,
            answers = placeAnswers(scored.config, scored.snake, nextDirection, question, chooseCell),
        )
    }

    private fun placeAnswers(
        config: MdasConfig,
        snake: List<GridPoint>,
        direction: Direction,
        question: MathQuestion,
        chooseCell: (Int) -> Int,
    ): List<AnswerApple> = AnswerPlacer.place(
        config.board, snake, config.board.neighbor(snake.first(), direction), question.options, chooseCell)

    private fun plan(state: MdasState, direction: Direction): PlannedMove {
        val destination = state.config.board.neighbor(state.snake.first(), direction)
        val answer = state.answers.firstOrNull { it.cell == destination }
        return PlannedMove(direction, destination, grows = answer?.value == state.question.answer,
            hitsBody = false, collectsApple = answer != null)
    }

    private const val SCORE_PER_ANSWER = 10
}
