package com.acp.snakemath.feature.classic

import com.acp.snakemath.core.model.BoardSize
import com.acp.snakemath.core.model.ClassicConfig
import com.acp.snakemath.core.model.Direction
import com.acp.snakemath.core.model.GridPoint

private val replayBoard = BoardSize(12, 16)
private val replayApple = GridPoint(0, 8)
private val wideLap = List(9) { Direction.RIGHT } + List(12) { Direction.DOWN } +
    List(9) { Direction.LEFT } + List(12) { Direction.UP }

private val matchedLap = buildList {
    repeat(8) { column ->
        addAll(List(5) { if (column % 2 == 0) Direction.UP else Direction.DOWN })
        add(if (column == 7) Direction.DOWN else Direction.RIGHT)
    }
    repeat(8) { column ->
        addAll(List(5) { if (column % 2 == 0) Direction.DOWN else Direction.UP })
        add(if (column == 7) Direction.UP else Direction.LEFT)
    }
}

private fun translated(board: BoardSize, point: GridPoint, offset: GridPoint) = GridPoint(
    (point.x + offset.x) % board.columns,
    (point.y + offset.y) % board.rows,
)

private fun matchedSnake(board: BoardSize, offset: GridPoint) =
    matchedLap.asReversed().take(31).runningFold(translated(board, GridPoint(2, 7), offset)) { head, direction ->
        board.neighbor(head, direction.opposite())
    }

private fun appleIndex(board: BoardSize, apple: GridPoint, snake: List<GridPoint>) =
    (0 until apple.y * board.columns + apple.x).count {
        GridPoint(it % board.columns, it / board.columns) !in snake
    }

internal val matchedPlacements = listOf("inside", "wrap_x", "wrap_y", "wrap_xy")

internal class MatchedClassicCourse(board: BoardSize, val placement: String, offset: GridPoint) {
    val config = ClassicConfig(board, matchedSnake(board, offset), Direction.UP)
    val apple = translated(board, GridPoint(0, 0), offset)
    val appleIndex = appleIndex(board, apple, config.initialSnake)
    val lapSize = matchedLap.size

    fun headingAt(commit: Int): Direction = matchedLap[commit % lapSize]
}

internal fun matchedClassicCourse(board: BoardSize, placement: String): MatchedClassicCourse {
    require(board.rows == 16 && board.columns in listOf(12, 20))
    val x = board.columns - 6
    val offset = when (placement) {
        "inside" -> GridPoint(0, 0)
        "wrap_x" -> GridPoint(x, 0)
        "wrap_y" -> GridPoint(0, 8)
        "wrap_xy" -> GridPoint(x, 8)
        else -> error("Unknown matched placement: $placement")
    }
    return MatchedClassicCourse(board, placement, offset)
}

internal enum class ClassicRendererReplayCourse(
    val argument: String,
    initialSnake: List<GridPoint>,
    initialDirection: Direction,
    private val lap: List<Direction>,
    val apple: GridPoint = replayApple,
    val matchedOffset: GridPoint? = null,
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
    ),
    INSIDE("inside", GridPoint(0, 0)),
    WRAP_X("wrap_x", GridPoint(6, 0)),
    WRAP_Y("wrap_y", GridPoint(0, 8)),
    WRAP_XY("wrap_xy", GridPoint(6, 8));

    constructor(argument: String, offset: GridPoint) : this(
        argument, matchedSnake(replayBoard, offset), Direction.UP, matchedLap,
        translated(replayBoard, GridPoint(0, 0), offset), offset,
    )

    val config = ClassicConfig(replayBoard, initialSnake, initialDirection)
    val appleIndex = appleIndex(replayBoard, apple, initialSnake)
    val minimumCommits = maxOf(lap.size, replayBoard.rows)

    fun headingAt(commit: Int): Direction = lap[commit % lap.size]

    fun expectedCrossings(commits: Int, moves: List<Int>): List<Int> =
        (1..commits).filter { (it - 1) % lap.size + 1 in moves }
}
