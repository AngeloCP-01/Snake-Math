package com.acp.snakemath.core.ui.drawing

import com.acp.snakemath.core.model.Direction
import com.acp.snakemath.core.model.GridPoint
import com.acp.snakemath.core.model.ClassicState
import com.acp.snakemath.feature.game.GamePhase
import com.acp.snakemath.feature.game.GameUiState

internal object ClassicTraceFacts {
    data class SwipeOutcome(val outcome: String, val queueDepth: Int, val affectedPlan: Long?)

    fun swipeOutcome(before: GameUiState, direction: Direction, after: ClassicState?): SwipeOutcome {
        val depth = before.classic.pendingTurns.size
        val head = before.history.headOrdinal
        return when {
            after == null -> SwipeOutcome("blocked", depth, null)
            after === before.classic -> SwipeOutcome("rejected", depth, null)
            before.phase == GamePhase.READY && after.plannedMove?.direction == direction ->
                SwipeOutcome("ready", depth, head)
            before.phase == GamePhase.RUNNING && after.pendingTurns.lastOrNull() == direction ->
                SwipeOutcome("queued", depth, head + 1 + depth)
            else -> SwipeOutcome("blocked", depth, null)
        }
    }

    data class Plan(val session: Long, val head: Long, val length: Int, val direction: Direction,
        val turn: Boolean, val headWrap: Boolean, val destination: GridPoint)

    data class Commit(val plan: Plan, val head: Long, val length: Int, val headWrap: Boolean,
        val tailWrap: Boolean)

    fun plan(state: GameUiState): Plan? {
        val move = state.classic.plannedMove ?: return null
        return Plan(state.sessionId, state.history.headOrdinal, state.classic.snake.size, move.direction,
            move.direction != state.classic.direction,
            crosses(state.classic.snake.first(), move.destination, move.direction.dx, move.direction.dy),
            move.destination)
    }

    fun commit(before: GameUiState, after: GameUiState): Commit? {
        val history = before.history
        if (before.sessionId != after.sessionId || after.history.headOrdinal != history.headOrdinal + 1) return null
        val plan = plan(before) ?: return null
        val oldSnake = before.classic.snake
        val newSnake = after.classic.snake
        val tailWrap = if (history.tailOrdinal != after.history.tailOrdinal) {
            val tailIndex = (history.tailOrdinal - history.visits.first().ordinal).toInt()
            val tail = history.visits[tailIndex].point
            val next = history.visits[tailIndex + 1].point
            crosses(oldSnake.last(), newSnake.last(), (next.x - tail.x).toInt(), (next.y - tail.y).toInt())
        } else false
        return Commit(plan, after.history.headOrdinal, newSnake.size,
            crosses(oldSnake.first(), newSnake.first(), plan.direction.dx, plan.direction.dy), tailWrap)
    }

    private fun crosses(before: GridPoint, after: GridPoint, dx: Int, dy: Int) =
        before.x + dx != after.x || before.y + dy != after.y
}
