package com.acp.snakemath.core.ui.drawing

import com.acp.snakemath.core.model.ClassicState
import com.acp.snakemath.core.model.Direction
import com.acp.snakemath.core.model.GOLD_COIN_STAY_MILLIS
import com.acp.snakemath.core.model.GridPoint
import com.acp.snakemath.core.model.PlannedMove

data class SnakeRenderPose(val history: RenderHistory, val committedHeading: Direction,
    val plannedMove: PlannedMove?, val firstInterval: Boolean)
/** The three MDAS answer fruits, in the order the question card lists them. */
enum class Fruit { ORANGE, GUAVA, APPLE }

/** A fruit on the board. Classic has the plain apple; [scale] enlarges the answer fruits. */
data class RenderApple(val cell: GridPoint, val fruit: Fruit = Fruit.APPLE, val scale: Float = 1f)

/**
 * The gold coin on the board. [millisLeft] is what it has left when the current interval of [tickMillis]
 * begins.
 */
data class RenderCoin(val cell: GridPoint, val millisLeft: Long, val tickMillis: Long) {
    /** How much of the ring is left, from 1 down to 0, this [fraction] into the interval. */
    fun ringAt(fraction: Float): Float =
        ((millisLeft - fraction * tickMillis) / GOLD_COIN_STAY_MILLIS).coerceIn(0f, 1f)
}

object ClassicRenderAdapter {
    fun pose(state: ClassicState, history: RenderHistory, firstInterval: Boolean) =
        SnakeRenderPose(history, state.direction, state.plannedMove, firstInterval)
}
