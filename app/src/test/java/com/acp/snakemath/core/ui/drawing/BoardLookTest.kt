package com.acp.snakemath.core.ui.drawing

import com.acp.snakemath.core.model.BoardSize
import com.acp.snakemath.core.model.BoardTheme
import com.acp.snakemath.core.model.Direction
import com.acp.snakemath.core.model.GridPoint
import com.acp.snakemath.core.model.PlannedMove
import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What each board looks like, and the parts of it that are worked out without Android. */
class BoardLookTest {
    private val board = BoardSize(12, 16)

    @Test fun eachBoardHasTheDesignsGroundFrameAndFadeTime() {
        val expected = mapOf(
            BoardTheme.GRASS to Triple(0x27863A, 0x8BD450, 3.0f),
            BoardTheme.SNOW to Triple(0xD5E4F1, 0x9CCBEA, 5.0f),
            BoardTheme.DESERT to Triple(0xD8A860, 0xF0B95A, 5.0f),
            BoardTheme.NIGHT to Triple(0x141845, 0x7C7FDB, 2.6f),
            BoardTheme.CANDY to Triple(0x4B2A1C, 0xF28AB8, 3.5f),
            BoardTheme.STONE to Triple(0x4C555C, 0x9AA9B3, 3.0f))
        for ((theme, values) in expected) {
            val look = BoardLook.of(theme)
            assertEquals("$theme ground", values.first, look.ground and 0xFFFFFF)
            assertEquals("$theme frame", values.second, look.frame and 0xFFFFFF)
            assertEquals("$theme fade", values.third, look.fadeMoves * MOVE_SECONDS, .001f)
        }
    }

    @Test fun grassAndNightHaveBladesAndOnlyNightHasFireflies() {
        for (theme in BoardTheme.entries) {
            val look = BoardLook.of(theme)
            val bladed = theme == BoardTheme.GRASS || theme == BoardTheme.NIGHT
            assertEquals("$theme blades", bladed, look.blades != null)
            assertEquals("$theme fireflies", theme == BoardTheme.NIGHT, look.fireflies)
            val crumbed = theme == BoardTheme.SNOW || theme == BoardTheme.DESERT
            assertEquals("$theme crumbs", crumbed, look.crumb != null)
        }
        assertEquals(12, BoardLook.of(BoardTheme.GRASS).blades!!.perCell)
    }

    @Test fun trailLayersAreTheDesignsAndGrassIsAsItWas() {
        val widths = mapOf(
            BoardTheme.GRASS to listOf(.66f), BoardTheme.SNOW to listOf(.98f, .7f, .58f, .1f),
            BoardTheme.DESERT to listOf(.96f, .7f, .58f), BoardTheme.NIGHT to listOf(.9f, .5f, .12f),
            BoardTheme.CANDY to listOf(.74f, .64f, .14f), BoardTheme.STONE to listOf(.66f, .08f))
        for ((theme, expected) in widths) assertEquals("$theme", expected, BoardLook.of(theme).trail.map { it.width })
        val grass = BoardLook.of(BoardTheme.GRASS)
        assertEquals(GRASS_FADE_MOVES, grass.fadeMoves, 0f)
        assertEquals(.6f, grass.trail.single().alpha, 0f)
        assertEquals(0x990F5122.toInt(), grass.dent.single().argb)
    }

    /** A wide trail round a tight corner must not fold over itself, or the fold shows as a darker spot. */
    @Test fun theRibbonOfEveryPieceKeepsItsOrderAndMeetsTheNextCellSquarely() {
        val headings = Direction.entries
        val out = FloatArray(RoutePiece.PIECE_POINTS * 4)
        for (entry in headings) for (exit in headings) {
            if (entry.dx == -exit.dx && entry.dy == -exit.dy) continue
            val half = .49f
            RoutePiece().set(0, 0, entry.dx, entry.dy, exit.dx, exit.dy).ribbon(half, out)
            // Both sides run forwards or stand still, from the first section to the last.
            for (side in 0..1) for (i in 1 until RoutePiece.PIECE_POINTS) {
                val dx = out[i * 4 + side * 2] - out[(i - 1) * 4 + side * 2]
                val dy = out[i * 4 + side * 2 + 1] - out[(i - 1) * 4 + side * 2 + 1]
                val middleX = (out[i * 4] + out[i * 4 + 2] - out[i * 4 - 4] - out[i * 4 - 2]) / 2
                val middleY = (out[i * 4 + 1] + out[i * 4 + 3] - out[i * 4 - 3] - out[i * 4 - 1]) / 2
                assertTrue("$entry to $exit folds at $i", dx * middleX + dy * middleY >= -1e-5f)
            }
            fun end(index: Int, x: Int, y: Int, name: String) {
                val at = index * 4
                assertEquals("$entry to $exit $name middle x", .5f * x, (out[at] + out[at + 2]) / 2, 1e-5f)
                assertEquals("$entry to $exit $name middle y", .5f * y, (out[at + 1] + out[at + 3]) / 2, 1e-5f)
                assertEquals("$entry to $exit $name width", 2 * half,
                    hypot(out[at + 2] - out[at], out[at + 3] - out[at + 1]), 1e-5f)
                // Across the way it goes, so that the next cell's piece has the same edge.
                assertEquals("$entry to $exit $name square", 0f,
                    (out[at + 2] - out[at]) * x + (out[at + 3] - out[at + 1]) * y, 1e-5f)
            }
            end(0, -entry.dx, -entry.dy, "start")
            end(RoutePiece.PIECE_POINTS - 1, exit.dx, exit.dy, "end")
        }
    }

