package com.acp.snakemath.feature.classic

import com.acp.snakemath.core.model.BoardSize
import com.acp.snakemath.core.model.ClassicConfig
import com.acp.snakemath.core.model.Direction
import com.acp.snakemath.core.model.GridPoint

private val replayBoard = BoardSize(12, 16)
private val replayApple = GridPoint(0, 8)
private val wideLap = List(9) { Direction.RIGHT } + List(12) { Direction.DOWN } +
    List(9) { Direction.LEFT } + List(12) { Direction.UP }

internal enum class ClassicRendererReplayCourse(
    val argument: String,
    initialSnake: List<GridPoint>,
    initialDirection: Direction,
    private val lap: List<Direction>,
    val apple: GridPoint = replayApple,
) {
    STRAIGHT_DOWN(
        "straight_down",
        (11 downTo 3).map { GridPoint(6, it) } + listOf(GridPoint(5, 3), GridPoint(4, 3)),
        Direction.DOWN,
        listOf(Direction.DOWN),
    ),
    TWO_AXIS_WRAP(
        "two_axis_wrap",
        wideLap.asReversed().take(31).runningFold(GridPoint(3, 4)) { head, direction ->
            replayBoard.neighbor(head, direction.opposite())
        },
        Direction.UP,
        wideLap,
        GridPoint(6, 8),
    );

    val config = ClassicConfig(replayBoard, initialSnake, initialDirection)
    val appleIndex = (0 until apple.y * replayBoard.columns + apple.x).count {
        GridPoint(it % replayBoard.columns, it / replayBoard.columns) !in initialSnake
    }
    val minimumCommits = maxOf(lap.size, replayBoard.rows)

    fun headingAt(commit: Int): Direction = lap[commit % lap.size]
}
