package com.acp.snakemath.core.game

import com.acp.snakemath.core.model.BoardSize
import com.acp.snakemath.core.model.ClassicConfig
import com.acp.snakemath.core.model.ClassicState
import com.acp.snakemath.core.model.ClassicStatus
import com.acp.snakemath.core.model.Cricket
import com.acp.snakemath.core.model.CricketGroup
import com.acp.snakemath.core.model.Direction
import com.acp.snakemath.core.model.GridPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class ClassicCricketTest {
    private val noDraw: (Int) -> Int = { error("Unexpected draw with bound $it") }

    @Test fun wrappedCatchLeavesAppleInPlace() {
        val cricketCell = GridPoint(0, 2)
        val ready = readyWithCrickets(cricket(1, cricketCell))
        val running = ClassicEngine.turn(ready, Direction.RIGHT)
        val plan = checkNotNull(running.plannedMove)
        assertEquals(cricketCell, plan.destination)
        assertEquals(1L, plan.cricketId)
        assertFalse(plan.collectsApple)

        val caught = tick(running)
        assertEquals(20, caught.score)
        assertEquals(listOf(cricketCell) + ready.snake, caught.snake)
        assertEquals(1, caught.pendingGrowth)
        assertEquals(ready.apple, caught.apple)
        assertTrue(caught.cricketGroup!!.crickets.isEmpty())

        val grown = tick(caught, activeMillis = 480)
        assertEquals(20, grown.score)
        assertEquals(ready.snake.size + 2, grown.snake.size)
        assertEquals(0, grown.pendingGrowth)
        assertEquals(ready.apple, grown.apple)
    }

    @Test fun consecutiveCatchesStackRemainingGrowth() {
        val ready = readyWithCrickets(cricket(1, GridPoint(0, 2)), cricket(2, GridPoint(1, 2)))
        var state = ClassicEngine.turn(ready, Direction.RIGHT)
        state = tick(state)
        state = tick(state, activeMillis = 480)
        assertEquals(40, state.score)
        assertEquals(2, state.pendingGrowth)
        state = tick(state, activeMillis = 720)
        state = tick(state, activeMillis = 960)
        assertEquals(40, state.score)
        assertEquals(ready.snake.size + 4, state.snake.size)
        assertEquals(0, state.pendingGrowth)
    }

    @Test fun appleAndCricketCanBeCollectedInEitherOrder() {
        for ((appleX, cricketX) in listOf(0 to 1, 1 to 0)) {
            val ready = readyWithCrickets(cricket(1, GridPoint(cricketX, 2)))
                .copy(apple = GridPoint(appleX, 2))
            var appleDraws = 0
            val chooseApple: (Int) -> Int = { appleDraws++; 0 }
            var state = ClassicEngine.turn(ready, Direction.RIGHT)
            state = tick(state, chooseApple = chooseApple)
            state = tick(state, activeMillis = 480, chooseApple = chooseApple)
            state = tick(state, activeMillis = 720)
            assertEquals(1, appleDraws)
            assertEquals(30, state.score)
            assertEquals(ready.snake.size + 3, state.snake.size)
            assertEquals(0, state.pendingGrowth)
        }
    }

    @Test fun lethalSecondMoveRetainsPointsAndClearsPendingGrowth() {
        val config = ClassicConfig(BoardSize(4, 4), (3 downTo 1).map { GridPoint(it, 2) }, Direction.RIGHT)
        val ready = ClassicEngine.create(config, enableCrickets = true) { 0 }
            .copy(cricketGroup = CricketGroup(listOf(cricket(1, GridPoint(0, 2)), cricket(2, GridPoint(2, 0)))))
        val caught = tick(ClassicEngine.turn(ready, Direction.RIGHT))
        assertEquals(20, caught.score)
        assertEquals(1, caught.pendingGrowth)
        assertTrue(caught.plannedMove!!.hitsBody)
        val lost = tick(caught, activeMillis = 15_000)
        assertEquals(ClassicStatus.GAME_OVER, lost.status)
        assertEquals(caught.snake, lost.snake)
        assertEquals(caught.apple, lost.apple)
        assertEquals(20, lost.score)
        assertEquals(0, lost.pendingGrowth)
        assertSame(caught.cricketGroup, lost.cricketGroup)
    }

    @Test fun optInCreatesAnEmptyScheduleAndLegacyCallsKeepAppleOnly() {
        val config = ClassicConfig.phone()
        assertNull(ClassicEngine.create(config) { 0 }.cricketGroup)
        val enabled = ClassicEngine.create(config, enableCrickets = true) { 0 }
        assertNotNull(enabled.cricketGroup)
        assertTrue(enabled.cricketGroup!!.crickets.isEmpty())
        assertEquals(15_000L, enabled.cricketGroup.nextCheckMillis)
        assertEquals(0, enabled.pendingGrowth)
    }

    @Test fun sourceThenLandingDefinesTheCatch() {
        val source = GridPoint(0, 2)
        val landing = GridPoint(1, 2)
        val takeoff = Cricket(1, source, landing)
        val atSource = ClassicEngine.turn(readyWithCrickets(takeoff), Direction.RIGHT)
        assertEquals(1L, atSource.plannedMove!!.cricketId)
        assertEquals(20, tick(atSource).score)

        // The head enters just as the cricket leaves the source. The artwork can cross the head.
        val crossing = ClassicEngine.turn(readyWithCrickets(takeoff.copy(hopStep = 1)), Direction.RIGHT)
        assertNull(crossing.plannedMove!!.cricketId)
        val landed = tick(crossing)
        assertEquals(0, landed.score)
        val cricket = landed.cricketGroup!!.crickets.single()
        assertEquals(takeoff.id, cricket.id)
        assertEquals(2, cricket.hopStep)
        assertEquals(setOf(landing), cricket.reservedCells)
        assertEquals(1L, landed.plannedMove!!.cricketId)
        assertEquals(20, tick(landed).score)

        val landingCatch = takeoff.copy(source = GridPoint(1, 3), target = source, hopStep = 1)
        val running = ClassicEngine.turn(readyWithCrickets(landingCatch), Direction.RIGHT)
        assertEquals(1L, running.plannedMove!!.cricketId)
        assertEquals(20, tick(running).score)
    }

    @Test fun takeoffRespectsQueuedHeadDestinationAndLaterSwipesDoNotChangeThePlan() {
        val start = readyWithCrickets()
        val running = ClassicEngine.turn(start, Direction.RIGHT)
        val queued = ClassicEngine.turn(running, Direction.UP)
        val newHead = GridPoint(0, 2)
        val target = GridPoint(0, 1)
        val spawned = tick(queued, activeMillis = 15_120, chooseCricket = spawnAt(queued, newHead, target))
        val cricket = spawned.cricketGroup!!.crickets.single()
        assertEquals(target, cricket.source)
        assertEquals(target, cricket.target)
        val plan = checkNotNull(spawned.plannedMove)
        assertEquals(cricket.id, plan.cricketId)

        val lateSwipe = ClassicEngine.turn(spawned, Direction.LEFT)
        assertSame(plan, lateSwipe.plannedMove)
        assertSame(spawned.cricketGroup, lateSwipe.cricketGroup)
        assertEquals(20, tick(lateSwipe, activeMillis = 15_360).score)
    }

    @Test fun secondCricketStartsTwoMovesLater() {
        val start = ClassicEngine.turn(readyWithCrickets(), Direction.RIGHT)
        val draws = ArrayDeque(listOf(0, 99, 0, 0))
        var hopDraws = 0
        val pickHop: (Int) -> Int = { hopDraws++; it - 1 }
        val appearing = tick(start, 15_120, chooseCricket = { draws.removeFirst() }, chooseHop = pickHop)
        val first = appearing.cricketGroup!!.crickets.first()
        val second = appearing.cricketGroup.crickets.last()
        assertEquals(listOf(0, 2), listOf(first.hopStep, second.hopStep))
        assertTrue(first.source != first.target)
        assertEquals(second.source, second.target)
        assertEquals(1, hopDraws)
        val airborne = tick(appearing, 15_360, chooseHop = pickHop)
        assertEquals(listOf(1, 3), airborne.cricketGroup!!.crickets.map { it.hopStep })
        assertEquals(1, hopDraws)
        val staggered = tick(airborne, 15_600, chooseHop = pickHop)
        assertEquals(listOf(2, 0), staggered.cricketGroup!!.crickets.map { it.hopStep })
        assertEquals(first.target, staggered.cricketGroup.crickets.first().source)
        assertTrue(staggered.cricketGroup.crickets.last().target != second.source)
        assertEquals(2, hopDraws)
    }

    @Test fun plannedCatchWinsAtExpiry() {
        val catch = Cricket(15_000, GridPoint(0, 3), GridPoint(0, 2), hopStep = 1)
        val partner = cricket(15_001, GridPoint(3, 0))
        val ready = readyWithCrickets(catch, partner).copy(cricketGroup = CricketGroup(
            listOf(catch, partner), nextCheckMillis = 30_000, expiresAtMillis = 25_000,
        ))
        val running = ClassicEngine.turn(ready, Direction.RIGHT)
        val expired = tick(running, 25_200)
        assertEquals(20, expired.score)
        assertEquals(1, expired.pendingGrowth)
        assertTrue(expired.cricketGroup!!.crickets.isEmpty())
        assertEquals(30_000L, expired.cricketGroup.nextCheckMillis)
        assertNull(expired.cricketGroup.expiresAtMillis)
        assertEquals(20, tick(expired, 25_440).score)
    }

    @Test fun pendingGrowthMakesTailLethal() {
        val cells = listOf(GridPoint(1, 1), GridPoint(1, 2), GridPoint(2, 2), GridPoint(2, 1))
        val config = ClassicConfig(BoardSize(4, 4), cells, Direction.UP)
        val ready = ClassicEngine.create(config, enableCrickets = true) { 0 }
        val vacating = ClassicEngine.turn(ready, Direction.RIGHT)
        assertFalse(vacating.plannedMove!!.hitsBody)
        assertEquals(listOf(cells.last()) + cells.dropLast(1), tick(vacating).snake)

        val holding = ClassicEngine.turn(ready.copy(pendingGrowth = 1), Direction.RIGHT)
        assertTrue(holding.plannedMove!!.grows)
        assertTrue(holding.plannedMove.hitsBody)
        val lost = tick(holding)
        assertEquals(ClassicStatus.GAME_OVER, lost.status)
        assertEquals(cells, lost.snake)
        assertEquals(0, lost.pendingGrowth)
    }

    @Test fun appleReplacementCanDisplaceACricketOnAReservedDiagonalSide() {
        val path = Cricket(1, GridPoint(4, 1), GridPoint(3, 0), hopStep = 1)
        val partner = cricket(2, GridPoint(7, 4))
        val reservedSide = GridPoint(3, 1)
        val ready = readyWithCrickets(path, partner).copy(apple = GridPoint(0, 2))
        val running = ClassicEngine.turn(ready, Direction.RIGHT)
        val after = tick(running, chooseApple = { bound ->
            assertEquals(36, bound)
            11 // Row 1, column 3. The snake occupies four cells in row 2.
        })
        assertEquals(reservedSide, after.apple)
        assertEquals(10, after.score)
        assertEquals(0, after.pendingGrowth)
        assertEquals(listOf(partner.id), after.cricketGroup!!.crickets.map { it.id })
    }

    @Test fun finalCellCompletionDiscardsGrowthBeforeAnyDraw() {
        val cells = listOf(GridPoint(1, 0), GridPoint(1, 1), GridPoint(0, 1), GridPoint(0, 2), GridPoint(1, 2),
            GridPoint(2, 2), GridPoint(3, 2), GridPoint(3, 1), GridPoint(2, 1), GridPoint(2, 0), GridPoint(3, 0))
        val config = ClassicConfig(BoardSize(4, 3), cells, Direction.UP)
        val ready = ClassicEngine.create(config, enableCrickets = true) { 0 }.copy(pendingGrowth = 2)
        val running = ClassicEngine.turn(ready, Direction.LEFT)
        val completed = tick(running, 15_120)
        assertEquals(ClassicStatus.COMPLETED, completed.status)
        assertEquals(10, completed.score)
        assertEquals(12, completed.snake.size)
        assertEquals(0, completed.pendingGrowth)
        assertNull(completed.apple)
        assertTrue(completed.cricketGroup!!.crickets.isEmpty())
        assertNull(completed.plannedMove)
    }

    private fun spawnAt(state: ClassicState, newHead: GridPoint, source: GridPoint): (Int) -> Int {
        val board = state.config.board
        val occupied = listOf(newHead, state.apple) + state.snake.dropLast(1)
        val free = (0 until board.rows).flatMap { y -> (0 until board.columns).map { x -> GridPoint(x, y) } }
            .filterNot { it in occupied }
        val draws = ArrayDeque(listOf(0, 0, free.indexOf(source)))
        return { draws.removeFirst() }
    }

    private fun readyWithCrickets(vararg crickets: Cricket): ClassicState {
        val config = ClassicConfig(BoardSize(8, 5), (7 downTo 5).map { GridPoint(it, 2) }, Direction.RIGHT)
        return ClassicEngine.create(config, enableCrickets = true) { 0 }
            .copy(cricketGroup = CricketGroup(crickets.toList()))
    }

    private fun cricket(id: Long, cell: GridPoint): Cricket = Cricket(id, cell, hopStep = 2)

    private fun tick(
        state: ClassicState,
        activeMillis: Long = 240,
        chooseApple: (Int) -> Int = noDraw,
        chooseCricket: (Int) -> Int = noDraw,
        chooseHop: (Int) -> Int = noDraw,
    ): ClassicState = ClassicEngine.tick(state, activeMillis, chooseApple, chooseCricket, chooseHop)
}
