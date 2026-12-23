package com.acp.snakemath.core.game

import com.acp.snakemath.core.model.Direction

/** Returns the same [pending] instance when the turn is rejected. */
internal fun queueTurn(pending: List<Direction>, active: Direction, turn: Direction): List<Direction> {
    val previous = pending.lastOrNull() ?: active
    return if (pending.size >= MAX_PENDING_TURNS || turn == previous || turn == previous.opposite()) pending
    else pending + turn
}

private const val MAX_PENDING_TURNS = 2
