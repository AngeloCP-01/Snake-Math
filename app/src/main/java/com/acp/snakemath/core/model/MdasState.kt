package com.acp.snakemath.core.model

enum class MdasStatus { READY, RUNNING, GAME_OVER }

data class AnsweredQuestion(val number: Int, val question: MathQuestion, val chosenValue: Int) {
    val isCorrect: Boolean get() = chosenValue == question.answer
}

/**
 * Owned read-only snapshot, with head-first body order. The body may cross itself.
 * [direction] is the last committed heading; [plannedMove] holds the active one while RUNNING.
 * GAME_OVER has no plan or queue, keeps the last question and the two apples not eaten.
 * [lastAnswer] keeps the previous question after the next one appears.
 * Collection inputs are copied, including during [copy].
 */
class MdasState(
    val config: MdasConfig,
    snake: List<GridPoint>,
    override val direction: Direction,
    pendingTurns: List<Direction>,
    val question: MathQuestion,
    val questionNumber: Int,
    answers: List<AnswerApple>,
    val lives: Int,
    override val score: Int,
    val status: MdasStatus,
    override val plannedMove: PlannedMove?,
    val lastAnswer: AnsweredQuestion?,
    override val coins: Int = 0,
    /** Null keeps gold coins off. */
    val coinField: CoinField? = null,
) : RoundState {
    override val goldCoin: GoldCoin? get() = coinField?.coin
    override val board: BoardSize get() = config.board
    override val snake: List<GridPoint> = snake.toList()
    val pendingTurns: List<Direction> = pendingTurns.toList()
    val answers: List<AnswerApple> = answers.toList()

    internal fun copy(
        snake: List<GridPoint> = this.snake,
        direction: Direction = this.direction,
        pendingTurns: List<Direction> = this.pendingTurns,
        question: MathQuestion = this.question,
        questionNumber: Int = this.questionNumber,
        answers: List<AnswerApple> = this.answers,
        lives: Int = this.lives,
        score: Int = this.score,
        status: MdasStatus = this.status,
        plannedMove: PlannedMove? = this.plannedMove,
        lastAnswer: AnsweredQuestion? = this.lastAnswer,
        coins: Int = this.coins,
        coinField: CoinField? = this.coinField,
    ): MdasState = MdasState(
        config, snake, direction, pendingTurns, question, questionNumber, answers, lives, score, status,
        plannedMove, lastAnswer, coins, coinField,
    )
}
