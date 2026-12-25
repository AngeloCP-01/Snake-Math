package com.acp.snakemath.core.ui.drawing

import com.acp.snakemath.core.model.BoardSize
import com.acp.snakemath.core.model.BoardTheme
import com.acp.snakemath.core.model.Direction
import com.acp.snakemath.core.model.GridPoint
import com.acp.snakemath.core.model.PlannedMove
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/** A new fruit is in the air for this long, then squashes on the grass until [FALL_SECONDS]. */
private const val DROP_SECONDS = .26f
private const val FALL_SECONDS = .62f
private const val DROP_HEIGHT = 1.5f
internal const val FRUIT_LANDING_OFFSET = .45f

/** The fruit's picture: how high above its cell it is, and how it is stretched. */
internal class FruitFall {
    var up = 0f
        private set
    var wide = 1f
        private set
    var tall = 1f
        private set

    /** Keep the same fall curve when the space above the fruit is shorter than the full drop. */
    fun liftWithin(clearance: Float): Float = up * (clearance / DROP_HEIGHT).coerceIn(0f, 1f)

    fun at(age: Float): FruitFall {
        up = 0f
        wide = 1f
        tall = 1f
        if (age < DROP_SECONDS) {
            val q = max(0f, age) / DROP_SECONDS
            up = DROP_HEIGHT * (1 - q * q)
            wide = .94f
            tall = 1.07f
        } else if (age < FALL_SECONDS) {
            val q = (age - DROP_SECONDS) / (FALL_SECONDS - DROP_SECONDS)
            val squash = (sin(q * PI * 2.5) * (1 - q) * .2).toFloat()
            wide = 1 + squash
            tall = 1 - squash
        }
        return this
    }
}

/** From this many cells ahead the snake starts to open its mouth, and is fully open this much closer. */
private const val MOUTH_FROM = 2.3f
private const val MOUTH_RAMP = .7f
/** From this far ahead the fruit is pulled into the mouth. */
internal const val SWALLOW_FROM = 1.1f
internal const val NO_FRUIT = 9f

/**
 * The cells from the head to [fruit], straight ahead in the [direction] of travel, less how far the
 * head has already gone. [NO_FRUIT] when the fruit is not just ahead. Edges are crossed.
 */
internal fun mouthGap(board: BoardSize, head: GridPoint, direction: Direction, travel: Float,
    fruit: GridPoint): Float = mouthGap(board, head.x, head.y, direction, travel, fruit.x, fruit.y)

private fun mouthGap(board: BoardSize, column: Int, row: Int, direction: Direction, travel: Float,
    targetColumn: Int, targetRow: Int): Float {
    var x = column
    var y = row
    for (ahead in 1..3) {
        x = (x + direction.dx + board.columns) % board.columns
        y = (y + direction.dy + board.rows) % board.rows
        if (x == targetColumn && y == targetRow) return ahead - travel
    }
    return NO_FRUIT
}

/** How far the mouth wants to be open with the nearest fruit [gap] cells ahead. */
internal fun mouthWanted(gap: Float) = ((MOUTH_FROM - gap) / MOUTH_RAMP).coerceIn(0f, 1f)

/** How far a bump has gone down the body, in cells, this long after a fruit was eaten. */
internal fun bumpDistance(seconds: Float) = seconds * 7f - .1f

/**
 * What the board remembers between frames, only for drawing: the trail, when each fruit appeared, the
 * mouth and the bumps. It is worked out from the poses it is shown and never changes the game. Time is
 * the round's own, in moves, so everything stops while the game is paused.
 */
