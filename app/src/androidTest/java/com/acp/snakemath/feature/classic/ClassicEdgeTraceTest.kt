package com.acp.snakemath.feature.classic

import android.os.Build
import android.os.SystemClock
import android.os.Trace
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.acp.snakemath.app.MainActivity
import com.acp.snakemath.core.model.BoardSize
import com.acp.snakemath.core.model.ClassicConfig
import com.acp.snakemath.core.model.Direction
import com.acp.snakemath.core.model.GridPoint
import com.acp.snakemath.core.ui.theme.SnakeMathTheme
import com.acp.snakemath.feature.game.ClassicGameRoute
import com.acp.snakemath.feature.game.GamePhase
import com.acp.snakemath.feature.game.GameUiState
import com.acp.snakemath.feature.game.GameViewModel
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test

/** Uses Android's real frame clock and the same foreground owner and renderer as ordinary play. */
class ClassicEdgeTraceTest {
    @Test fun productionEdgeTraceFixture() = runBlocking {
        val arguments = InstrumentationRegistry.getArguments()
        val caseName = arguments.getString("smEdgeCase")
        val runId = arguments.getString("smRunId")
        assumeTrue("Opt-in edge trace fixture", caseName != null || runId != null)
        requireNotNull(runId)
        require(runId.matches(Regex("[a-zA-Z0-9_-]{1,32}"))) { "Invalid smRunId" }
        val edgeCase = requireNotNull(EdgeCase.entries.find { it.argument == caseName }) { "Invalid smEdgeCase" }
        assumeTrue("Trace markers require API 29", Build.VERSION.SDK_INT >= 29)

        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val files = File(instrumentation.targetContext.filesDir, "t012").apply { mkdirs() }
        check(File(files, "$runId.claim").createNewFile()) { "Use a fresh smRunId" }
        val ready = CompletableDeferred<Unit>()
        val start = CompletableDeferred<Unit>()
        val finished = CompletableDeferred<Unit>()
        val replays = JSONArray()
        val result = JSONObject().put("runId", runId).put("case", edgeCase.argument)
            .put("tickMillis", 240).put("length", LENGTH).put("replays", replays)
        try {
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                scenario.onActivity { activity ->
                    check(activity.resources.configuration.smallestScreenWidthDp < 600) { "Use a phone host" }
                    activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    val rearY = edgeCase.startY + 8
                    val snake = (edgeCase.startY..rearY).map { GridPoint(6, it) } +
                        listOf(GridPoint(5, rearY), GridPoint(4, rearY))
                    val config = ClassicConfig(BOARD, snake, Direction.UP)
                    val appleIndex = (0 until APPLE.y * BOARD.columns + APPLE.x).count {
                        GridPoint(it % BOARD.columns, it / BOARD.columns) !in snake
                    }
                    val vm = GameViewModel(config, SystemClock::elapsedRealtime, { appleIndex })
                    activity.viewModelStore.put("classic-edge-trace", vm)
                    activity.setContent {
                        SnakeMathTheme {
                            ClassicGameRoute(vm, {}, { true })
                            LaunchedEffect(vm) {
                                try {
                                    vm.uiState.first { it.foregroundEligible && it.phase == GamePhase.READY }
                                    ready.complete(Unit)
                                    start.await()
                                    marker("SM.fixture.case", "run=$runId c=${edgeCase.argument}")
                                    delay(3_000)
                                    repeat(4) { index ->
                                        replay(vm, edgeCase, runId, index + 1, replays)
                                        // Leave resets and idle READY frames outside the target windows.
                                        if (index < 3) delay(1_650)
                                    }
                                    finished.complete(Unit)
                                } catch (failure: CancellationException) {
                                    throw failure
                                } catch (failure: Exception) {
                                    ready.completeExceptionally(failure)
                                    finished.completeExceptionally(failure)
                                }
                            }
                        }
                    }
                }

                withTimeout(15_000) { ready.await() }
                receipt(files, "$runId.ready.json", JSONObject().put("runId", runId)
                    .put("case", edgeCase.argument).put("pid", android.os.Process.myPid()))
                withTimeout(45_000) {
                    while (!File(files, "$runId.start").isFile) delay(50)
                }
                start.complete(Unit)
                withTimeout(35_000) { finished.await() }
            }
            result.put("status", "passed")
        } catch (failure: Throwable) {
            result.put("status", "failed").put("error", failure.toString())
            throw failure
        } finally {
            receipt(files, "$runId.result.json", result)
        }
        Unit
    }

    private suspend fun replay(vm: GameViewModel, edgeCase: EdgeCase, runId: String,
        number: Int, replays: JSONArray) {
        val initial = vm.uiState.value
        val session = initial.sessionId
        check(initial.phase == GamePhase.READY && initial.foregroundEligible)
        check(initial.classic.apple == APPLE && initial.classic.snake.size == LENGTH)
        assertEquals("Ready fixture head", GridPoint(6, edgeCase.startY), initial.classic.snake.first())
        val rearY = edgeCase.startY + 8
        assertEquals(
            "Ready fixture rear cells",
            listOf(GridPoint(6, rearY), GridPoint(5, rearY), GridPoint(4, rearY)),
            initial.classic.snake.takeLast(3),
        )
        val firstHead = initial.history.headOrdinal
        val replayKey = "run=$runId c=${edgeCase.argument} q=$number s=$session"
        marker("SM.fixture.setup", "$replayKey h=$firstHead")
        vm.turn(Direction.UP, session)
        check(vm.uiState.value.classic.plannedMove?.direction == Direction.UP)

        val first = afterMove(vm, session, firstHead + 1, GridPoint(6, edgeCase.startY - 1), Direction.UP)
        val secondHead = first.history.headOrdinal
        val leadIn = GridPoint(6, (edgeCase.startY + BOARD.rows - 2) % BOARD.rows)
        check(first.classic.plannedMove?.let { it.direction == Direction.UP && it.destination == leadIn } == true)
        if (edgeCase.startY == 1) marker("SM.fixture.crossing", "$replayKey h=$secondHead")
        if (edgeCase.direction == Direction.RIGHT) vm.turn(Direction.RIGHT, session)

        val second = afterMove(vm, session, firstHead + 2, leadIn, Direction.UP)
        val targetHead = second.history.headOrdinal
        check(second.classic.plannedMove?.let {
            it.direction == edgeCase.direction && it.destination == edgeCase.target
        } == true)
        marker("SM.fixture.target", "$replayKey h=$targetHead")
        afterMove(vm, session, firstHead + 3, edgeCase.target, edgeCase.direction)
        // Keep the foreground owner alive through traversal after the target commit.
        repeat(3) { withFrameNanos { } }
        check(vm.uiState.value.foregroundEligible)
        marker("SM.fixture.after", "$replayKey h=${targetHead + 1}")
        replays.put(JSONObject().put("replay", number).put("session", session).put("targetHead", targetHead)
            .put("x", edgeCase.target.x).put("y", edgeCase.target.y).put("direction", edgeCase.direction.name))
        if (number < 4) vm.restart(session)
        else vm.pause(session)
    }

    private suspend fun afterMove(vm: GameViewModel, session: Long, ordinal: Long,
        point: GridPoint, direction: Direction): GameUiState {
        val state = withTimeout(5_000) {
            vm.uiState.first {
                !it.foregroundEligible || it.sessionId != session || it.phase != GamePhase.RUNNING ||
                    it.history.headOrdinal >= ordinal
            }
        }
        check(state.sessionId == session && state.foregroundEligible && state.phase == GamePhase.RUNNING)
        check(state.history.headOrdinal == ordinal && state.classic.snake.first() == point &&
            state.classic.direction == direction) { "Unexpected commit for session $session at ordinal $ordinal" }
        check(state.classic.snake.size == LENGTH && state.classic.score == 0 && state.classic.apple == APPLE)
        return state
    }

    private fun receipt(directory: File, name: String, content: JSONObject) {
        val temporary = File(directory, "$name.tmp")
        temporary.writeText(content.toString())
        check(temporary.renameTo(File(directory, name))) { "Unable to publish $name" }
    }

    private fun marker(name: String, fields: String) {
        if (Build.VERSION.SDK_INT < 29 || !Trace.isEnabled()) return
        Trace.beginSection(name)
        try {
            Trace.beginSection("SM.fixture.key $fields")
            Trace.endSection()
        } finally {
            Trace.endSection()
        }
    }

    private enum class EdgeCase(val argument: String, val startY: Int, val direction: Direction,
        val target: GridPoint) {
        INTERIOR_STRAIGHT("interior_straight", 5, Direction.UP, GridPoint(6, 2)),
        INTERIOR_TURN("interior_turn", 5, Direction.RIGHT, GridPoint(7, 3)),
        STRAIGHT_WRAP("straight_wrap", 1, Direction.UP, GridPoint(6, 14)),
        TURN_AT_WRAP("turn_at_wrap", 1, Direction.RIGHT, GridPoint(7, 15)),
    }

    private companion object {
        val BOARD = BoardSize(12, 16)
        val APPLE = GridPoint(0, 8)
        const val LENGTH = 11
    }
}
