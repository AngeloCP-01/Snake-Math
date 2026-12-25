package com.acp.snakemath.core.ui.drawing

import com.acp.snakemath.core.model.BoardSize
import com.acp.snakemath.core.model.Direction
import com.acp.snakemath.core.model.GridPoint
import com.acp.snakemath.core.model.PlannedMove
import com.acp.snakemath.core.model.SnakeSkin
import org.junit.Assert.*
import org.junit.Test

class SkinMarksTest {
    private val board = BoardSize(12, 16)

    private fun pose(cells: List<GridPoint>, heading: Direction, next: Direction = heading) = SnakeRenderPose(
        RenderHistoryReducer.reset(1, board, cells), heading,
        PlannedMove(next, board.neighbor(cells.first(), next), false, false), false)

    /** Head first, heading right along row 4: six cells, five cells of body from tail to head. */
    private val straight = pose((7 downTo 2).map { GridPoint(it, 4) }, Direction.RIGHT)

    /** The same box for every sprite, so the points show where a mark's centre is. */
    private val boxes = FloatArray(16) { floatArrayOf(-.2f, -.3f, .2f, .3f)[it % 4] }

    private fun marks(skin: SnakeSkin, pose: SnakeRenderPose = straight, swell: Swell? = null) =
        SkinMarks(SkinLook.of(skin)).also { it.prepare(buildSnakeGeometry(pose, 0f), boxes, swell) }

    @Test fun marksKeepTheirPlaceBehindTheHeadAndStopAtTheTail() {
        val berry = marks(SnakeSkin.BERRY)
        // .75 behind the head and every .85 after that: 5.0 is the last one still on the tail's tip.
        assertEquals(6, berry.count)
        val expected = listOf(0f, .85f, 1.7f, 2.55f, 3.4f, 4.25f)
        for (slot in 0 until berry.count) assertEquals(expected[slot], berry.distances[slot], 1e-4f)
        // The nearest to the head, centred .75 behind it in its row.
        val at = (berry.count - 1) * MARK_POINTS * 2
        val x = 7.5f - .75f
        val points = berry.points
        assertEquals(x - .2f, points[at], 1e-4f)
        assertEquals(4.5f - .3f, points[at + 1], 1e-4f)
        assertEquals(x + .2f, points[at + 2], 1e-4f)
        assertEquals(x - .2f, points[at + 4], 1e-4f)
        assertEquals(4.5f + .3f, points[at + 5], 1e-4f)
        assertEquals(x + .2f, points[at + 6], 1e-4f)
    }

    @Test fun aMarkNarrowsWithTheTailAndSwellsWithTheBump() {
        val berry = marks(SnakeSkin.BERRY)
        // At the tail's ordinal the taper leaves a radius of .2608 of the full .35.
        assertEquals(.3f * .7454f, berry.points[5] - 4.5f, 1e-3f)
        val swollen = marks(SnakeSkin.BERRY, swell = Swell { 1.34f })
        val at = (swollen.count - 1) * MARK_POINTS * 2
        assertEquals(.3f * 1.34f, swollen.points[at + 5] - 4.5f, 1e-4f)
    }

    @Test fun tigersStripesTakeTurnsAndGalaxyHasStarsAndSomeClouds() {
        val tiger = marks(SnakeSkin.TIGER)
        assertEquals(listOf(1, 0, 1, 0), tiger.sprites.take(tiger.count).takeLast(4).reversed())
        val galaxy = marks(SnakeSkin.GALAXY)
        val kinds = galaxy.sprites.take(galaxy.count).groupBy { it >= 2 }.mapValues { it.value.size }
        val stars = kinds.getValue(false)
        assertEquals("one cloud under every third star", (stars + 2) / 3, kinds.getValue(true))
        // The same every frame: nothing random is left over from the last one.
        val again = marks(SnakeSkin.GALAXY)
        assertArrayEquals(galaxy.points.copyOf(galaxy.count * 8), again.points.copyOf(again.count * 8), 0f)
    }

    @Test fun marksRunFromTheTailToTheHeadSoThatTheNearerLiesOnTop() {
        for (skin in SnakeSkin.entries - SnakeSkin.LEAFY) {
            val marks = marks(skin)
            for (slot in 1 until marks.count) assertTrue("$skin", marks.distances[slot] >= marks.distances[slot - 1])
        }
    }

