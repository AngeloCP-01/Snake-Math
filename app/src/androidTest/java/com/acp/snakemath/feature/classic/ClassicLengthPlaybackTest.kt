package com.acp.snakemath.feature.classic

import android.os.SystemClock
import android.util.Log
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.acp.snakemath.app.MainActivity
import com.acp.snakemath.core.model.BoardSize
import com.acp.snakemath.core.model.ClassicConfig
import com.acp.snakemath.core.model.ClassicState
import com.acp.snakemath.core.model.ClassicStatus
import com.acp.snakemath.core.model.CoinField
import com.acp.snakemath.core.model.Cricket
import com.acp.snakemath.core.model.CricketFacing
import com.acp.snakemath.core.model.CricketGroup
import com.acp.snakemath.core.model.Direction
import com.acp.snakemath.core.model.GameSettings
import com.acp.snakemath.core.model.GoldCoin
import com.acp.snakemath.core.model.GridPoint
import com.acp.snakemath.core.model.RoundState
import com.acp.snakemath.core.model.BoardTheme
import com.acp.snakemath.core.model.ShopItem
import com.acp.snakemath.core.model.SnakeSkin
import com.acp.snakemath.core.ui.drawing.ClassicMeshWork
import com.acp.snakemath.core.ui.drawing.LocalClassicMeshObserver
import com.acp.snakemath.core.ui.drawing.SkinHeads
import com.acp.snakemath.core.ui.drawing.WithClassicRendererExperiment
import com.acp.snakemath.core.ui.theme.SnakeMathTheme
import com.acp.snakemath.data.repository.CoinsState
import com.acp.snakemath.feature.game.DeviceMusic
import com.acp.snakemath.feature.game.DeviceSounds
import com.acp.snakemath.feature.game.RoundFeedbackViewModel
import com.acp.snakemath.feature.game.SoundsViewModel
import com.acp.snakemath.testutil.FakeCoinRepository
import com.acp.snakemath.testutil.FakeSettingsRepository
import com.acp.snakemath.testutil.FakeVibration
import com.acp.snakemath.feature.game.ClassicGameRoute
import com.acp.snakemath.feature.game.ClassicRules
import com.acp.snakemath.feature.game.GamePhase
import com.acp.snakemath.feature.game.GameUiState
import com.acp.snakemath.feature.game.GameViewModel
import com.acp.snakemath.feature.game.RoundRules
import com.acp.snakemath.testutil.FrameFacts
import com.acp.snakemath.testutil.PaceRecorder
import com.acp.snakemath.testutil.rendererIntent
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs
import kotlin.random.Random
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * Opt-in: Classic with grass at a chosen starting length and safe steering, so that the host can
 * sample display statistics while it plays (docs/verification/T-024/measure.sh).
 *
 * Arguments: smLengthCells; smLengthMode reference | mesh_bounded | canvas_mesh | default;
 * smLengthCourse interior | wrap; smLengthSeconds (35); smLengthCopies=true counts translated
 * copies on every frame, which costs time and so is not for timed runs; smLengthAudio=true plays the
 * real effects and music with the round. Without it the round is silent. smLengthCoin=true leaves a gold coin
 * and its ring on the board for the whole play. smLengthSkin=leafy | berry | tiger | lolly | coral |
 * galaxy plays in that snake, from a wallet in memory, and smLengthBoard=grass | snow | desert | night |
 * candy | stone on that board. smLengthCritters=2 adds two moving critters outside the snake's path.
 */
