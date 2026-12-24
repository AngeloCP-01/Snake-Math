package com.acp.snakemath.debug.renderer

import com.acp.snakemath.core.model.*
import com.acp.snakemath.core.ui.drawing.*
import com.acp.snakemath.core.ui.theme.GameDrawingTokens
import kotlin.math.floor

class InspectionFrame(val pose: SnakeRenderPose, apples: List<RenderApple>) {
    val apples: List<RenderApple> = apples.toList()
}
class InspectionScene(val id: String, val board: BoardSize, frames: List<InspectionFrame>) {
    val frames: List<InspectionFrame> = frames.toList()
}
fun frameAt(scene: InspectionScene, intervalIndex: Int) = scene.frames[intervalIndex.coerceIn(scene.frames.indices)]

/** Synthetic presentation fixtures are never fed to ClassicEngine or shipped in release. */
fun inspectionScenes(board: BoardSize): List<InspectionScene> {
    fun cell(x: Int, y: Int) = GridPoint((x % board.columns + board.columns) % board.columns,
        (y % board.rows + board.rows) % board.rows)
    fun straight(head: GridPoint, heading: Direction, size: Int = 6) =
        (0 until size).map { cell(head.x - heading.dx * it, head.y - heading.dy * it) }
    fun script(id: String, cells: List<GridPoint>, heading: Direction,
        directions: List<Direction> = List(64) { heading }, grows: Boolean = false,
        lethal: Boolean = false, first: Boolean = false, answers: Boolean = false, still: Boolean = false,
        collectibles: List<RenderApple> = listOf(RenderApple(cell(board.columns - 3, 3)))): InspectionScene {
        var history = RenderHistoryReducer.reset(id.hashCode().toLong(), board, cells)
        var committed = heading
        val frames = directions.mapIndexed { index, direction ->
            val head = history.visits.last().point
            val current = cell(floor(head.x).toInt(), floor(head.y).toInt())
            val move = if (still) null else PlannedMove(direction, board.neighbor(current, direction), grows, lethal)
            val apples = if (answers) listOf(cell(3, 8), cell(5, 8), cell(3, 10), cell(5, 10))
                .filter { it != current }.take(3).zip(Fruit.entries) { point, fruit ->
                    RenderApple(point, fruit, GameDrawingTokens.ANSWER_FRUIT_SCALE) }
            else collectibles
            val frame = InspectionFrame(SnakeRenderPose(history, committed, move, first && index == 0), apples)
            if (move != null) history = RenderHistoryReducer.commit(history, move)
            committed = direction
            frame
        }
        return InspectionScene(id, board, frames)
    }
    val center = cell(board.columns / 2, 8)
    val result = mutableListOf<InspectionScene>()
    result += script("ready", straight(center, Direction.RIGHT), Direction.RIGHT, listOf(Direction.RIGHT), still = true)
    result += script("first-up", straight(center, Direction.RIGHT), Direction.RIGHT, List(12) { Direction.UP }, first = true)
    for (heading in Direction.entries) {
        val name = heading.name.lowercase()
        result += script("straight-$name", straight(center, heading), heading)
        val edgeHead = when (heading) {
            Direction.RIGHT -> cell(board.columns - 1, 8)
            Direction.LEFT -> cell(0, 8)
            Direction.UP -> cell(5, 0)
            Direction.DOWN -> cell(5, board.rows - 1)
        }
        result += script("head-$name", straight(edgeHead, heading), heading)
        val tailHead = cell(edgeHead.x + heading.dx * 5, edgeHead.y + heading.dy * 5)
        result += script("tail-$name", straight(tailHead, heading), heading)
    }
    val clockwise = List(80) { listOf(Direction.RIGHT, Direction.DOWN, Direction.LEFT, Direction.UP)[it / 5 % 4] }
    val counter = List(80) { listOf(Direction.RIGHT, Direction.UP, Direction.LEFT, Direction.DOWN)[it / 5 % 4] }
    result += script("clockwise", straight(center, Direction.RIGHT), Direction.RIGHT, clockwise)
    result += script("counterclockwise", straight(center, Direction.RIGHT), Direction.RIGHT, counter)
    result += script("short", straight(center, Direction.RIGHT, 2), Direction.RIGHT)
    result += script("long", straight(center, Direction.RIGHT, 96), Direction.RIGHT, clockwise)
    result += script("growth", straight(center, Direction.RIGHT), Direction.RIGHT, clockwise, grows = true)
    result += script("lethal", straight(center, Direction.RIGHT), Direction.RIGHT, listOf(Direction.UP), lethal = true)
    result += script("terminal", straight(center, Direction.RIGHT), Direction.UP, listOf(Direction.UP), still = true)
    val corner = listOf(cell(0, 0), cell(-1, 0), cell(-1, -1), cell(-2, -1), cell(-3, -1), cell(-4, -1))
    result += script("corner-wrap", corner, Direction.RIGHT, List(64) { if (it % 2 == 0) Direction.DOWN else Direction.RIGHT })
    val loop = listOf(cell(3, 8), cell(4, 8), cell(5, 8), cell(5, 9), cell(5, 10), cell(4, 10), cell(3, 10), cell(3, 9))
    val crossing = (0 until 48).map { loop[it % loop.size] }
    val crossingTravel = List(80) { listOf(Direction.LEFT, Direction.DOWN, Direction.RIGHT, Direction.UP)[it / 5 % 4] }
    result += script("crossing-fruits", crossing, Direction.LEFT, crossingTravel, answers = true)
    val full = (0 until board.rows).flatMap { y ->
        (0 until board.columns).map { x -> cell(if (y % 2 == 0) x else board.columns - 1 - x, y) }
    }
    result += script("full-board", full.asReversed(), Direction.LEFT, listOf(Direction.LEFT), still = true, collectibles = emptyList())
    val repeated = (0 until board.columns * board.rows + 65).map { loop[it % loop.size] }
    result += script("repeated", repeated, Direction.LEFT, crossingTravel, answers = true)
    return result.toList()
}
