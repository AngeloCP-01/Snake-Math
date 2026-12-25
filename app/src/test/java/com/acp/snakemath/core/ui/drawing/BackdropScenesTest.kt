package com.acp.snakemath.core.ui.drawing

import androidx.compose.ui.graphics.vector.PathNode
import androidx.compose.ui.graphics.vector.PathParser
import com.acp.snakemath.core.model.BoardTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The scenery data, ported from `backdrops.js` (T-044). */
class BackdropScenesTest {
    private val scenery = listOf(BoardTheme.SNOW, BoardTheme.DESERT, BoardTheme.CANDY, BoardTheme.STONE)

    private fun nodes(path: String) = PathParser().parsePathString(path).toNodes()

    private fun BackdropScene.pieces() = hanging + sky + far + standing + lying

    /** The points a path goes to, without its curves' handles. */
    private fun points(path: String): List<Pair<Float, Float>> {
        var x = 0f
        var y = 0f
        var startX = 0f
        var startY = 0f
        return nodes(path).map { node ->
            when (node) {
                is PathNode.MoveTo -> { x = node.x; y = node.y; startX = x; startY = y }
                is PathNode.RelativeMoveTo -> { x += node.dx; y += node.dy; startX = x; startY = y }
                is PathNode.LineTo -> { x = node.x; y = node.y }
                is PathNode.RelativeLineTo -> { x += node.dx; y += node.dy }
                is PathNode.HorizontalTo -> x = node.x
                is PathNode.RelativeHorizontalTo -> x += node.dx
                is PathNode.VerticalTo -> y = node.y
                is PathNode.RelativeVerticalTo -> y += node.dy
                is PathNode.QuadTo -> { x = node.x2; y = node.y2 }
                is PathNode.RelativeQuadTo -> { x += node.dx2; y += node.dy2 }
                is PathNode.ReflectiveQuadTo -> { x = node.x; y = node.y }
                is PathNode.RelativeReflectiveQuadTo -> { x += node.dx; y += node.dy }
                is PathNode.CurveTo -> { x = node.x3; y = node.y3 }
                is PathNode.RelativeCurveTo -> { x += node.dx3; y += node.dy3 }
                is PathNode.ArcTo -> { x = node.arcStartX; y = node.arcStartY }
                is PathNode.RelativeArcTo -> { x += node.arcStartDx; y += node.arcStartDy }
                is PathNode.Close -> { x = startX; y = startY }
                else -> error("Unexpected $node")
            }
            x to y
        }
    }

    @Test fun grassAndNightKeepTheirPictures() {
        assertNull(backdropOf(BoardTheme.GRASS))
        assertNull(backdropOf(BoardTheme.NIGHT))
    }

    @Test fun eachOtherBoardHasEveryPartOfAScene() {
        for (theme in scenery) with(requireNotNull(backdropOf(theme))) {
            assertTrue("$theme hanging", hanging.isNotEmpty())
            assertTrue("$theme far", far.isNotEmpty())
            assertTrue("$theme standing", standing.isNotEmpty())
            assertTrue("$theme lying", lying.isNotEmpty())
        }
    }

    @Test fun everyPathCanBeReadAndStaysInsideItsPiece() {
        for (theme in scenery) {
            val scene = requireNotNull(backdropOf(theme))
            val grounds = listOfNotNull(scene.mid, scene.back, scene.front)
            for (path in grounds.map { it.path }) {
                assertTrue("$theme $path", nodes(path).first() is PathNode.MoveTo)
            }
            for (piece in scene.pieces().map { it.piece }.distinct()) {
                for (shape in piece.shapes) {
                    assertTrue("$theme ${shape.path}", nodes(shape.path).first() is PathNode.MoveTo)
                    assertTrue("$theme ${shape.path} draws nothing", shape.fill != null || shape.stroke != null)
                    for ((x, y) in points(shape.path)) {
                        assertTrue("$theme ($x, $y) of ${shape.path} outside its piece",
                            x >= piece.left - .5f && x <= piece.right + .5f &&
                                y >= piece.top - .5f && y <= piece.bottom + .5f)
                    }
                }
            }
        }
    }

    @Test fun thePilesAreOfTheDesignsHeightAndStandInTheCorners() {
        for (theme in scenery) with(requireNotNull(backdropOf(theme))) {
            assertTrue("$theme height $pileHeight", pileHeight in 85f..120f)
            for (placed in standing + lying) {
                assertTrue("$theme ${placed.x} is in a corner", placed.x <= 120 || placed.x >= 270)
            }
            assertEquals("$theme both corners", setOf(true, false), standing.map { it.x < 195 }.toSet())
        }
    }

    @Test fun nightMapsTheForestFromItsDarkestToItsLightestParts() {
        val table = nightTable()
        assertEquals(256, table.size)
        fun at(brightness: Double) = table[Math.round(brightness * 255).toInt()]
        assertEquals("darkest", 0xFF090B26.toInt(), table[0])
        assertEquals("lightest", 0xFF98A2FF.toInt(), table[255])
        for ((stop, colour) in listOf(.33 to 0x1F2566, .45 to 0x3D47A6)) {
            val seen = at(stop)
            for (shift in listOf(16, 8, 0)) {
                assertEquals("$stop", (colour shr shift and 0xFF).toDouble(), (seen shr shift and 0xFF).toDouble(), 2.0)
            }
        }
        for (i in 1..255) assertTrue("blue never falls", table[i] and 0xFF >= table[i - 1] and 0xFF)
    }
}
