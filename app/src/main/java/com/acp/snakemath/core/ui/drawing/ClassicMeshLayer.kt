package com.acp.snakemath.core.ui.drawing

import android.graphics.Canvas
import com.acp.snakemath.core.model.BoardSize

internal interface ClassicMeshLayer {
    var boundedCopies: Boolean
    fun supports(canvas: Canvas): Boolean
    fun prepare(fraction: Float, work: ClassicMeshWork?): SnakeGeometry
    fun artBounds(): BoardRect
    fun shadow(canvas: Canvas, translation: RoutePoint, board: BoardSize, cellPx: Double)
    fun body(canvas: Canvas, translation: RoutePoint, board: BoardSize, cellPx: Double)
    fun head(canvas: Canvas, translation: RoutePoint, board: BoardSize, cellPx: Double)
}