class ClassicLengthPlaybackTest {
    @Test fun wrappedFixtureKeepsReplacementFoodOffBothCritterRoutes() {
        val board = ClassicConfig.phone().board
        val cells = 48
        val cellAt = courseCells("wrap", board, cells)
        val snake = List(cells) { cellAt(cells - 1 - it) }
        val config = ClassicConfig(board, snake, directionBetween(board, snake[1], snake[0]))
        val apples = Random(9)
        val rules = ClassicRules(config, { apples.nextInt(it) }).withCritters(2, cellAt, cells - 1)
        var state = rules.turn(rules.create(), directionBetween(board, snake[0], cellAt(cells))) as ClassicState
        var replacements = 0
        repeat(100) { move ->
            val head = cellAt(cells + move)
            val queued = rules.turn(state, directionBetween(board, head, cellAt(cells + move + 1)))
            val next = rules.tick(queued, (move + 1) * 240L) as ClassicState
            assertEquals(head, next.snake.first())
            val group = checkNotNull(next.cricketGroup)
            assertEquals(2, group.crickets.size)
            if (next.apple != state.apple) replacements++
            assertTrue(group.crickets.none { cricket -> cricket.reservedCells.any { it == next.apple } })
            state = next
        }
        assertTrue("The fixture needs at least one replacement apple", replacements > 0)
    }

