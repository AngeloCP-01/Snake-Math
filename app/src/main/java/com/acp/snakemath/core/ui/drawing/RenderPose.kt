package com.acp.snakemath.core.ui.drawing

import com.acp.snakemath.core.model.ClassicState
import com.acp.snakemath.core.model.Direction
import com.acp.snakemath.core.model.GridPoint
import com.acp.snakemath.core.model.PlannedMove

data class SnakeRenderPose(val history: RenderHistory, val committedHeading: Direction,
    val plannedMove: PlannedMove?, val firstInterval: Boolean)
data class RenderApple(val cell: GridPoint, val label: String? = null)

object ClassicRenderAdapter {
    fun pose(state: ClassicState, history: RenderHistory, firstInterval: Boolean) =
        SnakeRenderPose(history, state.direction, state.plannedMove, firstInterval)
}
