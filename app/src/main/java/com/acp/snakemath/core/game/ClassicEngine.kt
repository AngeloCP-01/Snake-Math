package com.acp.snakemath.core.game

import com.acp.snakemath.core.model.ClassicConfig
import com.acp.snakemath.core.model.ClassicState
import com.acp.snakemath.core.model.ClassicStatus
import com.acp.snakemath.core.model.Direction
import com.acp.snakemath.core.model.GridPoint
import com.acp.snakemath.core.model.PlannedMove

/** Stateless Classic rules. The caller owns the snapshot, clock and random source. */
object ClassicEngine {
    fun turn(state: ClassicState, direction: Direction): ClassicState = when (state.status) {
        ClassicStatus.READY -> {
            if (direction == state.direction.opposite()) state
            else state.copy(status = ClassicStatus.RUNNING, plannedMove = plan(state, direction))
        }
        ClassicStatus.RUNNING -> {
            val previous = state.pendingTurns.lastOrNull() ?: checkNotNull(state.plannedMove).direction
            if (state.pendingTurns.size >= MAX_PENDING_TURNS || direction == previous || direction == previous.opposite()) {
                state
            } else state.copy(pendingTurns = state.pendingTurns + direction)
        }
        ClassicStatus.GAME_OVER, ClassicStatus.COMPLETED -> state
    }

    fun tick(state: ClassicState, chooseIndex: (Int) -> Int): ClassicState {
        if (state.status != ClassicStatus.RUNNING) return state
        val move = checkNotNull(state.plannedMove)
        if (move.hitsBody) return state.copy(
            direction = move.direction,
            pendingTurns = emptyList(),
            status = ClassicStatus.GAME_OVER,
            plannedMove = null,
        )

        val snake = listOf(move.destination) + if (move.grows) state.snake else state.snake.dropLast(1)
        val score = state.score + if (move.grows) SCORE_PER_APPLE else 0
        // Completion precedes replacement selection, so the last apple needs no random choice.
        if (snake.size == state.config.board.columns * state.config.board.rows) return state.copy(
            snake = snake,
            direction = move.direction,
            pendingTurns = emptyList(),
            apple = null,
            score = score,
            status = ClassicStatus.COMPLETED,
            plannedMove = null,
        )

        val moved = state.copy(
            snake = snake,
            direction = move.direction,
            apple = if (move.grows) checkNotNull(ClassicAppleSpawner.spawn(state.config.board, snake, chooseIndex))
                else state.apple,
            score = score,
        )
        val nextDirection = moved.pendingTurns.firstOrNull() ?: moved.direction
        return moved.copy(
            pendingTurns = moved.pendingTurns.drop(1),
            plannedMove = plan(moved, nextDirection),
        )
    }

    private fun plan(state: ClassicState, direction: Direction): PlannedMove {
        val destination = state.config.board.neighbor(state.snake.first(), direction)
        val grows = destination == state.apple
        return PlannedMove(direction, destination, grows, hitsClassicBody(state.snake, destination, grows))
    }

    fun create(config: ClassicConfig, chooseIndex: (Int) -> Int): ClassicState = ClassicState(
        config = config,
        snake = config.initialSnake,
        direction = config.initialDirection,
        pendingTurns = emptyList(),
        apple = checkNotNull(ClassicAppleSpawner.spawn(config.board, config.initialSnake, chooseIndex)),
        score = 0,
        status = ClassicStatus.READY,
        plannedMove = null,
    )

    private const val MAX_PENDING_TURNS = 2
    private const val SCORE_PER_APPLE = 10
}

/** The current tail vacates only on a non-growing move. */
internal fun hitsClassicBody(snake: List<GridPoint>, destination: GridPoint, grows: Boolean): Boolean {
    val occupiedCount = snake.size - if (grows) 0 else 1
    return (0 until occupiedCount).any { snake[it] == destination }
}
