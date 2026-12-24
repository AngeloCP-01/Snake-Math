package com.acp.snakemath.core.ui.drawing

import com.acp.snakemath.core.model.ClassicState
import com.acp.snakemath.core.model.Direction
import com.acp.snakemath.core.model.GridPoint
import com.acp.snakemath.core.model.PlannedMove

data class SnakeRenderPose(val history: RenderHistory, val committedHeading: Direction,
    val plannedMove: PlannedMove?, val firstInterval: Boolean)
/** The three MDAS answer fruits, in the order the question card lists them. */
enum class Fruit { ORANGE, GUAVA, APPLE }

/** A fruit on the board. Classic has the plain apple; [scale] enlarges the answer fruits. */
data class RenderApple(val cell: GridPoint, val fruit: Fruit = Fruit.APPLE, val scale: Float = 1f)

object ClassicRenderAdapter {
    fun pose(state: ClassicState, history: RenderHistory, firstInterval: Boolean) =
        SnakeRenderPose(history, state.direction, state.plannedMove, firstInterval)
}
