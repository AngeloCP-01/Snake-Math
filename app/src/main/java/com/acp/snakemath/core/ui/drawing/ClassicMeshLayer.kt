package com.acp.snakemath.core.ui.drawing

import android.graphics.Canvas
import com.acp.snakemath.core.model.BoardSize

internal interface ClassicMeshLayer {
    var boundedCopies: Boolean
    /** Off while the mouth is open. */
    var tongue: Boolean
    /** The swelling after a bite, drawn as part of the body and its shadow. */
    var bump: SnakeBump?
    fun supports(canvas: Canvas): Boolean
    fun prepare(fraction: Float, work: ClassicMeshWork?): SnakeGeometry
    fun artBounds(): BoardRect
    fun shadow(canvas: Canvas, translation: RoutePoint, board: BoardSize, cellPx: Double)
    fun body(canvas: Canvas, translation: RoutePoint, board: BoardSize, cellPx: Double)
    fun head(canvas: Canvas, translation: RoutePoint, board: BoardSize, cellPx: Double)

    /** Every copy's shadow, with the canvas at the board's origin. */
    fun shadows(canvas: Canvas, copies: List<RoutePoint>, board: BoardSize, cellPx: Double) =
        copies.forEach { copy -> canvas.at(copy) { shadow(canvas, copy, board, cellPx) } }

    /** Every copy's body, with the canvas at the board's origin. */
    fun bodies(canvas: Canvas, copies: List<RoutePoint>, board: BoardSize, cellPx: Double) =
        copies.forEach { copy -> canvas.at(copy) { body(canvas, copy, board, cellPx) } }
}

internal inline fun Canvas.at(copy: RoutePoint, draw: () -> Unit) {
    save()
    translate(copy.x.toFloat(), copy.y.toFloat())
    draw()
    restore()
}
