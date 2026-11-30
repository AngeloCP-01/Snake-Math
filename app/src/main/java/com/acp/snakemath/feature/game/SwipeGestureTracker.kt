package com.acp.snakemath.feature.game

import com.acp.snakemath.core.model.Direction
import kotlin.math.abs

class SwipeGestureTracker(private val thresholdPx: Float) {
    init { require(thresholdPx > 0) }
    private var active = false
    private var originX = 0f
    private var originY = 0f
    fun start(x: Float, y: Float) { active = true; originX = x; originY = y }
    fun move(x: Float, y: Float): Direction? {
        if (!active) return null
        val dx = x - originX; val dy = y - originY
        if (maxOf(abs(dx), abs(dy)) < thresholdPx) return null
        originX = x; originY = y
        return if (abs(dx) > abs(dy)) {
            if (dx > 0) Direction.RIGHT else Direction.LEFT
        } else if (dy > 0) Direction.DOWN else Direction.UP
    }
    fun cancel() { active = false }
}