    @Test fun theSameSideOfARibbonIsTheSameAtBothEndsOfACellBoundary() {
        val first = FloatArray(RoutePiece.PIECE_POINTS * 4)
        val next = FloatArray(RoutePiece.PIECE_POINTS * 4)
        RoutePiece().set(0, 0, 1, 0, 0, 1).ribbon(.4f, first)
        RoutePiece().set(0, 1, 0, 1, -1, 0).ribbon(.4f, next)
        val last = (RoutePiece.PIECE_POINTS - 1) * 4
        for (side in 0..1) {
            assertEquals(first[last + side * 2], next[side * 2], 1e-5f)
            assertEquals(first[last + side * 2 + 1] + 0, next[side * 2 + 1] + 1, 1e-5f)
        }
    }

    @Test fun crumbsAreTiedToTheirCellAndLieBesideTheRoute() {
        val one = Crumbs()
        val two = Crumbs()
        val piece = RoutePiece().set(3, 7, 1, 0, 1, 0)
        for (k in 0 until Crumbs.PER_CELL) {
            one.place(piece, k)
            two.place(piece, k)
            assertEquals(one.x, two.x, 0f)
            assertEquals(one.y, two.y, 0f)
            assertEquals(one.radius, two.radius, 0f)
            assertTrue("beside: ${one.y}", kotlin.math.abs(one.y) in .43f..(.55f))
            assertTrue("small: ${one.radius}", one.radius in .05f..(.1f))
        }
        one.place(piece, 0)
        two.place(RoutePiece().set(4, 7, 1, 0, 1, 0), 0)
        assertNotEquals("Cells differ", one.radius, two.radius)
    }

    @Test fun firefliesMoveWithTheRoundsTimeOnly() {
        val flies = Fireflies(12, 16)
        assertEquals(16, flies.count)
        assertEquals(26, Fireflies(20, 16).count)
        var moved = false
        for (i in 0 until flies.count) {
            assertEquals(flies.x(i, 2f), flies.x(i, 2f), 0f)
            if (flies.x(i, 0f) != flies.x(i, 1f) || flies.y(i, 0f) != flies.y(i, 1f)) moved = true
            for (t in 0..40) assertTrue(flies.alpha(i, t / 4f) in 0f..1f)
            // The glow is never cut off at the frame.
            for (t in 0..400) {
                assertTrue(flies.x(i, t / 4f) in FLY_REACH - .001f..12 - FLY_REACH + .001f)
                assertTrue(flies.y(i, t / 4f) in FLY_REACH - .001f..16 - FLY_REACH + .001f)
            }
        }
        assertTrue(moved)
    }

    /** Moves a three-cell snake right along row 8, [moves] times. */
    private fun travelled(theme: BoardTheme, moves: Int): BoardMotion {
        val motion = BoardMotion(board, look = BoardLook.of(theme))
        var cells = (4 downTo 2).map { GridPoint(it, 8) }
        var history = RenderHistoryReducer.reset(1, board, cells)
        repeat(moves + 1) { step ->
            val next = board.neighbor(cells.first(), Direction.RIGHT)
            val plan = PlannedMove(Direction.RIGHT, next, false, false)
            motion.update(SnakeRenderPose(history, Direction.RIGHT, plan, false), emptyList(), 0f)
            if (step < moves) {
                history = RenderHistoryReducer.commit(history, plan)
                cells = listOf(next) + cells.dropLast(1)
            }
        }
        return motion
    }

    private fun BoardMotion.oldest() = (0 until trailCount).maxOfOrNull { trailAge(it) }

    @Test fun eachBoardKeepsItsTrailForItsOwnFadeTime() {
        for (theme in BoardTheme.entries) {
            val look = BoardLook.of(theme)
            val motion = travelled(theme, 40)
            val oldest = motion.oldest()
            assertNotNull("$theme", oldest)
            assertEquals("$theme keeps to its fade", look.fadeMoves + 1, oldest!!, 1.001f)
        }
        assertTrue(travelled(BoardTheme.SNOW, 40).trailCount > travelled(BoardTheme.GRASS, 40).trailCount + 5)
    }

    @Test fun boardsWithoutBladesPressNothingButKeepTheTrail() {
        val motion = travelled(BoardTheme.SNOW, 6)
        assertTrue(motion.trailCount > 0)
        assertTrue((0 until motion.grass.size).all { motion.grass.pressure(it, motion.time) == 0f })
        val grass = travelled(BoardTheme.GRASS, 6)
        assertTrue("GRASS still presses", (0 until grass.grass.size).any { grass.grass.pressure(it, grass.time) > 0f })
    }
}
