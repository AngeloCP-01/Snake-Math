package com.acp.snakemath.core.ui.drawing

import com.acp.snakemath.core.game.MdasEngine
import com.acp.snakemath.core.model.BoardSize
import com.acp.snakemath.core.model.Cricket
import com.acp.snakemath.core.model.Direction
import com.acp.snakemath.core.model.GridPoint
import com.acp.snakemath.core.model.MdasConfig
import com.acp.snakemath.core.model.MdasDifficulty
import com.acp.snakemath.core.model.PlannedMove
import com.acp.snakemath.core.ui.components.fruitOf
import kotlin.random.Random
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BoardMotionTest {
    private val board = BoardSize(12, 16)

    /** A snake that goes on in [heading] and is shown to the board's memory. */
    private inner class Round(cells: List<GridPoint>, var heading: Direction = Direction.RIGHT,
        session: Long = 1, private val board: BoardSize = this@BoardMotionTest.board) {
        var history = RenderHistoryReducer.reset(session, board, cells)
        var head = cells.first()

        fun pose(planned: Direction? = heading, cricketId: Long? = null) = SnakeRenderPose(history, heading,
            planned?.let {
                PlannedMove(it, board.neighbor(head, it), grows = cricketId != null, hitsBody = false,
                    collectsApple = false, cricketId = cricketId)
            }, false)

        fun move(direction: Direction = heading, grows: Boolean = false) {
            val next = board.neighbor(head, direction)
            history = RenderHistoryReducer.commit(history, PlannedMove(direction, next, grows, false))
            head = next
            heading = direction
        }
    }

    private fun straight(headX: Int, headY: Int, length: Int = 3) =
        (0 until length).map { GridPoint(Math.floorMod(headX - it, board.columns), headY) }

    /** The most that any blade rooted in the cell is pressed. */
    private fun BoardMotion.pressed(column: Int, row: Int): Float {
        val first = (row * board.columns + column) * BLADES_PER_CELL
        return (first until first + BLADES_PER_CELL).maxOf { grass.pressure(it, time) }
    }

    private fun BoardMotion.pressures(): FloatArray = FloatArray(grass.size) { grass.pressure(it, time) }

    @Test fun theBodyPressesTheGrassUnderItAndNotFarAway() {
        val motion = BoardMotion(board)
        motion.update(Round(straight(5, 8)).pose(), emptyList(), 0f)
        assertEquals(1f, motion.pressed(4, 8), .001f)
        assertEquals(0f, motion.pressed(4, 3), 0f)
        assertEquals(0, motion.trailCount)
    }

    @Test fun theTrailStandsUpAsTheSnakeMovesOn() {
        // Wide enough that the snake does not come round to the same cell again.
        val wide = BoardSize(30, 16)
        val motion = BoardMotion(wide)
        val round = Round(straight(3, 8), board = wide)
        motion.update(round.pose(), emptyList(), 0f)
        val heights = mutableListOf<Float>()
        repeat(18) {
            round.move()
            motion.update(round.pose(), emptyList(), 0f)
            val first = (8 * wide.columns + 1) * BLADES_PER_CELL
            heights += (first until first + BLADES_PER_CELL).maxOf { motion.grass.pressure(it, motion.time) }
        }
        // Column 1 is the tail at first, and behind it after that.
        assertEquals("Still under the thin end", 1f, heights[0], .001f)
        for (i in 1 until heights.size) assertTrue("Rises only: $heights", heights[i] <= heights[i - 1])
        assertTrue("Half way: $heights", heights[8] in .2f..0.8f)
        assertEquals("Standing again after about three seconds: $heights", 0f, heights.last(), 0f)
        assertTrue(motion.trailCount > 0)
    }

    @Test fun theTrailAgesWithinAMoveAndStopsWhileTheGameIsPaused() {
        val motion = BoardMotion(board)
        val round = Round(straight(3, 8))
        motion.update(round.pose(), emptyList(), 0f)
        repeat(6) { round.move(); motion.update(round.pose(), emptyList(), 0f) }
        val start = motion.pressed(1, 8)
        motion.update(round.pose(), emptyList(), .5f)
        val later = motion.pressed(1, 8)
        assertTrue("$later < $start", later < start)
        val frozen = motion.pressures()
        // A paused round keeps its pose and fraction, however long it lasts.
        repeat(50) { motion.update(round.pose(), emptyList(), .5f) }
        assertArrayEquals(frozen, motion.pressures(), 0f)
        assertEquals(6 + 2 + .5f, motion.time, .001f)
    }

    @Test fun theBodyAndItsTrailCrossAnEdge() {
        val motion = BoardMotion(board)
        val round = Round(straight(11, 8))
        motion.update(round.pose(), emptyList(), 0f)
        // The head has not crossed yet, and the grass beyond the edge lies flat already.
        assertEquals(0f, motion.pressed(2, 8), 0f)
        repeat(3) { round.move(); motion.update(round.pose(), emptyList(), 0f) }
        assertEquals(1f, motion.pressed(2, 8), .001f)
        assertEquals(1f, motion.pressed(0, 8), .001f)
        repeat(5) { round.move(); motion.update(round.pose(), emptyList(), 0f) }
        // The body is now in columns 5 to 7, and the trail runs back through both sides of the edge.
        for (column in listOf(10, 11, 0, 1)) assertTrue("column $column", motion.pressed(column, 8) > .3f)
        val columns = (0 until motion.trailCount).map { motion.trail(it).column }
        assertTrue("$columns", columns.containsAll(listOf(11, 0, 1)))
    }

    @Test fun aNewRoundStartsOnStandingGrass() {
        val motion = BoardMotion(board)
        val round = Round(straight(3, 8))
        motion.update(round.pose(), emptyList(), 0f)
        repeat(6) { round.move(); motion.update(round.pose(), emptyList(), 0f) }
        assertTrue(motion.pressed(2, 8) > 0f)
        motion.update(Round(straight(5, 3), session = 2).pose(), emptyList(), 0f)
        assertEquals(0f, motion.pressed(2, 8), 0f)
        assertEquals(0, motion.trailCount)
        assertTrue(motion.pressed(4, 3) > .9f)
    }

    @Test fun showingTheSameMomentAgainGivesTheSameGrass() {
        val round = Round(straight(3, 8))
        val once = BoardMotion(board)
        val often = BoardMotion(board)
        for (motion in listOf(once, often)) motion.update(round.pose(), emptyList(), 0f)
        round.move()
        once.update(round.pose(), emptyList(), .6f)
        for (fraction in listOf(0f, .2f, .6f, .6f)) often.update(round.pose(), emptyList(), fraction)
        assertArrayEquals(once.pressures(), often.pressures(), 0f)
    }

    @Test fun theMouthOpensAlikeForRightAndWrongAnswers() {
        var draws = 0
        val question = MdasEngine.create(MdasConfig.phone(MdasDifficulty.EASY), { 0 }, { draws++ % it }).question
        val opened = question.options.map { value ->
            val fruit = RenderApple(GridPoint(7, 8), question.fruitOf(value))
            val motion = BoardMotion(board)
            val round = Round(straight(5, 8))
            listOf(0f, .25f, .5f, .75f).map { fraction ->
                motion.update(round.pose(), listOf(fruit), fraction)
                motion.mouth
            }
        }
        assertTrue(question.options.any { it == question.answer } && question.options.any { it != question.answer })
        assertEquals(1, opened.toSet().size)
        assertTrue("${opened[0]}", opened[0].last() > .9f)
    }

    @Test fun theMouthSeesAheadAcrossEdgesAndNowhereElse() {
        for ((head, direction, fruit) in listOf(
            Triple(GridPoint(11, 8), Direction.RIGHT, GridPoint(1, 8)),
            Triple(GridPoint(0, 8), Direction.LEFT, GridPoint(10, 8)),
            Triple(GridPoint(4, 0), Direction.UP, GridPoint(4, 14)),
            Triple(GridPoint(4, 15), Direction.DOWN, GridPoint(4, 1)),
        )) {
            assertEquals("$head $direction", 1.75f, mouthGap(board, head, direction, .25f, fruit), 0f)
            assertEquals(NO_FRUIT, mouthGap(board, head, direction.opposite(), 0f, fruit), 0f)
        }
        assertEquals(NO_FRUIT, mouthGap(board, GridPoint(4, 8), Direction.RIGHT, 0f, GridPoint(8, 8)), 0f)
        assertEquals(0f, mouthWanted(2.3f), 0f)
        assertEquals(1f, mouthWanted(1.6f), .001f)
        assertEquals(1f, mouthWanted(.2f), 0f)
    }

    @Test fun theMouthClosesSmoothlyWhenTheSnakeTurnsAway() {
        val motion = BoardMotion(board)
        val round = Round(straight(5, 8))
        val fruit = listOf(RenderApple(GridPoint(7, 8)))
        motion.update(round.pose(), fruit, 0f)
        motion.update(round.pose(), fruit, .5f)
        val open = motion.mouth
        assertTrue("$open", open > .8f)
        motion.update(round.pose(Direction.UP), fruit, .52f)
        assertTrue("Not shut at once: ${motion.mouth}", motion.mouth in .2f..open)
        motion.update(round.pose(Direction.UP), fruit, .99f)
        assertTrue("${motion.mouth}", motion.mouth < .1f)
    }

    @Test fun aCritterAheadOpensTheMouthAcrossTheEdgeAndOneBesideDoesNot() {
        val round = Round(straight(11, 8))
        val motion = BoardMotion(board)
        motion.update(round.pose(), emptyList(), 0f, ambient = critterAt(GridPoint(11, 7)))
        assertEquals(0f, motion.mouth, 0f)
        motion.update(round.pose(cricketId = 1), emptyList(), .4f, ambient = critterAt(GridPoint(0, 8)))
        assertEquals(1f, motion.mouth, 0f)
        assertEquals(0, motion.swallowedCritter)
        assertEquals(.6f, motion.swallowGap, .0001f)
    }

    @Test fun theMouthClosesSmoothlyWhenACritterHopsAway() {
        val pose = Round(straight(5, 8)).pose()
        val motion = BoardMotion(board)
        val source = GridPoint(7, 8)
        val target = GridPoint(7, 7)
        val takeoff = ClassicAmbientBoard(listOf(ClassicCricketHop(Cricket(1, source, target))))
        val landing = ClassicAmbientBoard(listOf(ClassicCricketHop(Cricket(1, source, target, hopStep = 1))))
        motion.update(pose, emptyList(), 0f, ambient = takeoff)
        motion.update(pose, emptyList(), .95f, ambient = takeoff)
        assertEquals(-1, motion.swallowedCritter)
        assertEquals(-1f, motion.bump(0), 0f)
        val open = motion.mouth
        assertTrue(open > .8f)
        val round = Round(straight(5, 8))
        round.move()
        motion.update(round.pose(), emptyList(), 0f, ambient = landing)
        assertTrue(motion.mouth in .2f..<open)
        assertEquals(-1, motion.swallowedCritter)
        motion.update(round.pose(), emptyList(), .95f, ambient = landing)
        assertEquals(0f, motion.mouth, .001f)
        assertEquals(-1, motion.swallowedCritter)
        round.move()
        motion.update(round.pose(), emptyList(), 0f, ambient = critterAt(target))
        assertEquals(-1f, motion.bump(0), 0f)
    }

    @Test fun aTurnAwayNeverPullsInTheCritterOrRecordsACatch() {
        val round = Round(straight(5, 8))
        val motion = BoardMotion(board)
        val ambient = critterAt(GridPoint(7, 8))
        motion.update(round.pose(), emptyList(), 0f, ambient = ambient)
        motion.update(round.pose(), emptyList(), .95f, ambient = ambient)
        assertTrue(motion.mouth > .8f)
        assertEquals(-1, motion.swallowedCritter)
        round.move()
        motion.update(round.pose(Direction.UP), emptyList(), .95f, ambient = ambient)
        assertEquals(-1, motion.swallowedCritter)
        round.move(Direction.UP)
        motion.update(round.pose(), emptyList(), 0f, ambient = ambient)
        assertEquals(-1f, motion.bump(0), 0f)
    }

    @Test fun landingCritterHasTheSameSwallowAndBumpTimingAsFruit() {
        val round = Round(straight(11, 8))
        val cell = GridPoint(0, 8)
        val fruit = BoardMotion(board)
        val critter = BoardMotion(board)
        val landing = ClassicAmbientBoard(listOf(ClassicCricketHop(
            Cricket(1, GridPoint(0, 7), cell, hopStep = 1))))
        for (phase in listOf(0f, .3f, .6f, .95f)) {
            fruit.update(round.pose(), listOf(RenderApple(cell)), phase)
            critter.update(round.pose(cricketId = 1), emptyList(), phase, ambient = landing)
            assertEquals(fruit.swallowed, critter.swallowedCritter)
            assertEquals(fruit.swallowGap, critter.swallowGap, 0f)
            assertEquals(fruit.bump(0), critter.bump(0), 0f)
        }
        round.move(grows = true)
        for (phase in listOf(0f, .4f, .9f)) {
            fruit.update(round.pose(), emptyList(), phase)
            critter.update(round.pose(), emptyList(), phase)
            assertEquals(fruit.bump(0), critter.bump(0), 0f)
        }
        assertTrue(critter.bump(0) > 0f)
        assertTrue(critter.critterBump(0))
        assertFalse(fruit.critterBump(0))
    }

    private fun critterAt(cell: GridPoint) =
        ClassicAmbientBoard(listOf(ClassicCricketHop(Cricket(1, cell, hopStep = 2))))

    @Test fun aFruitThereAtTheStartLiesStillAndANewOneFalls() {
        val motion = BoardMotion(board)
        val round = Round(straight(5, 8))
        val first = listOf(RenderApple(GridPoint(7, 8)))
        motion.update(round.pose(), first, 0f)
        val fall = FruitFall()
        assertEquals(0f, fall.at(motion.fruitAge(0)).up, 0f)
        assertEquals(1f, motion.fruitWeightAt(0), 0f)
        assertEquals("Still two cells away", -1, motion.swallowed)
        round.move()
        motion.update(round.pose(), first, .5f)
        assertEquals("Pulled into the mouth", 0, motion.swallowed)
        assertEquals(-1f, motion.bump(0), 0f)

        // The move that eats it, with the next apple somewhere else.
        round.move()
        val next = listOf(RenderApple(GridPoint(2, 2)))
        motion.update(round.pose(), next, 0f)
        assertEquals(0f, motion.fruitAge(0), 0f)
        assertEquals(1.5f, fall.at(motion.fruitAge(0)).up, 0f)
        assertEquals(0f, motion.fruitWeightAt(0), 0f)
        assertEquals(0f, motion.bump(0), 0f)
        motion.update(round.pose(), next, .5f)
        assertTrue("The bump travels: ${motion.bump(0)}", motion.bump(0) > .5f)
        round.move()
        motion.update(round.pose(), next, 0f)
        assertEquals(.24f * 7 - .1f, motion.bump(0), .001f)
        repeat(3) { round.move(); motion.update(round.pose(), next, 0f) }
        assertEquals("Landed and pressing the grass", 0f, fall.at(motion.fruitAge(0)).up, 0f)
        assertTrue(motion.pressed(2, 2) > .9f)
    }

    /** Math Fruits' last wrong bite takes one answer away and places no new ones. */
    @Test fun theFruitsLeftAfterTheLastBiteDoNotFallAgain() {
        val motion = BoardMotion(board)
        val round = Round(straight(5, 8))
        val eaten = RenderApple(GridPoint(6, 8))
        val left = RenderApple(GridPoint(2, 2), Fruit.ORANGE)
        motion.update(round.pose(), listOf(eaten, left), 0f)
        round.move()
        motion.update(round.pose(), listOf(left), 0f)
        assertEquals(0f, FruitFall().at(motion.fruitAge(0)).up, 0f)
        assertEquals(1f, motion.fruitWeightAt(0), 0f)
    }

    @Test fun theGoldCoinFallsPressesTheGrassAndIsSwallowedLikeAFruit() {
        val motion = BoardMotion(board)
        val round = Round(straight(5, 8))
        val fruit = listOf(RenderApple(GridPoint(2, 2)))
        motion.update(round.pose(), fruit, 0f)
        assertEquals(-1, motion.coinIndex)
        val without = motion.version
        round.move()
        motion.update(round.pose(), fruit, 0f, GridPoint(7, 8))
        assertEquals(1, motion.coinIndex)
        assertEquals("It drops in", 1.5f, FruitFall().at(motion.fruitAge(1)).up, 0f)
        repeat(3) { motion.update(round.pose(null), fruit, 0f, GridPoint(7, 8)) }
        assertTrue(motion.version > without)
        val there = motion.version
        motion.update(round.pose(null), fruit, .5f, GridPoint(7, 8))
        assertEquals("The layer is not drawn again while nothing changes", there, motion.version)
        assertEquals("Pulled into the mouth", 1, motion.swallowed)
        // The move that eats it brings a round that has no coin any more.
        round.move()
        motion.update(round.pose(), fruit, 0f, null)
        assertEquals(-1, motion.coinIndex)
        assertEquals("A bump goes down the body", 0f, motion.bump(0), 0f)
        assertEquals("The fruit that was not eaten stays put", 0f, FruitFall().at(motion.fruitAge(0)).up, 0f)
    }

    @Test fun aNewAppleDoesNotDropTheCoinAgainAndATakenCoinDoesNotDropTheFruits() {
        val motion = BoardMotion(board)
        val round = Round(straight(5, 8))
        val coin = GridPoint(2, 2)
        motion.update(round.pose(), listOf(RenderApple(GridPoint(6, 8))), 0f, coin)
        round.move()
        motion.update(round.pose(), listOf(RenderApple(GridPoint(9, 9))), 0f, coin)
        assertEquals(1.5f, FruitFall().at(motion.fruitAge(0)).up, 0f)
        assertEquals(0f, FruitFall().at(motion.fruitAge(1)).up, 0f)

        val other = BoardMotion(board)
        val next = Round(straight(5, 8))
        val fruits = listOf(RenderApple(GridPoint(2, 2)), RenderApple(GridPoint(3, 3), Fruit.ORANGE))
        other.update(next.pose(), fruits, 0f, GridPoint(6, 8))
        next.move()
        other.update(next.pose(), fruits, 0f, null)
        assertEquals(0f, FruitFall().at(other.fruitAge(0)).up, 0f)
        assertEquals(0f, FruitFall().at(other.fruitAge(1)).up, 0f)
    }

    @Test fun theCoinRingShowsTheTimeLeft() {
        val coin = RenderCoin(GridPoint(1, 1), millisLeft = 8_000, tickMillis = 240)
        assertEquals(1f, coin.ringAt(0f), 0f)
        assertEquals(.985f, coin.ringAt(.5f), .001f)
        assertEquals(.5f, coin.copy(millisLeft = 4_120).ringAt(.5f), .001f)
        assertEquals(0f, coin.copy(millisLeft = 100).ringAt(1f), 0f)
    }

    @Test fun withAnimationsRemovedNothingFallsAndNoBumpTravels() {
        val motion = BoardMotion(board).apply { animate = false }
        val round = Round(straight(5, 8))
        motion.update(round.pose(), listOf(RenderApple(GridPoint(6, 8))), 0f)
        round.move()
        motion.update(round.pose(), listOf(RenderApple(GridPoint(2, 2))), 0f)
        val fall = FruitFall().at(motion.fruitAge(0))
        assertEquals(0f, fall.up, 0f)
        assertEquals(1f, fall.wide, 0f)
        assertEquals(1f, fall.tall, 0f)
        assertEquals(1f, motion.fruitWeightAt(0), 0f)
        assertEquals(-1f, motion.bump(0), 0f)
        // The trail still appears.
        assertTrue(motion.pressed(3, 8) > .9f)
    }

    /**
     * A move presses again only what changed. Over many random moves it must leave every blade as pressing
     * the whole body does: turns, edges, growth, a body across itself, long packed snakes and jumps.
     */
    @Test fun pressingOnlyWhatChangedMatchesPressingTheWholeBody() {
        var moves = 0
        for (board in listOf(BoardSize(12, 16), BoardSize(20, 16))) for (seed in 0 until 40) {
            val random = Random(seed)
            val cells = board.columns * board.rows
            // Every other round starts long and keeps to rows, so that the board stays packed.
            val packed = seed % 2 == 0
            val length = if (packed) cells / 3 + random.nextInt(cells / 2) else 3 + random.nextInt(20)
            val start = rows(board, length)
            val round = Round(start, Direction.entries.single { board.neighbor(start[1], it) == start[0] },
                board = board)
            val changes = BoardMotion(board)
            val whole = BoardMotion(board).apply { pressOnlyChanges = false }
            fun cell() = GridPoint(random.nextInt(board.columns), random.nextInt(board.rows))
            var fruits = List(3) { RenderApple(cell()) }
            /** Where on the packed course the head is, counted from the tail. */
            var along = length - 1
            fun next(): Direction {
                val turns = Direction.entries.filter { it != round.heading.opposite() }
                if (packed && random.nextInt(8) > 0) {
                    return if (along % board.columns == board.columns - 1) Direction.DOWN else Direction.RIGHT
                }
                return if (random.nextInt(3) == 0) turns[random.nextInt(turns.size)] else round.heading
            }
            fun show(planned: Direction, fraction: Float) {
                for (motion in listOf(changes, whole)) motion.update(round.pose(planned), fruits, fraction)
                assertSameGrass(whole, changes, "board $board, seed $seed, move $moves, at $fraction")
            }
            repeat(60) {
                var planned = next()
                show(planned, 0f)
                // A turn asked for in the middle of a move.
                if (random.nextInt(5) == 0) planned = next()
                show(planned, random.nextFloat())
                // Now and then frames are lost and several moves go by.
                repeat(if (random.nextInt(12) == 0) 2 + random.nextInt(3) else 1) {
                    val head = board.neighbor(round.head, planned)
                    val eats = fruits.any { fruit -> fruit.cell == head }
                    round.move(planned, grows = eats || random.nextInt(10) == 0)
                    along++
                    if (eats) fruits = List(if (random.nextInt(6) == 0) 2 else 3) { RenderApple(cell()) }
                    moves++
                    planned = next()
                }
            }
        }
        assertTrue("$moves", moves > 4_000)
    }

    /** A packed start, head first: right all but one column and down, over and over. */
    private fun rows(board: BoardSize, length: Int) = (0 until length).map {
        val index = length - 1 - it
        val row = index / board.columns
        val start = (board.columns - row % board.columns) % board.columns
        GridPoint((start + index % board.columns) % board.columns, row % board.rows)
    }

    private fun assertSameGrass(expected: BoardMotion, actual: BoardMotion, where: String) {
        val a = expected.grass
        val b = actual.grass
        for (i in 0 until a.size) {
            val pressure = a.pressure(i, expected.time)
            val x = a.pushX
            val y = a.pushY
            assertEquals("Pressure of blade $i, $where", pressure, b.pressure(i, actual.time), 0f)
            if (pressure > 0f) {
                assertEquals("Push of blade $i, $where", x, b.pushX, 0f)
                assertEquals("Push of blade $i, $where", y, b.pushY, 0f)
            }
            assertEquals("Blade $i hidden, $where", a.hidden(i), b.hidden(i))
            assertEquals("Blade $i in front, $where", a.inFront(i), b.inFront(i))
        }
        for (cell in 0 until a.size / BLADES_PER_CELL) {
            assertEquals("Cell $cell live, $where", a.live(cell, expected.time), b.live(cell, actual.time))
        }
    }

    @Test fun theFallLandsAndSettles() {
        val fall = FruitFall()
        assertEquals(1.5f, fall.at(0f).up, 0f)
        assertTrue(fall.at(.2f).up in .1f..1.5f)
        assertEquals(0f, fall.at(.3f).up, 0f)
        assertTrue("Squashed", fall.at(.33f).wide > 1.05f && fall.at(.33f).tall < .95f)
        assertEquals(1f, fall.at(.62f).wide, 0f)
        assertFalse(fall.at(5f).up > 0f)
    }
}