internal class BoardMotion(val board: BoardSize, seed: Int = 7,
    val look: BoardLook = BoardLook.of(BoardTheme.GRASS)) {
    /** Only boards with blades have any to press; the others keep the trail alone. */
    private val bladed = look.blades != null
    val grass = look.blades.let {
        if (it == null) GrassField(board, seed)
        else GrassField(board, seed, it.perCell, look.fadeMoves, it.colors.size, it.low, it.range, it.wide)
    }

    /** Off when the system asks for no animations: no fall, no swaying, no bump. */
    var animate = true
    /** Off only in a test that measures a fruit's own picture: no shadow, dent or pressed grass under it. */
    var fruitWeight = true

    var time = 0f
        private set
    var mouth = 0f
        private set
    /** The fruit being pulled into the mouth, or -1. */
    var swallowed = -1
        private set
    var swallowedCritter = -1
        private set
    var swallowGap = NO_FRUIT
        private set
    var direction = Direction.RIGHT
        private set
    /** Changes when what lies on the ground changes: a move, a turn or the fruits. It never goes back. */
    var version = 0
        private set
    /** How far the head is on its way into the next cell. */
    var ahead = 0f
        private set
    var ambientPhase = 0f
        private set
    /** Off when the drawing presses only what it shows moving, with [pressGround]. */
    var pressEachFrame = true

    /** How many things lie on the board: the fruits and, after them, the gold coin. */
    var fruitCount = 0
        private set
    /** Where in that list the gold coin is, or -1. It lies on the grass and is eaten as a fruit is. */
    var coinIndex = -1
        private set
    private var seenCoin: GridPoint? = null
    private var seenPlan: PlannedMove? = null
    private val fruitColumn = IntArray(MAX_FRUITS)
    private val fruitRow = IntArray(MAX_FRUITS)
    private val fruitKind = IntArray(MAX_FRUITS)
    private val fruitSince = FloatArray(MAX_FRUITS)
    private val wasColumn = IntArray(MAX_FRUITS)
    private val wasRow = IntArray(MAX_FRUITS)
    private val wasKind = IntArray(MAX_FRUITS)
    private val wasSince = FloatArray(MAX_FRUITS)

    private val eatenAt = FloatArray(MAX_BUMPS) { LONG_AGO }
    private val eatenCritter = BooleanArray(MAX_BUMPS)
    private var eaten = 0

    // The stretches behind the tail, oldest first, in a ring.
    private val trailPiece = Array(TRAIL) { RoutePiece() }
    private val trailSince = FloatArray(TRAIL)
    private var trailFirst = 0
    var trailCount = 0
        private set
    private var trailOrdinal = -1L

    /** The stretches at the thin end of the body, which the trail also lies under. */
    private val tailPiece = Array(TAIL_PIECES) { RoutePiece() }
    var tailCount = 0
        private set
    /** What the body holds in the grass, in order from the tail, as it was and as it now is. */
    private var held = Body()
    private var holding = Body()
    /** Off only in the test that compares it with pressing the whole body on every move. */
    var pressOnlyChanges = true
    private val piece = RoutePiece()
    private val incoming = RoutePiece()

    private var seen: RenderHistory? = null
    private var seenFruits: List<RenderApple>? = null
    private var seenDirection: Direction? = null
    private var headOrdinal = 0L
    private var headX = 0.0
    private var headY = 0.0
    private var lastTime = 0f

    fun trail(index: Int) = trailPiece[(trailFirst + index) % TRAIL]
    fun trailAge(index: Int) = time - trailSince[(trailFirst + index) % TRAIL]
    fun tail(index: Int) = tailPiece[index]

    fun fruitColumn(index: Int) = fruitColumn[index]
    fun fruitRow(index: Int) = fruitRow[index]

    /** Seconds since the fruit appeared. A fruit that was there when the round was first seen is old. */
    fun fruitAge(index: Int) = if (animate) max(0f, time - fruitSince[index]) * MOVE_SECONDS else LONG_AGO

    /** How far the ground under the fruit has given way, from 0 to 1. */
    fun fruitWeightAt(index: Int) =
        if (!fruitWeight) 0f else ((fruitAge(index) - .2f) / .12f).coerceIn(0f, 1f)

    /** How far the newest bumps have gone down the body, or -1 for none. */
    fun bump(index: Int): Float {
        if (!animate) return -1f
        val seconds = (time - eatenAt[index]) * MOVE_SECONDS
        return if (seconds < 0 || seconds > 60) -1f else max(0f, bumpDistance(seconds))
    }

    val bumps get() = MAX_BUMPS
    fun critterBump(index: Int) = eatenCritter[index]

    fun update(pose: SnakeRenderPose, fruits: List<RenderApple>, fraction: Float, coin: GridPoint? = null,
        ambient: ClassicAmbientBoard? = null) {
        val history = pose.history
        val plan = pose.plannedMove?.takeUnless { it.hitsBody }
        ambientPhase = if (fraction.isNaN()) 0f else fraction.coerceIn(0f, 1f)
        val travel = if (plan == null) 0f else ambientPhase
        val heading = plan?.direction ?: pose.committedHeading
        val visits = history.visits
        val head = visits[visits.size - 1]
        val fresh = !follows(history)
        if (fresh) clear()
        val moved = !fresh && history.headOrdinal > headOrdinal
        time = history.headOrdinal + travel
        direction = heading
        val column = wrap(floor(head.point.x).toInt(), board.columns)
        val row = wrap(floor(head.point.y).toInt(), board.rows)

        var ate = false
        var ateFruit = false
        if (moved) for (i in 0 until fruitCount) {
            if (fruitColumn[i] == column && fruitRow[i] == row) {
                ate = true
                if (i != coinIndex) ateFruit = true
            }
        }
        val previous = seenPlan
        val ateCritter = moved && history.headOrdinal == headOrdinal + 1 && previous?.cricketId != null &&
            previous.destination.x == column && previous.destination.y == row
        if (ate || ateCritter) {
            val slot = eaten % MAX_BUMPS
            eatenAt[slot] = history.headOrdinal.toFloat()
            eatenCritter[slot] = ateCritter
            eaten++
        }
        if (fresh || history !== seen || heading != seenDirection) {
            // A new round, moves that were never shown or anything else unusual: the whole body is pressed.
            val whole = fresh || !pressOnlyChanges || history.headOrdinal - headOrdinal > 1
            press(history, heading, moved, whole)
            version++
        }
        if (fresh || ate || fruits !== seenFruits || coin != seenCoin) {
            takeFruits(fruits, coin, fresh, ate, ateFruit, history.headOrdinal.toFloat())
        }

        incoming.set(wrap(column + heading.dx, board.columns), wrap(row + heading.dy, board.rows),
            heading.dx, heading.dy, heading.dx, heading.dy)
        ahead = travel
        if (pressEachFrame) pressGround()
        var near = NO_FRUIT
        var nearest = -1
        for (i in 0 until fruitCount) {
            val gap = mouthGap(board, column, row, heading, travel, fruitColumn[i], fruitRow[i])
            if (gap < near) {
                near = gap
                nearest = i
            }
        }
        var wantedGap = near
        var pullGap = near
        var critter = -1
        val hops = ambient?.hops
        if (hops != null) for (i in hops.indices) {
            val hop = hops[i]
            val visible = hop.cellAt(ambientPhase)
            val gap = mouthGap(board, column, row, heading, travel, visible.x, visible.y)
            wantedGap = min(wantedGap, gap)
            if (plan != null && plan.cricketId == hop.id && plan.destination == hop.catchCell) {
                val catchGap = 1f - travel
                if (catchGap < pullGap) {
                    pullGap = catchGap
                    critter = i
                }
                wantedGap = min(wantedGap, catchGap)
            }
        }
        val wanted = mouthWanted(wantedGap)
        if (fresh) {
            mouth = wanted
        } else {
            val seconds = (time - lastTime) * MOVE_SECONDS
            if (seconds > 0f) mouth += (wanted - mouth) * min(1f, seconds * if (wanted > mouth) 22f else 16f)
        }
        swallowed = if (critter < 0 && near < SWALLOW_FROM) nearest else -1
        swallowedCritter = critter
        swallowGap = pullGap

        seen = history
        seenFruits = fruits
        seenCoin = coin
        seenPlan = if (ambient == null) null else plan
        seenDirection = heading
        headOrdinal = history.headOrdinal
        headX = head.point.x
        headY = head.point.y
        lastTime = time
    }

    /**
     * Presses for one frame what the body does not hold: the head on its way, [ahead] of the next cell,
     * and the fruits. [landing] stands in for the weight of a fruit not yet settled, unless negative.
     * With [near], a settled fruit is pressed only if one of the cells around it is marked there.
     */
    fun pressGround(ahead: Float = this.ahead, landing: Float = -1f, near: BooleanArray? = null) {
        if (!bladed) return
        grass.startFrame()
        if (ahead > 0f) grass.pressPiece(incoming, ahead)
        for (i in 0 until fruitCount) {
            val own = fruitWeightAt(i)
            val weight = if (own >= 1f || landing < 0f) own else landing
            if (weight > 0f && (near == null || own < 1f || around(i, near))) {
                grass.pressFruit(fruitColumn[i], fruitRow[i], weight)
            }
        }
    }

    private fun around(fruit: Int, marked: BooleanArray): Boolean {
        for (dy in -1..1) for (dx in -1..1) {
            val column = wrap(fruitColumn[fruit] + dx, board.columns)
            if (marked[wrap(fruitRow[fruit] + dy, board.rows) * board.columns + column]) return true
        }
        return false
    }

    /** Whether this history carries on from the last one shown, rather than being another round. */
    private fun follows(history: RenderHistory): Boolean {
        val last = seen ?: return false
        if (history === last) return true
        if (history.sessionId != last.sessionId || history.headOrdinal < headOrdinal) return false
        val index = history.visits.size - 1 - (history.headOrdinal - headOrdinal).toInt()
        if (index < 0) return false
        val visit = history.visits[index]
        return visit.ordinal == headOrdinal && visit.point.x == headX && visit.point.y == headY
    }

    private fun clear() {
        grass.clear()
        fruitCount = 0
        coinIndex = -1
        eatenAt.fill(LONG_AGO)
        eatenCritter.fill(false)
        eaten = 0
        trailFirst = 0
        trailCount = 0
        trailOrdinal = -1L
        tailCount = 0
        held.count = 0
    }

    /**
     * Presses the grass under the body and lets go of what the tail has left. Unless [whole], only the
     * grass around what changed is pressed again: the rest keeps what it holds, which comes to the same.
     */
    private fun press(history: RenderHistory, heading: Direction, moved: Boolean, whole: Boolean) {
        val visits = history.visits
        val now = history.headOrdinal.toFloat()
        if (moved && bladed) grass.release(now)
        holding.count = 0
        tailCount = 0
        for (i in 0 until visits.size) {
            val visit = visits[i]
            val point = visit.point
            val next = if (i < visits.size - 1) visits[i + 1].point else null
            var outX = if (next != null) (next.x - point.x).roundToInt() else heading.dx
            var outY = if (next != null) (next.y - point.y).roundToInt() else heading.dy
            var inX = outX
            var inY = outY
            if (i > 0) {
                inX = (point.x - visits[i - 1].point.x).roundToInt()
                inY = (point.y - visits[i - 1].point.y).roundToInt()
            }
            val column = wrap(floor(point.x).toInt(), board.columns)
            val row = wrap(floor(point.y).toInt(), board.rows)
            if (visit.ordinal < history.tailOrdinal) {
                // The history keeps only one stretch behind the tail. The one before it says how it began.
                if (trailCount > 0) {
                    val before = trail(trailCount - 1)
                    if (wrap(before.column + before.outX, board.columns) == column &&
                        wrap(before.row + before.outY, board.rows) == row) {
                        inX = before.outX
                        inY = before.outY
                    }
                }
                piece.set(column, row, inX, inY, outX, outY)
                if (visit.ordinal > trailOrdinal) {
                    trailOrdinal = visit.ordinal
                    addTrail(piece, now)
                    if (bladed) grass.leave(piece, now)
                }
            } else {
                // The snake never turns straight back, so a mistaken pair would only be one cell long.
                if (inX == -outX && inY == -outY) {
                    inX = outX
                    inY = outY
                }
                val tailEnd = visit.ordinal < history.tailOrdinal + TAIL_PIECES
                holding.add(visit.ordinal, tailEnd).set(column, row, inX, inY, outX, outY)
                if (tailEnd && tailCount < TAIL_PIECES) {
                    tailPiece[tailCount++].set(column, row, inX, inY, outX, outY)
                }
            }
        }
        if (!bladed) {
            // Nothing is held on a board without blades.
        } else if (whole) {
            grass.startBody()
            for (i in 0 until holding.count) grass.holdBody(holding.piece(i), holding.tailEnd(i))
        } else {
            holdChanges()
        }
        held = holding.also { holding = held }
        while (trailCount > 0 && now - trailSince[trailFirst] > look.fadeMoves + 1) {
            trailFirst = (trailFirst + 1) % TRAIL
            trailCount--
        }
    }

    /** Works out again the grass around the pieces that came, went or changed their shape. */
    private fun holdChanges() {
        grass.startChange()
        var old = 0
        var new = 0
        // Both lists are in the order of the visits, so one pass pairs them.
        while (old < held.count || new < holding.count) {
            val gone = new == holding.count || old < held.count && held.ordinal(old) < holding.ordinal(new)
            val added = old == held.count || new < holding.count && holding.ordinal(new) < held.ordinal(old)
            if (!gone && !added && held.same(old, holding, new)) {
                old++
                new++
                continue
            }
            if (!added) held.piece(old++).let { grass.letGo(it.column, it.row) }
            if (!gone) holding.piece(new++).let { grass.letGo(it.column, it.row) }
        }
        for (i in 0 until holding.count) {
            val piece = holding.piece(i)
            if (grass.reachesLetGo(piece.column, piece.row)) grass.holdAgain(piece, holding.tailEnd(i))
        }
    }

    private fun addTrail(from: RoutePiece, at: Float) {
        if (trailCount == TRAIL) {
            trailFirst = (trailFirst + 1) % TRAIL
            trailCount--
        }
        val slot = (trailFirst + trailCount) % TRAIL
        trailPiece[slot].set(from.column, from.row, from.inX, from.inY, from.outX, from.outY)
        trailSince[slot] = at
        trailCount++
    }

    /** A fruit that stays keeps its age. A new one falls, and the grass of a gone one stands up. */
    private fun takeFruits(fruits: List<RenderApple>, coin: GridPoint?, fresh: Boolean, ate: Boolean,
        ateFruit: Boolean, now: Float) {
        val before = fruitCount
        val fruitsBefore = if (coinIndex < 0) before else coinIndex
        for (i in 0 until before) {
            wasColumn[i] = fruitColumn[i]
            wasRow[i] = fruitRow[i]
            wasKind[i] = fruitKind[i]
            wasSince[i] = fruitSince[i]
        }
        val fruitsNow = min(fruits.size, MAX_FRUITS - 1)
        coinIndex = if (coin == null) -1 else fruitsNow
        fruitCount = if (coin == null) fruitsNow else fruitsNow + 1
        var changed = ate || fruitCount != before
        val renewed = ateFruit && fruitsNow >= fruitsBefore
        for (i in 0 until fruitCount) {
            val cell = if (i == coinIndex) coin!! else fruits[i].cell
            val kind = if (i == coinIndex) COIN else fruits[i].fruit.ordinal
            fruitColumn[i] = cell.x
            fruitRow[i] = cell.y
            fruitKind[i] = kind
            var since = if (fresh) -LONG_AGO else now
            // Once one is eaten and replaced all on the board are new, even in the same cell. The ones left
            // after a round's last bite are not, and neither is the coin, which is not replaced with them.
            if (!renewed || kind == COIN) for (old in 0 until before) {
                if (wasColumn[old] == cell.x && wasRow[old] == cell.y && wasKind[old] == kind) {
                    since = wasSince[old]
                }
            }
            fruitSince[i] = since
            if (i < before && (wasColumn[i] != fruitColumn[i] || wasRow[i] != fruitRow[i] ||
                    wasKind[i] != fruitKind[i])) changed = true
        }
        if (changed) version++
        if (fresh || !fruitWeight || !bladed) return
        for (old in 0 until before) {
            var stays = false
            if (!renewed || wasKind[old] == COIN) for (i in 0 until fruitCount) {
                if (fruitColumn[i] == wasColumn[old] && fruitRow[i] == wasRow[old]) stays = true
            }
            if (!stays) grass.leaveFruit(wasColumn[old], wasRow[old], now)
        }
    }

    private fun wrap(value: Int, size: Int) = ((value % size) + size) % size

    /** The pieces of one body. Its places are used again, so a move makes nothing new. */
    private class Body {
        private class Place {
            var ordinal = 0L
            var tailEnd = false
            val piece = RoutePiece()
        }

        private val places = ArrayList<Place>()
        var count = 0

        fun add(ordinal: Long, tailEnd: Boolean): RoutePiece {
            if (count == places.size) places.add(Place())
            val place = places[count++]
            place.ordinal = ordinal
            place.tailEnd = tailEnd
            return place.piece
        }

        fun ordinal(index: Int) = places[index].ordinal
        fun tailEnd(index: Int) = places[index].tailEnd
        fun piece(index: Int) = places[index].piece

        fun same(index: Int, other: Body, at: Int): Boolean {
            val a = places[index]
            val b = other.places[at]
            return a.ordinal == b.ordinal && a.tailEnd == b.tailEnd && a.piece.column == b.piece.column &&
                a.piece.row == b.piece.row && a.piece.inX == b.piece.inX && a.piece.inY == b.piece.inY &&
                a.piece.outX == b.piece.outX && a.piece.outY == b.piece.outY
        }
    }

    private companion object {
        const val MAX_FRUITS = 8
        /** The gold coin's kind, after the fruits' own. */
        const val COIN = -1
        const val MAX_BUMPS = 3
        /** Room for the longest fade, SNOW's and DESERT's 21 moves. */
        const val TRAIL = 24
        const val TAIL_PIECES = 2
        const val LONG_AGO = 1_000_000f
    }
}
