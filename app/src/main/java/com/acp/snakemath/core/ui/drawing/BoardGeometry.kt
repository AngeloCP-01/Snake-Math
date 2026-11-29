package com.acp.snakemath.core.ui.drawing

import com.acp.snakemath.core.model.BoardSize
import kotlin.math.min

/** Pixels in layouts; cell units when explicitly used as art bounds. */
data class BoardRect(val left: Double, val top: Double, val right: Double, val bottom: Double) {
    val width get() = right - left
    val height get() = bottom - top
    fun expanded(amount: Double) = BoardRect(left - amount, top - amount, right + amount, bottom + amount)
}

data class BoardLayout(val cellPx: Double, val playable: BoardRect, val field: BoardRect, val frame: BoardRect)

fun fitBoard(board: BoardSize, widthPx: Double, heightPx: Double,
    framePx: Double, cornerClearancePx: Double): BoardLayout? {
    if (listOf(widthPx, heightPx, framePx, cornerClearancePx).any { !it.isFinite() } ||
        framePx < 0 || cornerClearancePx < 0) return null
    val inset = framePx + cornerClearancePx
    val cell = min((widthPx - 2 * inset) / board.columns, (heightPx - 2 * inset) / board.rows)
    if (cell <= 0) return null
    val left = (widthPx - cell * board.columns) / 2
    val top = (heightPx - cell * board.rows) / 2
    val playable = BoardRect(left, top, widthPx - left, heightPx - top)
    return BoardLayout(cell, playable, playable.expanded(cornerClearancePx), playable.expanded(inset))
}
