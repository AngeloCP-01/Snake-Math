package com.acp.snakemath.core.ui.drawing

import com.acp.snakemath.core.model.ClassicState
import com.acp.snakemath.core.model.Direction
import com.acp.snakemath.feature.game.GameUiState

@Suppress("UNUSED_PARAMETER")
internal object ClassicTrace {
    inline fun swipe(runId: String?, session: Long, direction: Direction, callback: () -> Unit) = callback()
    fun swipeOutcome(before: GameUiState, direction: Direction, after: ClassicState?) = Unit
    fun paused(state: GameUiState) = Unit
    fun plan(state: GameUiState) = Unit
    fun commit(before: GameUiState, after: GameUiState) = Unit
    inline fun draw(running: Boolean?, drawBoard: (Boolean) -> Unit) = drawBoard(false)
    inline fun <T> prepare(tracing: Boolean, work: () -> T): T = work()
    fun pose(tracing: Boolean, pose: SnakeRenderPose, running: Boolean, copies: Int) = Unit
    fun shading(tracing: Boolean, options: ClassicRendererOptions, copies: Int, fixed: Int, moving: Int) = Unit
}