    @Test fun marksFollowATurnAndCrossAnEdge() {
        // Up column 11, then right across the edge into columns 0 to 2.
        val turned = pose(listOf(GridPoint(2, 0), GridPoint(1, 0), GridPoint(0, 0), GridPoint(11, 0),
            GridPoint(11, 1), GridPoint(11, 2), GridPoint(11, 3)), Direction.RIGHT)
        val coral = marks(SnakeSkin.CORAL, turned)
        // .75 behind the head is on the run along row 0, 4.5 behind it on the run up column 11.
        val row = (coral.count - 1) * MARK_POINTS * 2
        val column = (coral.count - 4) * MARK_POINTS * 2
        assertEquals("along the row the sides are above and below", coral.points[row], coral.points[row + 4], 1e-3f)
        assertEquals("going up the sides are left and right", coral.points[column + 1], coral.points[column + 5], 1e-3f)
        assertEquals("in the route's own cells", 11.2f, coral.points[column], 1e-3f)
        assertEquals(11.8f, coral.points[column + 4], 1e-3f)
    }

    /** The corner is tighter than the body is wide, so a mark bent along it would fold over itself. */
    @Test fun aMarkInACornerTurnsWithTheBodyAndKeepsItsShape() {
        // Right along row 6, down and right again, then down: marks fall on corners of both senses.
        val zigzag = pose(listOf(6 to 9, 6 to 8, 5 to 8, 4 to 8, 4 to 7, 3 to 7, 3 to 6, 2 to 6, 1 to 6)
            .map { GridPoint(it.first, it.second) }, Direction.DOWN)
        var turned = 0
        for (skin in SnakeSkin.entries - SnakeSkin.LEAFY) {
            val marks = marks(skin, zigzag)
            for (slot in 0 until marks.count) {
                fun at(corner: Int) = slot * MARK_POINTS * 2 + corner * 2
                fun dx(from: Int, to: Int) = marks.points[at(to)] - marks.points[at(from)]
                fun dy(from: Int, to: Int) = marks.points[at(to) + 1] - marks.points[at(from) + 1]
                // Top left, top right, bottom left, bottom right.
                assertEquals("$skin $slot top and bottom", dx(0, 1), dx(2, 3), 1e-4f)
                assertEquals("$skin $slot top and bottom", dy(0, 1), dy(2, 3), 1e-4f)
                assertEquals("$skin $slot square", 0f, dx(0, 1) * dx(0, 2) + dy(0, 1) * dy(0, 2), 1e-4f)
                if (kotlin.math.abs(dx(0, 1)) > 1e-3f && kotlin.math.abs(dy(0, 1)) > 1e-3f) turned++
            }
        }
        assertTrue("some marks lie in corners", turned > 5)
    }

    /** Right along row 5, down, back left and up through row 5: the head crosses the body once. */
    private fun crossing(length: Int): List<GridPoint> {
        val path = listOf(2 to 5, 3 to 5, 4 to 5, 5 to 5, 6 to 5, 6 to 6, 6 to 7, 5 to 7, 4 to 7, 4 to 6, 4 to 5,
            4 to 4, 4 to 3).map { GridPoint(it.first, it.second) }
        return path.take(length).reversed()
    }

    @Test fun aCrossingIsCutBetweenTheLowerAndTheUpperPart() {
        val cells = crossing(13)
        val pose = pose(cells, Direction.UP)
        val cuts = crossingCuts(pose.history, pose.plannedMove, buildSnakeGeometry(pose, 0f))
        assertEquals(1, cuts.size)
        // The shared cell is visited 2 and 10 cells from the tail.
        assertTrue("${cuts[0]}", cuts[0] >= 2.7f && cuts[0] <= 8.0f)
    }

    @Test fun theHeadOnItsWayIntoTheBodyIsAlsoACrossing() {
        val pose = pose(crossing(10), Direction.UP)
        val cuts = crossingCuts(pose.history, pose.plannedMove, buildSnakeGeometry(pose, 0f))
        assertEquals(1, cuts.size)
        assertTrue("${cuts[0]}", cuts[0] >= 2.7f && cuts[0] <= 8.0f)
    }

    @Test fun aSnakeThatDoesNotCrossItselfIsDrawnInOnePart() {
        assertEquals(0, crossingCuts(straight.history, straight.plannedMove, buildSnakeGeometry(straight, 0f)).size)
    }
}
