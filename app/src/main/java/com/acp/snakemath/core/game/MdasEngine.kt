package com.acp.snakemath.core.game

import com.acp.snakemath.core.math.QuestionGenerator
import com.acp.snakemath.core.model.AnswerApple
import com.acp.snakemath.core.model.AnsweredQuestion
import com.acp.snakemath.core.model.CoinField
import com.acp.snakemath.core.model.CoinValues
import com.acp.snakemath.core.model.Direction
import com.acp.snakemath.core.model.GridPoint
import com.acp.snakemath.core.model.MathQuestion
import com.acp.snakemath.core.model.MdasConfig
import com.acp.snakemath.core.model.MdasState
import com.acp.snakemath.core.model.MdasStatus
import com.acp.snakemath.core.model.PlannedMove

/** Stateless MDAS rules. The caller owns the snapshot, clock and random sources. */
object MdasEngine {
    fun create(config: MdasConfig, chooseMath: (Int) -> Int, chooseCell: (Int) -> Int,
        enableGoldCoins: Boolean = false): MdasState {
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
            coinField = if (enableGoldCoins) CoinField() else null,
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

    /** For a round without a clock: no gold coin comes or goes. */
    fun tick(state: MdasState, chooseMath: (Int) -> Int, chooseCell: (Int) -> Int): MdasState =
        tick(state, 0L, chooseMath, chooseCell) { 0 }

    fun tick(state: MdasState, activeMillis: Long, chooseMath: (Int) -> Int, chooseCell: (Int) -> Int,
        chooseCoin: (Int) -> Int): MdasState {
        if (state.status != MdasStatus.RUNNING) return state
        val move = checkNotNull(state.plannedMove)
        val snake = listOf(move.destination) + if (move.grows) state.snake else state.snake.dropLast(1)
        val nextDirection = state.pendingTurns.firstOrNull() ?: move.direction
        val eaten = state.answers.firstOrNull { it.cell == move.destination }
        var moved = state.copy(snake = snake, direction = move.direction)
        if (move.destination == state.goldCoin?.cell) {
            moved = moved.copy(coins = moved.coins + CoinValues.GOLD_COIN,
                coinField = moved.coinField?.copy(coin = null))
        }
        if (eaten != null) moved = answer(moved, eaten, nextDirection, chooseMath, chooseCell)
        if (moved.status == MdasStatus.GAME_OVER) return moved
        val coinField = moved.coinField?.let { field ->
            val taken = moved.snake.toMutableSet()
            moved.answers.forEach { taken.add(it.cell) }
            taken.add(moved.board.neighbor(moved.snake.first(), nextDirection))
            GoldCoinRules.advanceWindow(field, activeMillis, moved.board, taken, chooseCoin)
        }
        moved = moved.copy(coinField = coinField)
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
            coins = state.coins + if (answered.isCorrect) CoinValues.rightAnswer(state.config.difficulty) else 0,
        )
        if (scored.lives == 0) return scored.copy(
            pendingTurns = emptyList(),
            answers = scored.answers - eaten,
            status = MdasStatus.GAME_OVER,
            plannedMove = null,
        )
        val question = QuestionGenerator.next(scored.config.difficulty, scored.question.expression, chooseMath)
        val answers = placeAnswers(scored.config, scored.snake, nextDirection, question, chooseCell,
            scored.goldCoin?.cell)
        return scored.copy(
            question = question,
            questionNumber = scored.questionNumber + 1,
            answers = answers,
            // On a board too small for both, the answers win and the coin goes.
            coinField = if (answers.any { it.cell == scored.goldCoin?.cell }) {
                scored.coinField?.copy(coin = null)
            } else scored.coinField,
        )
    }

    private fun placeAnswers(
        config: MdasConfig,
        snake: List<GridPoint>,
        direction: Direction,
        question: MathQuestion,
        chooseCell: (Int) -> Int,
        coinCell: GridPoint? = null,
    ): List<AnswerApple> = AnswerPlacer.place(config.board, snake,
        config.board.neighbor(snake.first(), direction), question.options, coinCell, chooseCell)

    private fun plan(state: MdasState, direction: Direction): PlannedMove {
        val destination = state.config.board.neighbor(state.snake.first(), direction)
        val answer = state.answers.firstOrNull { it.cell == destination }
        return PlannedMove(direction, destination, grows = answer?.value == state.question.answer,
            hitsBody = false, collectsApple = answer != null)
    }

    private const val SCORE_PER_ANSWER = 10
}
