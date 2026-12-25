package com.acp.snakemath.core.game

import com.acp.snakemath.core.model.BoardSize
import com.acp.snakemath.core.model.CRICKET_CHECK_INTERVAL_MILLIS
import com.acp.snakemath.core.model.Cricket
import com.acp.snakemath.core.model.CricketFacing
import com.acp.snakemath.core.model.CricketGroup
import com.acp.snakemath.core.model.GridPoint

internal object CricketRules {
    private const val ACTIVE_WINDOW_MILLIS = 10_000L
    private const val PERCENT_ROLL_BOUND = 100
    private const val APPEARANCE_PERCENT = 50
    private const val SINGLE_CRICKET_PERCENT = 80
    private const val STAGGER_STEPS = 2

    fun advanceHops(group: CricketGroup): CricketGroup = group.copy(crickets = group.crickets.map { cricket ->
        when (cricket.hopStep) {
            1 -> cricket.copy(source = cricket.target, hopStep = 2)
            3 -> cricket.copy(hopStep = 0)
            else -> cricket.copy(hopStep = cricket.hopStep + 1)
        }
    })

    /**
     * Fix takeoff routes for the next interval in identity order. Earlier choices reserve immediately.
     * [taken] is the snake, and any other cell crickets must keep off.
     */
    fun planHops(
        group: CricketGroup,
        board: BoardSize,
        taken: List<GridPoint>,
        apple: GridPoint,
        headDestination: GridPoint,
        chooseIndex: (Int) -> Int,
    ): CricketGroup {
        if (group.crickets.none { it.hopStep == 0 }) return group

        val crickets = group.crickets.sortedBy { it.id }.toMutableList()
        val occupied = taken.toSet() + apple + headDestination
        for ((index, cricket) in crickets.withIndex()) {
            if (cricket.hopStep != 0) continue
            // If the head is moving onto the source, leave the cricket in place for that catch.
            if (cricket.source == headDestination) continue
            val reserved = occupied.toMutableSet()
            for ((otherIndex, other) in crickets.withIndex()) {
                if (otherIndex != index) reserved.addAll(other.reservedCells)
            }
            val candidates = buildList {
                for (dy in -1..1) for (dx in -1..1) {
                    if (dx == 0 && dy == 0) continue
                    val target = GridPoint(cricket.source.x + dx, cricket.source.y + dy)
                    if (board.contains(target) && cricket.pathTo(target).none { it in reserved }) add(target)
                }
            }
            if (candidates.isEmpty()) continue

            val target = candidates[chooseBoundedIndex(candidates.size, chooseIndex)]
            val facing = when {
                target.x < cricket.source.x -> CricketFacing.LEFT
                target.x > cricket.source.x -> CricketFacing.RIGHT
                else -> cricket.facing
            }
            crickets[index] = cricket.copy(target = target, facing = facing)
        }
        return group.copy(crickets = crickets)
    }

    /** Call after resolving the frozen move so a catch at expiry still counts. */
    fun advanceWindow(
        group: CricketGroup,
        activeMillis: Long,
        board: BoardSize,
        taken: List<GridPoint>,
        apple: GridPoint,
        chooseIndex: (Int) -> Int,
    ): CricketGroup {
        if (activeMillis < group.nextCheckMillis) {
            val expiry = group.expiresAtMillis
            return if (expiry != null && activeMillis >= expiry) {
                CricketGroup(nextCheckMillis = group.nextCheckMillis)
            } else group
        }

        // The current absolute window is the only one a late boundary can open.
        val windowAge = activeMillis % CRICKET_CHECK_INTERVAL_MILLIS
        val windowStart = activeMillis - windowAge
        val nextCheck = windowStart + CRICKET_CHECK_INTERVAL_MILLIS
        if (windowAge >= ACTIVE_WINDOW_MILLIS ||
            chooseBoundedIndex(PERCENT_ROLL_BOUND, chooseIndex) >= APPEARANCE_PERCENT
        ) {
            return CricketGroup(nextCheckMillis = nextCheck)
        }

        val count = if (chooseBoundedIndex(PERCENT_ROLL_BOUND, chooseIndex) < SINGLE_CRICKET_PERCENT) 1 else 2
        val occupied = taken.toSet()
        val candidates = mutableListOf<GridPoint>()
        for (y in 0 until board.rows) for (x in 0 until board.columns) {
            val point = GridPoint(x, y)
            if (point != apple && point !in occupied) candidates.add(point)
        }
        val crickets = List(minOf(count, candidates.size)) { slot ->
            val source = candidates.removeAt(chooseBoundedIndex(candidates.size, chooseIndex))
            Cricket(id = windowStart + slot, source = source, hopStep = slot * STAGGER_STEPS)
        }
        val expiry = if (crickets.isEmpty()) null else windowStart + ACTIVE_WINDOW_MILLIS
        return CricketGroup(crickets, nextCheck, expiry)
    }

    private fun chooseBoundedIndex(bound: Int, chooseIndex: (Int) -> Int): Int {
        val index = chooseIndex(bound)
        require(index in 0 until bound) { "Cricket choice must be in 0 until $bound" }
        return index
    }
}
