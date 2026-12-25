package com.acp.snakemath.core.ui.drawing

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/*
 * The scenery around a board (T-044): what it is made of and how it fits a screen. Drawing is in
 * BackdropPainting and the scenes themselves in BackdropScenes. Scenes are in the units of the design, a
 * screen of 390 x 844, which are dp at a scale of 1.
 */

internal const val DESIGN_WIDTH = 390f
internal const val DESIGN_HEIGHT = 844f

/** Where the side scenery of the design stands, under its board's upper edge. */
internal const val DESIGN_HORIZON = 290f

/** The least and the most that the bright pile is scaled by. */
internal const val PILE_MIN = .55f
internal const val PILE_MAX = 1.3f

/** The smallest the low pile of a screen with almost no room gets. */
internal const val PILE_LOWEST = .4f

/** How high the low pile reaches at a scale of 1. */
private const val LOW_HEIGHT = 40f
private const val SHRINK = .05f
/** Two placings of one piece this close in size are a pair across the screen. */
private const val TWIN = .1f

/**
 * One path, filled or stroked. Colours are ARGB. With [fillTo] the fill runs from [fill] at the top of its
 * piece or ground to [fillTo] at the bottom. [turn] degrees about (0, [pivot]).
 */
internal class Shape(val path: String, val fill: Int? = null, val stroke: Int? = null, val width: Float = 0f,
    val fillTo: Int? = null, val round: Boolean = true, val dash: Float = 0f, val gap: Float = 0f,
    val turn: Float = 0f, val pivot: Float = 0f)

/** Shapes drawn about one origin, and the box of all they draw. */
internal class Piece(val left: Float, val top: Float, val right: Float, val bottom: Float,
    val shapes: List<Shape>)

/** A [piece] with its origin at ([x], [y]) of the design. */
internal class Placed(val piece: Piece, val x: Float, val y: Float, val scale: Float = 1f, val turn: Float = 0f,
    val alpha: Float = 1f) {
    /** Whether it belongs to the left edge of the screen, else to the right. */
    val atLeft get() = x < DESIGN_WIDTH / 2

    /** How high it reaches above the design's bottom edge. */
    val reach get() = DESIGN_HEIGHT - y - piece.top * scale

    /** Where it lands in dp, standing on a [floor] of a screen [width] wide, with the pile at [pile] of its size. */
    fun onScreen(pile: Float, width: Float, floor: Float): BackdropBox {
        val across = if (atLeft) x * pile else width - (DESIGN_WIDTH - x) * pile
        val down = floor - (DESIGN_HEIGHT - y) * pile
        val size = scale * pile
        return BackdropBox(across + piece.left * size, down + piece.top * size, across + piece.right * size,
            down + piece.bottom * size)
    }
}

/** Ground across the whole screen: a path of the design that ends at its bottom corners. */
internal class Ground(val path: String, val top: Int, val bottom: Int)

/**
 * The parts of one board's scenery, drawn in this order after the background, which is [glow] near the middle
 * and [edge] around it: [hanging] and [band] from the top, [sky] scattered below them, [far] dim scenery at
 * the sides standing on the horizon over [mid], then [back], [standing], [front] and [lying] at the bottom.
 */
internal class BackdropScene(
    val edge: Int,
    val glow: Int,
    val hanging: List<Placed>,
    val band: Piece? = null,
    val bandAlpha: Float = 1f,
    val sky: List<Placed> = emptyList(),
    val far: List<Placed>,
    val mid: Ground,
    val back: Ground? = null,
    val standing: List<Placed>,
    val front: Ground,
    val lying: List<Placed> = emptyList(),
) {
    /** How high the bright pile's tallest piece reaches. */
    val pileHeight = standing.maxOf { it.reach }
    /** How far in from its corner the widest of the tall pieces reaches. */
    val pileWidth = standing.maxOf {
        if (it.atLeft) it.x + it.piece.right * it.scale else DESIGN_WIDTH - it.x - it.piece.left * it.scale
    }
}

