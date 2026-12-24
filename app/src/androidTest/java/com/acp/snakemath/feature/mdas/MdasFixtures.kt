package com.acp.snakemath.feature.mdas

import com.acp.snakemath.core.game.MdasEngine
import com.acp.snakemath.core.math.MathEvaluator
import com.acp.snakemath.core.model.*
import com.acp.snakemath.core.ui.drawing.RenderHistoryReducer
import com.acp.snakemath.feature.game.*

/** 5 + 3 × 2, with the options 16, 11 and 13. */
internal val MIXED = MathExpression(listOf(5, 3, 2), listOf(MathOperator.ADD, MathOperator.MULTIPLY))

/** The real answer as the second option, the guava, between two wrong ones. */
internal fun questionFor(expression: MathExpression): MathQuestion {
    val answer = checkNotNull(MathEvaluator.evaluate(expression))
    return MathQuestion(expression, answer, listOf(answer + 5, answer, answer + 2))
}

/**
 * The three fruits stand apart from the snake. GAME_OVER is a one-life round ticked onto the orange,
 * the first option.
 */
internal fun mdasFixture(phase: GamePhase = GamePhase.READY, tablet: Boolean = false, score: Int = 0,
    lives: Int = 5, expression: MathExpression = MIXED, answered: AnsweredQuestion? = null,
    best: Int? = null): GameUiState {
    val config = if (tablet) MdasConfig.tablet(MdasDifficulty.HARD) else MdasConfig.phone(MdasDifficulty.HARD)
    val question = questionFor(expression)
    val cells = if (tablet) listOf(GridPoint(4, 5), GridPoint(16, 2), GridPoint(15, 13))
        else listOf(GridPoint(2, 5), GridPoint(10, 2), GridPoint(9, 13))
    fun apples(at: List<GridPoint>) = question.options.zip(at) { value, cell -> AnswerApple(value, cell) }
    var round = MdasEngine.create(config, { 0 }, { 0 }).copy(question = question, answers = apples(cells),
        score = score, lives = lives, lastAnswer = answered, questionNumber = (answered?.number ?: 0) + 1)
    var history = RenderHistoryReducer.reset(1, config.board, round.snake)
    if (phase == GamePhase.GAME_OVER) {
        val ahead = config.board.neighbor(round.snake.first(), round.direction)
        round = MdasEngine.turn(round.copy(lives = 1, answers = apples(listOf(ahead) + cells.drop(1))),
            round.direction)
        history = RenderHistoryReducer.commit(history, round.plannedMove!!)
        round = MdasEngine.tick(round, { 0 }, { 0 })
    } else if (phase == GamePhase.RUNNING || phase == GamePhase.PAUSED) {
        round = MdasEngine.turn(round, round.direction)
    }
    return GameUiState(1, round, phase, history, true, GameInterval(240, 0, null), true, best = best)
}

/** The same round asking [question], with its options on the same three fruits. */
internal fun GameUiState.asking(question: MathQuestion): GameUiState = copy(round = mdas.copy(question = question,
    answers = mdas.answers.zip(question.options) { apple, value -> AnswerApple(value, apple.cell) }))
