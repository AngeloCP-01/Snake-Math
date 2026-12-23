package com.acp.snakemath.core.game

import com.acp.snakemath.core.model.BoardSize
import com.acp.snakemath.core.model.Cricket
import com.acp.snakemath.core.model.CricketFacing
import com.acp.snakemath.core.model.CricketGroup
import com.acp.snakemath.core.model.GridPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class CricketRulesTest {
    @Test fun reservedPathsDoNotCross() {
        val board = BoardSize(6, 5)
        val first = Cricket(1, GridPoint(1, 1))
        val second = Cricket(2, GridPoint(3, 1))
        val group = CricketGroup(listOf(second, first))
        val bounds = mutableListOf<Int>()
        val planned = CricketRules.planHops(group, board, emptyList(), GridPoint(5, 4), GridPoint(0, 4)) {
            bounds.add(it)
            it - 1
        }
        val (a, b) = planned.crickets
        assertEquals(listOf(8, 5), bounds)
        assertEquals(first.id, a.id)
        assertEquals(GridPoint(2, 2), a.target)
        assertEquals(setOf(GridPoint(1, 1), GridPoint(2, 2), GridPoint(1, 2), GridPoint(2, 1)), a.reservedCells)
        assertEquals(second.id, b.id)
        assertTrue(a.reservedCells.intersect(b.reservedCells).isEmpty())
    }

    @Test fun allEightDirectionsUseOneBoundedDrawAndHorizontalFacing() {
        val source = GridPoint(2, 2)
        val cricket = Cricket(1, source, facing = CricketFacing.LEFT)
        val board = BoardSize(5, 5)
        val actual = (0 until 8).map { choice ->
            CricketRules.planHops(CricketGroup(listOf(cricket)), board, emptyList(), GridPoint(0, 0), GridPoint(4, 4)) {
                assertEquals(8, it)
                choice
            }.crickets.single()
        }
        val expected = (1..3).flatMap { y -> (1..3).map { x -> GridPoint(x, y) } }.filterNot { it == source }
        assertEquals(expected.toSet(), actual.map { it.target }.toSet())
        actual.forEach { assertEquals(if (it.target.x > source.x) CricketFacing.RIGHT else CricketFacing.LEFT, it.facing) }
    }

    @Test fun blockedCricketJumpsInPlace() {
        val board = BoardSize(4, 4)
        val source = GridPoint(0, 0)
        val snake = listOf(GridPoint(0, 1), GridPoint(1, 1))
        val apple = GridPoint(3, 0)
        val wrappedHeadDestination = GridPoint(1, 0)
        val cricket = Cricket(1, source, facing = CricketFacing.LEFT)
        val planned = CricketRules.planHops(CricketGroup(listOf(cricket)), board, snake, apple, wrappedHeadDestination) {
            error("Blocked cricket must jump without a draw")
        }
        assertEquals(cricket, planned.crickets.single())
        assertEquals(setOf(source), planned.crickets.single().reservedCells)
    }

    @Test fun wrapAndDiagonalSideObstaclesRemoveCandidates() {
        val source = GridPoint(0, 0)
        val board = BoardSize(5, 5)
        val snake = listOf(GridPoint(0, 1))
        val planned = CricketRules.planHops(CricketGroup(listOf(Cricket(1, source))), board, snake,
            GridPoint(4, 4), GridPoint(4, 0)) {
            assertEquals(1, it)
            0
        }
        assertEquals(GridPoint(1, 0), planned.crickets.single().target)
    }
    private val board = BoardSize(3, 2)
    private val apple = GridPoint(0, 1)
    private val snake = listOf(GridPoint(0, 0))

    @Test fun appearanceAndCountBoundaries() {
        val counts = MutableList(3) { 0 }
        for (appearance in 0..99) {
            for (count in 0..99) {
                var draw = 0
                val outcome = advance(CricketGroup(), 15_000) {
                    when (draw++) {
                        0 -> appearance
                        1 -> count
                        else -> 0
                    }
                }
                counts[outcome.crickets.size]++
            }
        }
        assertEquals(listOf(5000, 4000, 1000), counts)

        assertEquals(1, advanceWithDraws(CricketGroup(), 15_000, 100 to 49, 100 to 79, 4 to 0).crickets.size)
        assertEquals(2, advanceWithDraws(CricketGroup(), 15_000, 100 to 49, 100 to 80, 4 to 0, 3 to 0).crickets.size)
        val miss = advanceWithDraws(CricketGroup(), 15_000, 100 to 50)
        assertEquals(0, miss.crickets.size)
        assertEquals(30_000L, miss.nextCheckMillis)
        assertNoDraws(miss, 23_000)
    }

    @Test fun windowsUseAbsoluteActiveTime() {
        val initial = CricketGroup()
        assertNoDraws(initial, 14_999)
        val first = advanceWithDraws(initial, 15_000, 100 to 0, 100 to 0, 4 to 0)
        assertEquals(25_000L, first.expiresAtMillis)
        assertEquals(30_000L, first.nextCheckMillis)
        assertEquals(first.crickets, assertNoDraws(first, 15_000).crickets)
        assertEquals(first.crickets, assertNoDraws(first, 24_999).crickets)
        assertNoDraws(first.copy(crickets = emptyList()), 24_999)

        val expired = assertNoDraws(first, 25_000)
        assertEquals(0, expired.crickets.size)
        assertNull(expired.expiresAtMillis)
        assertEquals(30_000L, expired.nextCheckMillis)
        val second = advanceWithDraws(expired, 30_000, 100 to 0, 100 to 0, 4 to 0)
        assertEquals(40_000L, second.expiresAtMillis)
        assertEquals(45_000L, second.nextCheckMillis)
        assertEquals(30_000L, second.crickets.single().id)

        val late = advanceWithDraws(first, 49_999, 100 to 0, 100 to 0, 4 to 0)
        assertEquals(55_000L, late.expiresAtMillis)
        assertEquals(60_000L, late.nextCheckMillis)
        assertEquals(45_000L, late.crickets.single().id)
        assertEquals(late.crickets, assertNoDraws(late, 54_999).crickets)
        assertEquals(0, assertNoDraws(late, 55_000).crickets.size)

        val skipped = assertNoDraws(initial, 25_000)
        assertEquals(0, skipped.crickets.size)
        assertEquals(30_000L, skipped.nextCheckMillis)
        assertEquals(second.crickets,
            advanceWithDraws(skipped, 30_000, 100 to 0, 100 to 0, 4 to 0).crickets)
        val skippedLate = assertNoDraws(first, 55_000)
        assertEquals(0, skippedLate.crickets.size)
        assertEquals(60_000L, skippedLate.nextCheckMillis)
    }

    @Test fun scarceCellsLimitTheGroup() {
        val occupied = mutableListOf(GridPoint(0, 0), GridPoint(1, 0), GridPoint(2, 0))
        val firstOpen = GridPoint(1, 1)
        val secondOpen = GridPoint(2, 1)
        val zero = advanceWithDraws(CricketGroup(), 15_000, 100 to 0, 100 to 99,
            occupied = occupied + listOf(firstOpen, secondOpen))
        assertEquals(0, zero.crickets.size)
        assertEquals(30_000L, zero.nextCheckMillis)

        val one = advanceWithDraws(CricketGroup(), 15_000, 100 to 0, 100 to 99, 1 to 0,
            occupied = occupied + secondOpen)
        assertEquals(listOf(firstOpen), one.crickets.map { it.source })

        val before = occupied.toList()
        for ((index, expectedCells) in listOf(listOf(firstOpen, secondOpen), listOf(secondOpen, firstOpen)).withIndex()) {
            val two = advanceWithDraws(CricketGroup(), 15_000, 100 to 0, 100 to 99, 2 to index, 1 to 0,
                occupied = occupied)
            assertEquals(expectedCells, two.crickets.map { it.source })
            assertEquals(expectedCells, two.crickets.map { it.target })
            assertEquals(listOf(15_000L, 15_001L), two.crickets.map { it.id })
            assertEquals(listOf(0, 2), two.crickets.map { it.hopStep })
            assertEquals(listOf(CricketFacing.RIGHT, CricketFacing.RIGHT), two.crickets.map { it.facing })
            assertEquals(before, occupied)
        }
    }

    @Test fun placementIncludesEmptyCellsWhenTheHeadIsSurrounded() {
        val surroundedHead = listOf(2 to 2, 2 to 1, 3 to 1, 3 to 2, 3 to 3, 2 to 3,
            1 to 3, 1 to 2, 1 to 1, 1 to 0, 2 to 0).map { (x, y) -> GridPoint(x, y) }
        val group = advanceWithDraws(CricketGroup(), 15_000, 100 to 0, 100 to 0, 13 to 0,
            occupied = surroundedHead, board = BoardSize(5, 5), apple = GridPoint(4, 4))
        assertEquals(GridPoint(0, 0), group.crickets.single().source)
        assertEquals(GridPoint(2, 2), surroundedHead.first())
    }

    @Test fun groupsOwnTheirCollectionInputs() {
        val placed = advanceWithDraws(CricketGroup(), 15_000, 100 to 0, 100 to 99, 4 to 0, 3 to 0)
        val source = placed.crickets.toMutableList()
        val constructed = CricketGroup(crickets = source)
        val copied = placed.copy(crickets = source)
        source.clear()
        assertEquals(placed.crickets, constructed.crickets)
        assertEquals(placed.crickets, copied.crickets)
    }

    @Test fun rejectsOutOfRangeChoices() {
        for (appearance in listOf(-1, 100)) assertThrows(IllegalArgumentException::class.java) {
            advance(CricketGroup(), 15_000) { appearance }
        }
        assertThrows(IllegalArgumentException::class.java) {
            advanceWithDraws(CricketGroup(), 15_000, 100 to 0, 100 to 100)
        }
        assertThrows(IllegalArgumentException::class.java) {
            advanceWithDraws(CricketGroup(), 15_000, 100 to 0, 100 to 0, 4 to 4)
        }
    }

    private fun assertNoDraws(group: CricketGroup, activeMillis: Long): CricketGroup =
        advance(group, activeMillis) { error("Unexpected draw with bound $it at $activeMillis ms") }

    private fun advanceWithDraws(
        group: CricketGroup,
        activeMillis: Long,
        vararg draws: Pair<Int, Int>,
        occupied: List<GridPoint> = snake,
        board: BoardSize = this.board,
        apple: GridPoint = this.apple,
    ): CricketGroup {
        val iterator = draws.iterator()
        val result = CricketRules.advanceWindow(group, activeMillis, board, occupied, apple) { bound ->
            val (expectedBound, choice) = iterator.next()
            assertEquals(expectedBound, bound)
            choice
        }
        check(!iterator.hasNext()) { "Unused draws after advancing to $activeMillis ms" }
        return result
    }

    private fun advance(group: CricketGroup, activeMillis: Long, choose: (Int) -> Int): CricketGroup =
        CricketRules.advanceWindow(group, activeMillis, board, snake, apple, choose)
}