/** A box in dp, or in pixels, of the screen. */
internal data class BackdropBox(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    fun overlaps(other: BackdropBox) =
        left < other.right && other.left < right && top < other.bottom && other.top < bottom
}

/**
 * What the screen leaves to the scenery, in dp. The bottom pile stands on [floor] and may reach up to
 * [leftLimit] on the left and [rightLimit] on the right. Nothing bright may cover [clear]. With [rail] the
 * text stands beside the board, so only the corners and the ground are drawn, and [beside] is the plain width
 * to the board's right.
 */
internal data class BackdropRoom(val width: Float, val floor: Float, val boardTop: Float, val leftLimit: Float,
    val rightLimit: Float, val clear: List<BackdropBox>, val rail: Boolean, val beside: Float = 0f)

/** The bottom pile at [scale] of the design's size, with the pieces that have room. */
internal class BackdropPile(val scale: Float, val standing: List<Placed>, val lying: List<Placed>)

/**
 * Fits the pile under what stands above it, so that its tallest piece ends about there. Both corners take the
 * size of the one with less room. Where the corner pieces stand beside the board and not under it, its lower
 * edge does not count. With almost no room the tall pieces are left out. No piece covers what must stay clear:
 * the pile gets smaller first, and then a piece that still would is left out, with its twin across.
 */
internal fun fitPile(scene: BackdropScene, room: BackdropRoom): BackdropPile {
    val open = room.beside >= scene.pileWidth * PILE_MIN
    val space = room.floor - if (open) room.leftLimit else max(room.leftLimit, room.rightLimit)
    val largest = if (open) min(PILE_MAX, room.beside / scene.pileWidth) else PILE_MAX
    val low = space < scene.pileHeight * PILE_MIN
    var scale = if (low) (space / LOW_HEIGHT).coerceIn(PILE_LOWEST, PILE_MIN)
        else (space / scene.pileHeight).coerceAtMost(largest)
    val standing = if (low) emptyList() else scene.standing
    fun clears(placed: Placed): Boolean {
        val box = placed.onScreen(scale, room.width, room.floor)
        return room.clear.none(box::overlaps)
    }
    while (!low && scale > PILE_MIN && !standing.all(::clears)) scale = max(PILE_MIN, scale - SHRINK)
    val hidden = standing.filterNot(::clears)
    fun leftOut(placed: Placed) = hidden.any {
        it === placed || it.piece === placed.piece && it.atLeft != placed.atLeft &&
            abs(it.scale - placed.scale) < TWIN
    }
    return BackdropPile(scale, standing.filterNot(::leftOut), scene.lying.filter(::clears))
}

/** NIGHT's colours of the forest picture, from its darkest to its lightest parts: brightness and colour. */
private val NIGHT_MAP = listOf(.12f to 0x090B26, .22f to 0x101440, .33f to 0x1F2566, .45f to 0x3D47A6,
    .68f to 0x98A2FF)

/** The ARGB colour that NIGHT gives each of the 256 brightnesses of the forest picture. */
internal fun nightTable() = IntArray(256) { step ->
    val brightness = step / 255f
    val above = NIGHT_MAP.indexOfFirst { brightness <= it.first }
    val rgb = when (above) {
        0 -> NIGHT_MAP.first().second
        -1 -> NIGHT_MAP.last().second
        else -> {
            val (low, from) = NIGHT_MAP[above - 1]
            val (high, to) = NIGHT_MAP[above]
            val share = (brightness - low) / (high - low)
            fun part(shift: Int): Int {
                val a = from shr shift and 0xFF
                return (a + ((to shr shift and 0xFF) - a) * share + .5f).toInt() shl shift
            }
            part(16) or part(8) or part(0)
        }
    }
    0xFF000000.toInt() or rgb
}
