package com.acp.snakemath.core.model

enum class ClassicStatus { READY, RUNNING, GAME_OVER, COMPLETED }

/**
 * Owned read-only snapshot, with head-first body order.
 * [direction] is the last committed heading, except GAME_OVER records the attempted heading.
 * GAME_OVER keeps the last valid body frozen; [plannedMove] holds the active heading while RUNNING.
 * Engine-produced RUNNING states have one plan, READY/terminal states have none.
 * Only COMPLETED has no apple; all other states retain an apple outside the body.
 * Terminal queues are empty. Collection inputs are copied, including during [copy].
 */
class ClassicState(
    val config: ClassicConfig,
    snake: List<GridPoint>,
    val direction: Direction,
    pendingTurns: List<Direction>,
    val apple: GridPoint?,
    val score: Int,
    val status: ClassicStatus,
    val plannedMove: PlannedMove?,
) {
    val snake: List<GridPoint> = snake.toList()
    val pendingTurns: List<Direction> = pendingTurns.toList()

    internal fun copy(
        snake: List<GridPoint> = this.snake,
        direction: Direction = this.direction,
        pendingTurns: List<Direction> = this.pendingTurns,
        apple: GridPoint? = this.apple,
        score: Int = this.score,
        status: ClassicStatus = this.status,
        plannedMove: PlannedMove? = this.plannedMove,
    ): ClassicState = ClassicState(config, snake, direction, pendingTurns, apple, score, status, plannedMove)
}
