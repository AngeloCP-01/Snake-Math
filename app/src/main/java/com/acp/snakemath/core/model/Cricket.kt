package com.acp.snakemath.core.model

enum class CricketFacing { LEFT, RIGHT }

/** Steps 0 and 1 are flight intervals, and steps 2 and 3 are grounded intervals. */
data class Cricket(
    val id: Long,
    val source: GridPoint,
    val target: GridPoint = source,
    val hopStep: Int = 0,
    val facing: CricketFacing = CricketFacing.RIGHT,
) {
    /** The full route stays reserved until landing, when source and target become the same cell. */
    val reservedCells: Set<GridPoint> = pathTo(target)

    /** Contact is evaluated at the end of this interval. */
    internal val catchCell: GridPoint get() = if (hopStep == 1) target else source

    internal fun pathTo(landing: GridPoint): Set<GridPoint> = buildSet {
        add(source)
        add(landing)
        if (source.x != landing.x && source.y != landing.y) {
            add(GridPoint(source.x, landing.y))
            add(GridPoint(landing.x, source.y))
        }
    }
}

/** Keeps the next deadline even after every cricket is caught. */
class CricketGroup(
    crickets: List<Cricket> = emptyList(),
    val nextCheckMillis: Long = CRICKET_CHECK_INTERVAL_MILLIS,
    val expiresAtMillis: Long? = null,
) {
    val crickets: List<Cricket> = buildList(crickets.size) { addAll(crickets) }

    internal fun copy(
        crickets: List<Cricket> = this.crickets,
        nextCheckMillis: Long = this.nextCheckMillis,
        expiresAtMillis: Long? = this.expiresAtMillis,
    ): CricketGroup = CricketGroup(crickets, nextCheckMillis, expiresAtMillis)
}

internal const val CRICKET_CHECK_INTERVAL_MILLIS = 15_000L
