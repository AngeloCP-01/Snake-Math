package com.acp.snakemath.core.game

import com.acp.snakemath.core.model.AnswerApple
import com.acp.snakemath.core.model.BoardSize
import com.acp.snakemath.core.model.GridPoint
import kotlin.math.abs

/** Places answer apples in the order of preference set by DD-041. */
internal object AnswerPlacer {
    fun place(
        board: BoardSize,
        snake: List<GridPoint>,
        nextCell: GridPoint,
        values: List<Int>,
        chooseCell: (Int) -> Int,
    ): List<AnswerApple> = place(board, snake, nextCell, values, null, chooseCell)

    /**
     * [snake] is head first. [nextCell] is where the head goes next. The gold coin's [coinCell] is kept
     * free, unless the board has no room for the answers without it.
     */
    fun place(
        board: BoardSize,
        snake: List<GridPoint>,
        nextCell: GridPoint,
        values: List<Int>,
        coinCell: GridPoint?,
        chooseCell: (Int) -> Int,
    ): List<AnswerApple> {
        val head = snake.first()
        val body = snake.toSet()
        val room = board.columns * board.rows - setOf(head, nextCell, coinCell).filterNotNull().size
        val kept = coinCell?.takeIf { room >= values.size }
        // Clear and distant, clear and close, on the body and distant, on the body and close.
        val groups = List(4) { mutableListOf<GridPoint>() }
        for (y in 0 until board.rows) for (x in 0 until board.columns) {
            val cell = GridPoint(x, y)
            if (cell == head || cell == nextCell || cell == kept) continue
            val covered = if (cell in body) 2 else 0
            val close = if (wrappedDistance(board, head, cell) < PREFERRED_HEAD_DISTANCE) 1 else 0
            groups[covered + close] += cell
        }
        return values.map { value ->
            val candidates = groups.first { it.isNotEmpty() }
            val index = chooseCell(candidates.size)
            require(index in candidates.indices) { "Answer choice must be a valid candidate index" }
            AnswerApple(value, candidates.removeAt(index))
        }
    }

    private fun wrappedDistance(board: BoardSize, from: GridPoint, to: GridPoint): Int {
        val dx = abs(from.x - to.x)
        val dy = abs(from.y - to.y)
        return minOf(dx, board.columns - dx) + minOf(dy, board.rows - dy)
    }

    private const val PREFERRED_HEAD_DISTANCE = 4
}
