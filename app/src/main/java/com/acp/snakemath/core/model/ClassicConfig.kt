package com.acp.snakemath.core.model

/** Fixed round configuration; the initial body is ordered head first. */
class ClassicConfig(
    val board: BoardSize,
    initialSnake: List<GridPoint>,
    val initialDirection: Direction,
) {
    val initialSnake: List<GridPoint> = initialSnake.toList()

    init {
        require(this.initialSnake.size >= 2) { "Starting snake needs a head and neck" }
        require(this.initialSnake.size < board.columns * board.rows) { "Starting board needs a free apple cell" }
        require(this.initialSnake.all(board::contains)) { "Starting snake must be inside the board" }
        require(this.initialSnake.toSet().size == this.initialSnake.size) { "Starting snake cells must be unique" }
        require(this.initialSnake.zipWithNext().all { (cell, nextBodyCell) ->
            Direction.entries.any { direction -> board.neighbor(nextBodyCell, direction) == cell }
        }) { "Starting snake cells must be cardinal neighbors, including wraps" }
        require(board.neighbor(this.initialSnake[1], initialDirection) == this.initialSnake.first()) {
            "Initial heading must lead from neck to head"
        }
    }

    companion object {
        /** 12 x 20 on every phone (DD-065). */
        fun phone(): ClassicConfig = across(BoardSize(12, 20), headX = 7)
        fun tablet(): ClassicConfig = across(BoardSize(20, 16), headX = 11)

        /** Three cells heading right in the vertical middle of [board], the head in column [headX]. */
        internal fun across(board: BoardSize, headX: Int): ClassicConfig = ClassicConfig(
            board,
            (headX downTo headX - 2).map { GridPoint(it, board.rows / 2) },
            Direction.RIGHT,
        )
    }
}