    @Test fun playAtFixedLength() {
        val arguments = InstrumentationRegistry.getArguments()
        val requestedCells = arguments.getString("smLengthCells")
        assumeTrue("Opt-in length measurement, not a normal regression", requestedCells != null)
        val cells = requireNotNull(requestedCells).toInt()
        val mode = requireNotNull(arguments.getString("smLengthMode")) { "smLengthMode is required" }
        require(mode in listOf("reference", "mesh_bounded", "canvas_mesh", "default")) { "Unknown smLengthMode $mode" }
        val course = requireNotNull(arguments.getString("smLengthCourse")) { "smLengthCourse is required" }
        require(course in listOf("interior", "wrap")) { "Unknown smLengthCourse $course" }
        val seconds = arguments.getString("smLengthSeconds")?.toLong() ?: 35L
        val countAllFrames = arguments.getString("smLengthCopies") == "true"
        val audio = arguments.getString("smLengthAudio") == "true"
        val coin = arguments.getString("smLengthCoin") == "true"
        val critters = arguments.getString("smLengthCritters")?.toInt() ?: 0
        require(critters in 0..2) { "smLengthCritters must be between 0 and 2" }
        val skin = arguments.getString("smLengthSkin")?.let { id -> SnakeSkin.entries.single { it.id == id } }
        val theme = arguments.getString("smLengthBoard")?.let { id -> BoardTheme.entries.single { it.id == id } }
        // As a round would find it, made already.
        if (skin != null) SkinHeads.of(InstrumentationRegistry.getInstrumentation().targetContext.resources, skin)
        val used = listOfNotNull<ShopItem>(skin, theme)
        val wallet = if (used.isEmpty()) null else
            FakeCoinRepository(CoinsState.Ready(0, used.toSet(), used.associateBy { it.kind }))
        val rendererIntent = rendererIntent(mode)

        // Frames are observed only when this is set: after the timed play, or with smLengthCopies.
        val observed = FrameFacts()
        var observer by mutableStateOf<((ClassicMeshWork) -> Unit)?>(if (countAllFrames) observed::add else null)

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            lateinit var owner: GameViewModel
            lateinit var recorder: PaceRecorder
            val playStarted = CountDownLatch(1)
            var startedAt = 0L
            var startHead = 0L
            var wrapsX = 0
            var wrapsY = 0
            var violation: String? = null
            var music: DeviceMusic? = null
            val effects = AtomicInteger()
            scenario.onActivity { activity ->
                val board = if (activity.resources.configuration.smallestScreenWidthDp >= 600) {
                    ClassicConfig.tablet().board
                } else ClassicConfig.phone().board
                val cellAt = courseCells(course, board, cells)
                // The interior course is one closed walk of the board, so a longer body still has room ahead.
                val longest = board.columns * board.rows * (if (course == "interior") 3 else 2) / 4
                require(cells in 3..longest) { "smLengthCells is out of range" }
                val snake = List(cells) { cellAt(cells - 1 - it) }
                check(snake.toSet().size == cells) { "Starting body overlaps itself" }
                check(snake.zipWithNext().all { (cell, behind) -> isStep(board, behind, cell) }) {
                    "Starting body has an illegal step"
                }
                val config = ClassicConfig(board, snake, directionBetween(board, snake[1], snake[0]))
                val apples = Random(9)
                // A roll of 99 never opens a cricket window; the fixed seed always draws the same grass.
                val rules = ClassicRules(config, { apples.nextInt(it) },
                    enableCrickets = true, chooseCricket = { 99 }, chooseHop = { 0 })
                // The head would first reach this cell after the play has ended.
                val withCoin = if (coin) rules.withCoin(cellAt(COIN_AT)) else rules
                val playback = if (critters == 0) withCoin else withCoin.withCritters(critters, cellAt, cells - 1)
                recorder = PaceRecorder(playback)
                owner = GameViewModel(recorder, recorder::now, coins = wallet)
                recorder.owner = owner
                activity.viewModelStore.put("classic-length", owner)
                if (audio) {
                    // As the navigation host builds them, with real devices. The saved file is not read.
                    val settings = FakeSettingsRepository(GameSettings(sound = true, music = true))
                    val sounds = SoundsViewModel(settings, DeviceSounds(activity))
                    sounds.load()
                    activity.viewModelStore.put("classic-length-sounds", sounds)
                    activity.viewModelStore.put("classic-length-feedback", RoundFeedbackViewModel(owner.uiState,
                        settings, { effects.incrementAndGet(); sounds.play(it) }, FakeVibration(available = false),
                        { DeviceMusic(activity).also { music = it } }))
                }
                activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                activity.setContent {
                    WithClassicRendererExperiment(rendererIntent) {
                        CompositionLocalProvider(LocalClassicMeshObserver provides observer) {
                            SnakeMathTheme { ClassicGameRoute(owner, {}, { true }) }
                        }
                    }
                    LaunchedEffect(owner) {
                        var lastHead = snake.first()
                        var lastOrdinal = 0L
                        owner.uiState.collect { state ->
                            if (state.phase == GamePhase.READY && state.foregroundEligible) {
                                owner.turn(directionBetween(board, snake[0], cellAt(cells)), state.sessionId)
                            }
                            if (state.phase != GamePhase.RUNNING) return@collect
                            val ordinal = state.history.headOrdinal
                            if (playStarted.count > 0) {
                                startedAt = checkNotNull(state.interval.startedAtMillis)
                                startHead = ordinal
                                lastOrdinal = ordinal
                                Log.i(TAG, "start cells=$cells mode=$mode course=$course")
                                playStarted.countDown()
                            }
                            val moves = (ordinal - startHead).toInt()
                            val head = state.classic.snake.first()
                            if (ordinal != lastOrdinal) {
                                val wrappedX = abs(head.x - lastHead.x) > 1
                                val wrappedY = abs(head.y - lastHead.y) > 1
                                if (ordinal != lastOrdinal + 1 || !isStep(board, lastHead, head) ||
                                    head != cellAt(cells - 1 + moves)
                                ) violation = violation ?: "Illegal step at move $moves: $lastHead to $head"
                                if (state.classic.snake.toSet().size != state.classic.snake.size) {
                                    violation = violation ?: "Body overlaps itself at move $moves"
                                }
                                // measure.sh counts these inside its sample window; uptime is the same clock.
                                if (wrappedX) wrapsX++
                                if (wrappedY) wrapsY++
                                if (wrappedX) Log.i(TAG, "wrap x atMs=${SystemClock.elapsedRealtime()}")
                                if (wrappedY) Log.i(TAG, "wrap y atMs=${SystemClock.elapsedRealtime()}")
                                lastHead = head
                                lastOrdinal = ordinal
                            }
                            val destination = cells + moves
                            owner.turn(directionBetween(board, cellAt(destination), cellAt(destination + 1)),
                                state.sessionId)
                        }
                    }
                }
            }
            assertTrue("Route did not start foreground playback", playStarted.await(30, TimeUnit.SECONDS))
            Thread.sleep(seconds * 1_000)
            // Continuous drawing can starve onActivity's idle wait, so work directly on Main.
            val instrumentation = InstrumentationRegistry.getInstrumentation()
            lateinit var finalState: GameUiState
            var endedAt = 0L
            var finalWrapsX = 0
            var finalWrapsY = 0
            var musicPlaying = false
            instrumentation.runOnMainSync {
                finalState = owner.uiState.value
                endedAt = SystemClock.elapsedRealtime()
                finalWrapsX = wrapsX
                finalWrapsY = wrapsY
            }
            // The timed figures are fixed above, so watching a second of frames cannot change them.
            if (!countAllFrames) instrumentation.runOnMainSync { observer = observed::add }
            Thread.sleep(1_000)
            // A slow renderer can need longer than that for its first watched frame.
            var watched = false
            var attempts = 0
            while (!watched && attempts++ < 100) {
                instrumentation.runOnMainSync { watched = observed.any() }
                if (!watched) Thread.sleep(100)
            }
            var renderer = "effective=unobserved"
            instrumentation.runOnMainSync {
                // Read before the pause, which stops the music.
                if (audio) {
                    musicPlaying = music?.playing == true
                    Log.i(TAG, "audio music=$musicPlaying effects=${effects.get()}")
                }
                owner.pause(owner.uiState.value.sessionId)
                renderer = observed.summary()
                recorder.log(TAG, endedAt)
            }
            Log.i(TAG, "renderer mode=$mode $renderer")
            if (skin != null) assertEquals(skin, finalState.skin)
            if (theme != null) assertEquals(theme, finalState.boardTheme)
            Log.i(TAG, JSONObject().put("cells", cells).put("finalCells", finalState.classic.snake.size)
                .put("mode", mode).put("course", course).put("elapsedMs", endedAt - startedAt)
                .put("moves", finalState.history.headOrdinal - startHead)
                .put("wrapsX", finalWrapsX).put("wrapsY", finalWrapsY)
                .apply { if (critters > 0) put("critters", finalState.classic.cricketGroup?.crickets?.size) }
                .toString())
            assertNull(violation)
            if (audio) assertTrue("The music was not playing", musicPlaying)
            if (coin) assertTrue("The coin left the board", finalState.round.goldCoin != null)
            if (critters > 0) assertEquals(critters, finalState.classic.cricketGroup?.crickets?.size)
            assertEquals("Round stopped before the end", GamePhase.RUNNING, finalState.phase)
            assertEquals(ClassicStatus.RUNNING, finalState.classic.status)
            assertTrue(finalState.classic.snake.size >= cells)
            val expected = when (mode) {
                "mesh_bounded" -> "effective=canvas_mesh scene=C culled=none"
                // What a launch without renderer extras must select on API 29 and newer (DD-039).
                "default" -> "effective=canvas_mesh scene=null culled=all"
                else -> "effective=$mode scene=null culled=none"
            }
            assertTrue("Wrong renderer: $renderer", renderer.startsWith("$expected "))
            if (course == "wrap") {
                assertTrue("No crossing of a side edge", finalWrapsX > 0)
                assertTrue("No crossing of the top or bottom edge", finalWrapsY > 0)
            } else assertEquals("The interior course crossed an edge", 0, finalWrapsX + finalWrapsY)
        }
    }

    /** The same round with one gold coin on [cell] that never runs out, and no other check. */
    private fun RoundRules.withCoin(cell: GridPoint): RoundRules = object : RoundRules by this {
        override fun create(): RoundState = (this@withCoin.create() as ClassicState).copy(
            coinField = CoinField(GoldCoin(cell, Long.MAX_VALUE / 2), nextCheckMillis = Long.MAX_VALUE))
    }

    /** Scripted routes keep the snake and scoring the same on either renderer revision. */
    private fun RoundRules.withCritters(count: Int, cellAt: (Int) -> GridPoint, firstHead: Int): RoundRules =
        object : RoundRules by this {
            private var head = firstHead

            override fun create(): ClassicState {
                head = firstHead
                val start = this@withCritters.create() as ClassicState
                return start.withGroup(routes(start, emptyList()))
            }

            override fun tick(round: RoundState, activeMillis: Long): ClassicState {
                val before = round as ClassicState
                val move = checkNotNull(before.plannedMove)
                val previous = checkNotNull(before.cricketGroup).crickets
                check(move.cricketId == null && previous.none { move.destination in it.reservedCells })
                val next = this@withCritters.tick(before.copy(cricketGroup = null), activeMillis) as ClassicState
                if (next.status != ClassicStatus.RUNNING) return next
                head++
                val step = (previous.first().hopStep + 1) % 4
                val advanced = previous.map { cricket ->
                    cricket.copy(source = if (step == 2) cricket.target else cricket.source, hopStep = step)
                }
                val apple = next.apple
                val current = when {
                    step == 0 -> routes(next, advanced)
                    apple != null && apple != before.apple && advanced.any { apple in it.reservedCells } ->
                        routes(next, advanced, keepClear = true)
                    else -> advanced
                }
                check(current.none { cricket ->
                    cricket.reservedCells.any { it == next.apple || it in next.snake || it == next.plannedMove?.destination }
                })
                return next.withGroup(current)
            }

            private fun ClassicState.withGroup(actors: List<Cricket>) =
                copy(cricketGroup = CricketGroup(actors, nextCheckMillis = Long.MAX_VALUE))

            private fun routes(state: ClassicState, previous: List<Cricket>, keepClear: Boolean = false): List<Cricket> {
                val board = state.config.board
                val taken = state.snake.toMutableSet()
                val apple = state.apple
                apple?.let(taken::add)
                state.goldCoin?.cell?.let(taken::add)
                // Leave time for this move, both rests and the next takeoff.
                for (ahead in 1..8) taken.add(cellAt(head + ahead))
                if (keepClear) previous.filter { apple == null || apple !in it.reservedCells }.forEach {
                    taken.addAll(it.reservedCells)
                }
                val held = previous.map { it.source }.toMutableSet()
                return List(count) { i ->
                    val old = previous.getOrNull(i)
                    if (old != null) {
                        if (keepClear && (apple == null || apple !in old.reservedCells)) return@List old
                        held.remove(old.source)
                    }
                    val step = old?.hopStep ?: 0
                    val cells = sequence {
                        if (old != null) yield(old.source)
                        for (y in board.rows - 1 downTo 0) for (x in 0 until board.columns) yield(GridPoint(x, y))
                    }
                    val (source, target) = cells.firstNotNullOf { source ->
                        if (source in taken || source in held) return@firstNotNullOf null
                        val target = if (step >= 2) source else Direction.entries.firstNotNullOfOrNull { direction ->
                            val cell = GridPoint(source.x + direction.dx, source.y + direction.dy)
                            cell.takeIf { board.contains(it) && it !in taken && it !in held }
                        }
                        target?.let { source to it }
                    }
                    taken.add(source)
                    taken.add(target)
                    val facing = when {
                        target.x < source.x -> CricketFacing.LEFT
                        target.x > source.x -> CricketFacing.RIGHT
                        else -> old?.facing ?: CricketFacing.RIGHT
                    }
                    Cricket(i.toLong(), source, target, step, facing)
                }
            }
        }

    /**
     * Head path by index, the starting body being indices 0 until cells. "interior" repeats the safe
     * cycle. "wrap" moves right columns-1 times and then down, over and over.
     */
    private fun courseCells(course: String, board: BoardSize, cells: Int): (Int) -> GridPoint {
        if (course == "interior") {
            // Up to 96 cells the walk is that of a 16 row board, the same cells as in earlier measurements;
            // it is just as safe on a taller board. A longer body walks the whole board.
            val cycle = classicCycle(if (cells <= 96) BoardSize(board.columns, 16) else board)
            return { cycle[it % cycle.size] }
        }
        // Start on the row that puts the first top/bottom crossing near move 45, inside the sample.
        val firstRow = board.rows - (cells + 40 + board.columns - 1) / board.columns % board.rows
        return { index ->
            val block = index / board.columns
            val startColumn = (board.columns - block % board.columns) % board.columns
            GridPoint((startColumn + index % board.columns) % board.columns, (firstRow + block) % board.rows)
        }
    }

    private fun isStep(board: BoardSize, from: GridPoint, to: GridPoint) =
        Direction.entries.any { board.neighbor(from, it) == to }

    private companion object {
        const val TAG = "SM.length"
        const val COIN_AT = 53
    }
}
