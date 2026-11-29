package com.acp.snakemath.core.ui.drawing

import com.acp.snakemath.core.model.*
import kotlin.math.*
import org.junit.Assert.*
import org.junit.Test

class SnakeGeometryTest {
    private val board = BoardSize(12, 16)
    private fun pose(cells: List<GridPoint> = listOf(GridPoint(5, 8), GridPoint(4, 8), GridPoint(3, 8)),
        direction: Direction = Direction.RIGHT, grows: Boolean = false, lethal: Boolean = false,
        first: Boolean = false, heading: Direction = Direction.RIGHT): SnakeRenderPose {
        val history = RenderHistoryReducer.reset(1, board, cells)
        return SnakeRenderPose(history, heading,
            PlannedMove(direction, board.neighbor(cells.first(), direction), grows, lethal), first)
    }
    private fun head(g: SnakeGeometry) = g.samples.last().point
    private fun near(a: RoutePoint, b: RoutePoint) {
        assertEquals(a.x, b.x, 1e-6); assertEquals(a.y, b.y, 1e-6)
    }
    @Test fun allDirectionsMoveForwardInUnwrappedSpaceAndClampPhase() {
        for (direction in Direction.entries) {
            val p = pose(direction = direction, first = true)
            near(RoutePoint(5.5, 8.5), head(buildSnakeGeometry(p, -2f)))
            near(RoutePoint(5.5 + direction.dx * .5, 8.5 + direction.dy * .5), head(buildSnakeGeometry(p, .5f)))
            near(RoutePoint(5.5 + direction.dx, 8.5 + direction.dy), head(buildSnakeGeometry(p, 2f)))
        }
    }
    @Test fun firstDirectionFacesImmediatelyButLaterTurnsEaseFor35Percent() {
        val turn = pose(direction = Direction.UP)
        assertEquals(0.0, buildSnakeGeometry(turn, 0f).headAngleRadians, 1e-6)
        assertEquals(-PI / 4, buildSnakeGeometry(turn, .175f).headAngleRadians, 1e-6)
        assertEquals(-PI / 2, buildSnakeGeometry(turn, .35f).headAngleRadians, 1e-6)
        assertEquals(-PI / 2, buildSnakeGeometry(turn.copy(firstInterval = true), 0f).headAngleRadians, 1e-6)
        assertEquals(PI / 4, buildSnakeGeometry(pose(direction = Direction.DOWN), .175f).headAngleRadians, 1e-6)
    }
    @Test fun growthHoldsTailAndLethalFreezesPositionsButTurnsHead() {
        val grow = pose(grows = true)
        assertEquals(buildSnakeGeometry(grow, 0f).tailDistance, buildSnakeGeometry(grow, 1f).tailDistance, 1e-6)
        val lethal = pose(direction = Direction.UP, lethal = true)
        val start = buildSnakeGeometry(lethal, 0f)
        val end = buildSnakeGeometry(lethal, 1f)
        assertEquals(start.samples, end.samples)
        assertEquals(start.tailDistance, end.tailDistance, 1e-6)
        assertEquals(-PI / 2, end.headAngleRadians, 1e-6)
        val static = lethal.copy(plannedMove = null, committedHeading = Direction.UP)
        assertEquals(buildSnakeGeometry(static, 0f).samples, buildSnakeGeometry(static, 1f).samples)
        assertEquals(-PI / 2, buildSnakeGeometry(static, 1f).headAngleRadians, 1e-6)
    }
    @Test fun rightWrapContinuesRightInsteadOfCuttingAcrossField() {
        val p = pose(listOf(GridPoint(11, 8), GridPoint(10, 8), GridPoint(9, 8)))
        near(RoutePoint(12.5, 8.5), head(buildSnakeGeometry(p, 1f)))
        assertTrue(buildSnakeGeometry(p, .75f).samples.all { it.point.x >= 9.5 })
    }
    @Test fun cornersRemainContinuousAcrossCommitIncludingTailAndTwoAxisWraps() {
        val cells = listOf(GridPoint(0, 0), GridPoint(11, 0), GridPoint(11, 15), GridPoint(10, 15))
        val p = pose(cells, direction = Direction.DOWN)
        val before = buildSnakeGeometry(p, 1f)
        val next = p.copy(history = RenderHistoryReducer.commit(p.history, p.plannedMove!!),
            committedHeading = Direction.DOWN,
            plannedMove = PlannedMove(Direction.RIGHT, GridPoint(1, 1), false, false))
        val after = buildSnakeGeometry(next, 0f)
        near(head(before), head(after))
        near(sampleRoute(before, before.tailDistance).point, sampleRoute(after, after.tailDistance).point)
        for (fraction in listOf(0f, .25f, .35f, .5f, .75f, 1f)) {
            val geometry = buildSnakeGeometry(p, fraction)
            assertTrue(geometry.samples.zipWithNext().all { (a, b) -> b.distance > a.distance })
            assertTrue(geometry.tailDistance < geometry.headDistance)
        }
    }
    @Test fun repeatedPositionTailUsesItsVisitRatherThanNearestLaterCrossing() {
        val loop = listOf(GridPoint(3, 3), GridPoint(4, 3), GridPoint(4, 4), GridPoint(3, 4))
        val cells = (0..240).map { loop[it % 4] }
        val p = pose(cells, direction = Direction.UP)
        var lastDistance = -1.0
        for (f in listOf(0f, .25f, .35f, .5f, .75f, 1f)) {
            val g = buildSnakeGeometry(p, f)
            assertTrue(g.tailDistance < 2.0)
            assertTrue(g.tailDistance >= lastDistance - 1e-6)
            lastDistance = g.tailDistance
            assertTrue(g.headDistance > 150.0)
        }
    }
    @Test fun wrapCopiesCoverEachEdgeCornersAndMultiplePeriods() {
        assertEquals(setOf(RoutePoint(0.0, 0.0), RoutePoint(-12.0, 0.0)),
            wrapTranslations(BoardRect(11.2, 4.0, 12.8, 5.0), board).toSet())
        assertEquals(4, wrapTranslations(BoardRect(-.5, -.5, .8, .8), board).size)
        assertTrue(wrapTranslations(BoardRect(-.8, 4.0, .8, 5.0), board).contains(RoutePoint(12.0, 0.0)))
        assertTrue(wrapTranslations(BoardRect(4.0, 15.8, 5.0, 16.8), board).contains(RoutePoint(0.0, -16.0)))
        assertTrue(wrapTranslations(BoardRect(4.0, -.8, 5.0, .8), board).contains(RoutePoint(0.0, 16.0)))
        val long = wrapTranslations(BoardRect(0.1, 4.0, 37.0, 5.0), board)
        assertEquals(setOf(0.0, -12.0, -24.0, -36.0), long.map { it.x }.toSet())
    }
}
