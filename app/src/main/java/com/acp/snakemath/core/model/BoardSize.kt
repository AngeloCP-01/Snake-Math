package com.acp.snakemath.core.model

data class BoardSize(val columns: Int, val rows: Int) {
    init {
        require(columns >= 2 && rows >= 2) { "Board dimensions must be at least two" }
        require(columns.toLong() * rows <= Int.MAX_VALUE) { "Board cell count must fit in an Int" }
    }

    fun contains(point: GridPoint): Boolean = point.x in 0 until columns && point.y in 0 until rows

    fun neighbor(point: GridPoint, direction: Direction): GridPoint = GridPoint(
        (point.x + direction.dx + columns) % columns,
        (point.y + direction.dy + rows) % rows,
    )
}
