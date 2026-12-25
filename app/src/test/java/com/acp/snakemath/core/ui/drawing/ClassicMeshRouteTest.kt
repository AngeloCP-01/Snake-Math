package com.acp.snakemath.core.ui.drawing

import com.acp.snakemath.core.model.BoardSize
import com.acp.snakemath.core.model.Direction
import com.acp.snakemath.core.model.GridPoint
import com.acp.snakemath.core.model.PlannedMove
import org.junit.Assert.*
import org.junit.Test

class ClassicMeshRouteTest {
    private val board = BoardSize(12, 16)
    private val straight = listOf(GridPoint(5, 8), GridPoint(4, 8), GridPoint(3, 8))
    private val corner = listOf(GridPoint(0, 0), GridPoint(11, 0), GridPoint(11, 15), GridPoint(10, 15))

    @Test fun matchesReferenceAcrossPhases() {
        val loop = listOf(GridPoint(3, 3), GridPoint(4, 3), GridPoint(4, 4), GridPoint(3, 4))
        val turning = pose(corner)
        val committed = turning.copy(history = RenderHistoryReducer.commit(turning.history, turning.plannedMove!!))
        val fixtures = listOf(
            pose(straight), turning, committed, pose(List(80) { loop[it % 4] }),
            turning.copy(plannedMove = turning.plannedMove.copy(grows = true)),
            turning.copy(plannedMove = turning.plannedMove.copy(hitsBody = true)),
            pose(straight.map { it.copy(y = 4) }, 2).copy(firstInterval = true),
            pose(straight.take(1)), pose(straight.take(2)),
        )
        for (pose in fixtures) {
            val route = ClassicMeshRoute(pose)
            for (phase in listOf(0f, .01f, .35f, .5f, .99f, 1f, .35f, Float.NaN)) {
                val reference = buildSnakeGeometry(pose, phase)
                val actual = route.at(phase)
                assertEquals(reference.samples.size, actual.samples.size)
                for (i in reference.samples.indices) {
                    val a = reference.samples[i]
                    val b = actual.samples[i]
                    assertEquals(a.point.x, b.point.x, 1e-6)
                    assertEquals(a.point.y, b.point.y, 1e-6)
                    assertEquals(a.tangentRadians, b.tangentRadians, 1e-6)
                    assertEquals(a.distance, b.distance, 1e-6)
                    assertEquals(a.ordinal, b.ordinal, 1e-6)
                }
                assertEquals(reference.tailDistance, actual.tailDistance, 1e-6)
                assertEquals(reference.headDistance, actual.headDistance, 1e-6)
                assertEquals(reference.headAngleRadians, actual.headAngleRadians, 1e-6)
            }
        }
    }

    @Test fun reusesMiddleButInvalidatesChangedPose() {
        val pose = pose(corner)
        val route = ClassicMeshRoute(pose)
        val start = route.at(0f)
        val end = route.at(1f)
        assertSame(start.samples[12], end.samples[12])
        assertSame(start.samples[12], route.at(.5f).samples[12])
        assertNotEquals(start.samples.last().point, end.samples.last().point)
        val lethal = ClassicMeshRoute(pose.copy(plannedMove = pose.plannedMove!!.copy(hitsBody = true)))
        assertSame(lethal.at(0f).samples, lethal.at(1f).samples)
        assertNotEquals(lethal.at(0f).headAngleRadians, lethal.at(1f).headAngleRadians, 1e-6)
        val growth = ClassicMeshRoute(pose.copy(plannedMove = pose.plannedMove.copy(grows = true)))
        assertEquals(growth.at(0f).tailDistance, growth.at(1f).tailDistance, 1e-6)
        val retry = ClassicMeshRoute(pose(corner.map { it.copy(y = (it.y + 4) % 16) }, 2))
        assertNotEquals(start.samples[12].point, retry.at(0f).samples[12].point)
    }

    private fun pose(cells: List<GridPoint>, session: Long = 1): SnakeRenderPose {
        val move = PlannedMove(Direction.DOWN, board.neighbor(cells.first(), Direction.DOWN), false, false)
        return SnakeRenderPose(RenderHistoryReducer.reset(session, board, cells), Direction.RIGHT, move, false)
    }
}
