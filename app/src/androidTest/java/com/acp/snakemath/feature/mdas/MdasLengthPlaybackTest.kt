package com.acp.snakemath.feature.mdas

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
import com.acp.snakemath.core.game.AnswerPlacer
import com.acp.snakemath.core.game.MdasEngine
import com.acp.snakemath.core.model.BoardSize
import com.acp.snakemath.core.model.Direction
import com.acp.snakemath.core.model.GridPoint
import com.acp.snakemath.core.model.MdasConfig
import com.acp.snakemath.core.model.MdasDifficulty
import com.acp.snakemath.core.model.MdasStatus
import com.acp.snakemath.core.model.RoundState
import com.acp.snakemath.core.ui.drawing.ClassicMeshWork
import com.acp.snakemath.core.ui.drawing.LocalClassicMeshObserver
import com.acp.snakemath.core.ui.drawing.WithClassicRendererExperiment
import com.acp.snakemath.core.ui.drawing.crossingCourse
import com.acp.snakemath.core.ui.drawing.crossingSnake
import com.acp.snakemath.core.ui.theme.SnakeMathTheme
import com.acp.snakemath.feature.classic.directionBetween
import com.acp.snakemath.feature.game.GamePhase
import com.acp.snakemath.feature.game.GameUiState
import com.acp.snakemath.feature.game.GameViewModel
import com.acp.snakemath.feature.game.MdasRules
import com.acp.snakemath.feature.game.RoundRules
import com.acp.snakemath.testutil.FrameFacts
import com.acp.snakemath.testutil.rendererIntent
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.random.Random
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * Opt-in: a Hard MDAS round that starts with a self-crossing snake of a chosen length and follows a fixed
 * course, so that the host can sample display statistics while it plays
 * (docs/verification/T-024/measure.sh with FIXTURE set). It eats whatever apple lies on the course.
 *
 * Arguments and log lines are those of ClassicLengthPlaybackTest: smLengthCells; smLengthMode reference |
 * mesh_bounded | canvas_mesh | default; smLengthCourse interior | wrap; smLengthSeconds (35);
 * smLengthCopies=true counts translated copies on every frame, which is not for timed runs.
 */
class MdasLengthPlaybackTest {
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
        val rendererIntent = rendererIntent(mode)

        // Frames are observed only when this is set: after the timed play, or with smLengthCopies.
        val observed = FrameFacts()
        var observer by mutableStateOf<((ClassicMeshWork) -> Unit)?>(if (countAllFrames) observed::add else null)

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            lateinit var owner: GameViewModel
            val playStarted = CountDownLatch(1)
            var startedAt = 0L
            var startHead = 0L
            var wrapsX = 0
            var wrapsY = 0
            var violation: String? = null
            scenario.onActivity { activity ->
                val tablet = activity.resources.configuration.smallestScreenWidthDp >= 600
                val config = if (tablet) MdasConfig.tablet(MdasDifficulty.HARD)
                    else MdasConfig.phone(MdasDifficulty.HARD)
                val board = config.board
                require(cells in 3..board.columns * board.rows) { "smLengthCells is out of range" }
                val path = crossingCourse(course, board)
                val snake = crossingSnake(course, board, cells)
                check(snake.zipWithNext().all { (cell, behind) -> isStep(board, behind, cell) }) {
                    "Starting body has an illegal step"
                }
                // The counts T-027 lists for its courses on the phone board.
                if (!tablet) REPEATED_CELLS[course to cells]?.let { expected ->
                    val repeated = cells - snake.toSet().size
                    check(repeated in expected) { "$course $cells repeats $repeated cells, expected $expected" }
                }
                val math = Random(MATH_SEED)
                val places = Random(CELL_SEED)
                val rules = MdasRules(config, { math.nextInt(it) }, { places.nextInt(it) })
                // ClassicConfig rejects a body that crosses itself, so a normal round is changed afterwards.
                val ordinary = MdasEngine.create(config, { math.nextInt(it) }, { places.nextInt(it) })
                val heading = directionBetween(board, snake[1], snake[0])
                val start = ordinary.copy(snake = snake, direction = heading,
                    answers = AnswerPlacer.place(board, snake, path(cells), ordinary.question.options,
                        { places.nextInt(it) }))
                owner = GameViewModel(object : RoundRules by rules {
                    override fun create(): RoundState = start
                }, SystemClock::elapsedRealtime)
                activity.viewModelStore.put("mdas-length", owner)
                activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                activity.setContent {
                    WithClassicRendererExperiment(rendererIntent) {
                        CompositionLocalProvider(LocalClassicMeshObserver provides observer) {
                            SnakeMathTheme { MdasGameRoute(owner, {}, { true }) }
                        }
                    }
                    LaunchedEffect(owner) {
                        var lastHead = snake.first()
                        var lastOrdinal = 0L
                        owner.uiState.collect { state ->
                            if (state.phase == GamePhase.READY && state.foregroundEligible) {
                                owner.turn(directionBetween(board, snake[0], path(cells)), state.sessionId)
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
                            val head = state.mdas.snake.first()
                            if (ordinal != lastOrdinal) {
                                val wrappedX = abs(head.x - lastHead.x) > 1
                                val wrappedY = abs(head.y - lastHead.y) > 1
                                if (ordinal != lastOrdinal + 1 || !isStep(board, lastHead, head) ||
                                    head != path(cells - 1 + moves)
                                ) violation = violation ?: "Illegal step at move $moves: $lastHead to $head"
                                // measure.sh counts these inside its sample window; uptime is the same clock.
                                if (wrappedX) wrapsX++
                                if (wrappedY) wrapsY++
                                if (wrappedX) Log.i(TAG, "wrap x atMs=${SystemClock.elapsedRealtime()}")
                                if (wrappedY) Log.i(TAG, "wrap y atMs=${SystemClock.elapsedRealtime()}")
                                lastHead = head
                                lastOrdinal = ordinal
                            }
                            val destination = cells + moves
                            owner.turn(directionBetween(board, path(destination), path(destination + 1)),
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
                owner.pause(owner.uiState.value.sessionId)
                renderer = observed.summary()
            }
            Log.i(TAG, "renderer mode=$mode $renderer")
            Log.i(TAG, JSONObject().put("cells", cells).put("finalCells", finalState.mdas.snake.size)
                .put("score", finalState.mdas.score).put("lives", finalState.mdas.lives)
                .put("questions", finalState.mdas.questionNumber)
                .put("mode", mode).put("course", course).put("elapsedMs", endedAt - startedAt)
                .put("moves", finalState.history.headOrdinal - startHead)
                .put("wrapsX", finalWrapsX).put("wrapsY", finalWrapsY).toString())
            assertNull(violation)
            assertEquals("Round stopped before the end", GamePhase.RUNNING, finalState.phase)
            assertEquals(MdasStatus.RUNNING, finalState.mdas.status)
            assertTrue(finalState.mdas.snake.size >= cells)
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

    private fun isStep(board: BoardSize, from: GridPoint, to: GridPoint) =
        Direction.entries.any { board.neighbor(from, it) == to }

    private companion object {
        const val TAG = "SM.length"
        const val MATH_SEED = 9
        const val CELL_SEED = 10

        /** Cells of the starting body that lie on an earlier one, by course and length. */
        val REPEATED_CELLS = mapOf(
            ("interior" to 32) to 0..7, ("interior" to 64) to 16..23, ("interior" to 96) to 48..48,
            ("wrap" to 32) to 1..2, ("wrap" to 64) to 14..15, ("wrap" to 96) to 26..28,
        )
    }
}
