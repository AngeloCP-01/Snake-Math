package com.acp.snakemath.core.model

enum class ClassicStatus { READY, RUNNING, GAME_OVER, COMPLETED }

/**
 * Owned read-only snapshot, with head-first body order.
 * [direction] is the last committed heading, except GAME_OVER records the attempted heading.
 * GAME_OVER keeps the last valid body frozen; [plannedMove] holds the active heading while RUNNING.
 * Engine-produced RUNNING states have one plan, READY/terminal states have none.
 * Only COMPLETED has no apple; all other states retain an apple outside the body.
 * A null [cricketGroup] disables crickets. An empty group still tracks appearance deadlines.
 * Terminal queues are empty. Collection inputs are copied, including during [copy].
 */
class ClassicState(
    val config: ClassicConfig,
    snake: List<GridPoint>,
    override val direction: Direction,
    pendingTurns: List<Direction>,
    val apple: GridPoint?,
    override val score: Int,
    val status: ClassicStatus,
    override val plannedMove: PlannedMove?,
    val cricketGroup: CricketGroup? = null,
    val pendingGrowth: Int = 0,
    override val coins: Int = 0,
    /** Null keeps gold coins off. */
    val coinField: CoinField? = null,
) : RoundState {
    override val goldCoin: GoldCoin? get() = coinField?.coin
    override val board: BoardSize get() = config.board
    override val snake: List<GridPoint> = snake.toList()
    val pendingTurns: List<Direction> = pendingTurns.toList()

    internal fun copy(
        snake: List<GridPoint> = this.snake,
        direction: Direction = this.direction,
        pendingTurns: List<Direction> = this.pendingTurns,
        apple: GridPoint? = this.apple,
        score: Int = this.score,
        status: ClassicStatus = this.status,
        plannedMove: PlannedMove? = this.plannedMove,
        cricketGroup: CricketGroup? = this.cricketGroup,
        pendingGrowth: Int = this.pendingGrowth,
        coins: Int = this.coins,
        coinField: CoinField? = this.coinField,
    ): ClassicState = ClassicState(
        config, snake, direction, pendingTurns, apple, score, status, plannedMove, cricketGroup, pendingGrowth,
        coins, coinField,
    )
}
