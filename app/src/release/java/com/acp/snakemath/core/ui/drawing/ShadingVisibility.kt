@file:Suppress("UNUSED_PARAMETER")

package com.acp.snakemath.core.ui.drawing

import androidx.compose.runtime.Composable
import com.acp.snakemath.core.model.BoardSize

@Composable
internal fun shadingDrawObserver(): ((Int, Int, Int) -> Unit)? = null

internal typealias BoardProbe = Unit

@Composable
internal fun boardProbe(): BoardProbe? = null

internal fun BoardProbe.begin() = Unit
internal fun BoardProbe.finish(session: ClassicRendererSession, pose: SnakeRenderPose, apples: List<RenderApple>,
    width: Float, height: Float, layout: BoardLayout, phase: Float, translations: List<RoutePoint>) = Unit

internal fun createShadingVisibility(options: ClassicRendererOptions, middle: List<BodySection>,
    probe: BoardProbe?): ShadingVisibility? = null

internal class ShadingVisibility private constructor() {
    fun prepare(head: List<BodySection>, tail: List<BodySection>) = Unit

    fun groups(translation: RoutePoint, board: BoardSize, cellPx: Double) = 3
}
