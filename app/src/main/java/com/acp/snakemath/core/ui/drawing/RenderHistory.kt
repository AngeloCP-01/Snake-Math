package com.acp.snakemath.core.ui.drawing

import com.acp.snakemath.core.model.BoardSize
import com.acp.snakemath.core.model.Direction
import com.acp.snakemath.core.model.GridPoint
import com.acp.snakemath.core.model.PlannedMove

data class RoutePoint(val x: Double, val y: Double)
data class RouteVisit(val ordinal: Long, val point: RoutePoint)

/** Owned ordered trail; equal positions are distinct visits. No board-area length cap. */
class RenderHistory(val sessionId: Long, val board: BoardSize, visits: List<RouteVisit>,
    val tailOrdinal: Long, val headOrdinal: Long) {
    val visits: List<RouteVisit> = visits.toList()
}

object RenderHistoryReducer {
    fun reset(sessionId: Long, board: BoardSize, headFirstCells: List<GridPoint>): RenderHistory {
        require(headFirstCells.isNotEmpty())
        require(headFirstCells.all(board::contains))
        val cells = headFirstCells.asReversed()
        var point = RoutePoint(cells.first().x + .5, cells.first().y + .5)
        val visits = mutableListOf(RouteVisit(0, point))
        for (i in 1 until cells.size) {
            val direction = Direction.entries.single { board.neighbor(cells[i - 1], it) == cells[i] }
            point = RoutePoint(point.x + direction.dx, point.y + direction.dy)
            visits.add(RouteVisit(i.toLong(), point))
        }
        return RenderHistory(sessionId, board, visits, 0, visits.last().ordinal)
    }

    /** Consumes a trusted engine plan; never decides a collision or growth outcome. */
    fun commit(history: RenderHistory, move: PlannedMove): RenderHistory {
        if (move.hitsBody) return history
        val head = history.visits.last().point
        val tailOrdinal = history.tailOrdinal + if (move.grows) 0 else 1
        val next = RouteVisit(history.headOrdinal + 1,
            RoutePoint(head.x + move.direction.dx, head.y + move.direction.dy))
        val visits = history.visits.dropWhile { it.ordinal < tailOrdinal - 1 } + next
        return RenderHistory(history.sessionId, history.board, visits, tailOrdinal, next.ordinal)
    }
}
