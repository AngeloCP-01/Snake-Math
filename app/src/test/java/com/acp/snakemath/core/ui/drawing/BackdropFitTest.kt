package com.acp.snakemath.core.ui.drawing

import com.acp.snakemath.core.model.BoardTheme
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** How the bright pile at the bottom is made to fit under the board (T-044). All sizes are in dp. */
class BackdropFitTest {
    private val scenery = listOf(BoardTheme.SNOW, BoardTheme.DESERT, BoardTheme.CANDY, BoardTheme.STONE)

    private fun scene(theme: BoardTheme) = requireNotNull(backdropOf(theme))

    /** A phone with [under] dp between the board and the floor. */
    private fun room(under: Float, width: Float = 390f, floor: Float = 844f,
        clear: List<BackdropBox> = emptyList()) =
        BackdropRoom(width, floor, boardTop = 260f, leftLimit = floor - under, rightLimit = floor - under,
            clear = clear, rail = false)

    private fun tallest(pile: BackdropPile, room: BackdropRoom) =
        pile.standing.minOf { it.onScreen(pile.scale, room.width, room.floor).top }

    @Test fun theTallestPieceEndsAtTheBoard() {
        for (theme in scenery) {
            val scene = scene(theme)
            for (share in listOf(.6f, .8f, 1f, 1.2f)) {
                val room = room(scene.pileHeight * share)
                val pile = fitPile(scene, room)
                assertEquals("$theme $share", share, pile.scale, .001f)
                assertEquals("$theme $share", room.leftLimit, tallest(pile, room), 2f)
                assertEquals("$theme keeps every piece", scene.standing.size, pile.standing.size)
            }
        }
    }

    @Test fun aLargeRoomDoesNotGrowThePilePastItsLimit() {
        for (theme in scenery) {
            val pile = fitPile(scene(theme), room(600f))
            assertEquals("$theme", PILE_MAX, pile.scale, .001f)
        }
    }

    @Test fun withAlmostNoRoomTheTallPiecesAreLeftOut() {
        for (theme in scenery) {
            val scene = scene(theme)
            for (under in listOf(0f, 20f, scene.pileHeight * .5f)) {
                val pile = fitPile(scene, room(under))
                assertTrue("$theme $under keeps tall pieces", pile.standing.isEmpty())
                assertTrue("$theme $under scale ${pile.scale}", pile.scale in PILE_LOWEST..PILE_MIN)
                assertEquals("$theme $under small pieces", scene.lying.size, pile.lying.size)
                assertTrue("$theme $under has a low pile", pile.lying.isNotEmpty())
            }
        }
    }

    @Test fun theSmallerSideRoomSizesBothCorners() {
        val scene = scene(BoardTheme.DESERT)
        val height = scene.pileHeight
        val pile = fitPile(scene, BackdropRoom(1280f, 776f, 16f, leftLimit = 776f - height * 1.2f,
            rightLimit = 776f - height * .7f, clear = emptyList(), rail = true))
        assertEquals(.7f, pile.scale, .001f)
    }

    @Test fun noPieceStandsInWhatMustStayClear() {
        for (theme in scenery) for (width in listOf(320f, 360f, 390f, 411f)) {
            for (half in listOf(60f, 110f, 160f)) {
                val scene = scene(theme)
                // The hint stands above the gutter and the navigation bar.
                val hint = BackdropBox(width / 2 - half, 844f - 90, width / 2 + half, 844f - 40)
                val room = room(120f, width, clear = listOf(hint))
                val pile = fitPile(scene, room)
                for (placed in pile.standing + pile.lying) {
                    val box = placed.onScreen(pile.scale, width, room.floor)
                    assertTrue("$theme ${width}dp, $half: $box over $hint", !box.overlaps(hint))
                }
            }
        }
    }

    @Test fun cornerPiecesGoToTheCornersOfAnyWidth() {
        for (theme in scenery) {
            val scene = scene(theme)
            val pile = fitPile(scene, room(110f, width = 1280f, floor = 776f))
            val boxes = (pile.standing + pile.lying).map { it.onScreen(pile.scale, 1280f, 776f) }
            assertTrue("$theme left", boxes.any { it.left < 60 })
            assertTrue("$theme right", boxes.any { it.right > 1220 })
            assertTrue("$theme middle stays free", boxes.none { it.left < 700 && it.right > 580 })
        }
    }

    /** A tablet: the rail ends at [rail], the board at 740 with [beside] plain to its right. */
    private fun tablet(beside: Float, rail: Float = 420f) = BackdropRoom(1280f, 776f, 16f, leftLimit = rail,
        rightLimit = 740f, clear = emptyList(), rail = true, beside = beside)

    @Test fun cornersBesideTheBoardAreNotSizedByItsLowerEdge() {
        for (theme in scenery) {
            val scene = scene(theme)
            val room = tablet(beside = 110f)
            val pile = fitPile(scene, room)
            assertEquals("$theme", minOf(PILE_MAX, 110f / scene.pileWidth), pile.scale, .001f)
            assertEquals("$theme keeps every piece", scene.standing.size, pile.standing.size)
            for (placed in pile.standing.filterNot { it.atLeft }) {
                val box = placed.onScreen(pile.scale, room.width, room.floor)
                assertTrue("$theme $box under the board", box.left >= room.width - 110f - .5f)
            }
        }
    }

    @Test fun aNarrowMarginKeepsThePileUnderTheBoard() {
        for (theme in scenery) {
            val pile = fitPile(scene(theme), tablet(beside = 20f))
            assertTrue("$theme", pile.standing.isEmpty())
        }
    }

    @Test fun aPieceLeftOutTakesItsTwinInTheOtherCorner() {
        for (theme in scenery) {
            val scene = scene(theme)
            // Only the left side has something to keep clear.
            val clear = BackdropBox(40f, 700f, 200f, 830f)
            val pile = fitPile(scene, room(scene.pileHeight * .7f, clear = listOf(clear)))
            fun twins(a: Placed, b: Placed) =
                a.piece === b.piece && a.atLeft != b.atLeft && abs(a.scale - b.scale) < .1f
            for (gone in scene.standing - pile.standing.toSet()) {
                assertTrue("$theme keeps the twin of a piece at ${gone.x}", pile.standing.none { twins(it, gone) })
            }
        }
    }
}
