package com.acp.snakemath.core.ui.drawing

import com.acp.snakemath.core.model.BoardSize
import com.acp.snakemath.core.model.Direction
import com.acp.snakemath.core.model.GridPoint

/** One lap of each course as runs: R7 is seven moves right. Both laps end where they began or repeat. */
private const val INTERIOR_RUNS =
    "R7 D1 L7 D1 R7 D1 L7 D1 R7 D1 L7 U5 R1 D5 R1 U5 R1 D5 R1 U5 R1 D5 R1 U5 R1 D5 L7 U5"
private const val WRAP_RUNS = "R2 D3"

/** Head path by index. "interior" stays inside and crosses itself. "wrap" crosses itself and every edge. */
internal fun crossingCourse(course: String, board: BoardSize): (Int) -> GridPoint {
    val (start, runs) = when (course) {
        "interior" -> GridPoint(if (board.columns == 12) 2 else 6, 5) to INTERIOR_RUNS
        "wrap" -> GridPoint(0, 0) to WRAP_RUNS
        else -> error("Unknown course $course")
    }
    val moves = runs.split(' ').flatMap { run ->
        val direction = Direction.entries.single { it.name.first() == run.first() }
        List(run.drop(1).toInt()) { direction }
    }
    val cells = mutableListOf(start)
    return { index ->
        while (cells.size <= index) cells.add(board.neighbor(cells.last(), moves[(cells.size - 1) % moves.size]))
        cells[index]
    }
}

/** The first [cells] of the course as a body, head first. */
internal fun crossingSnake(course: String, board: BoardSize, cells: Int): List<GridPoint> {
    val path = crossingCourse(course, board)
    return List(cells) { path(cells - 1 - it) }
}
