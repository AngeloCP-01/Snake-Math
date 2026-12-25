package com.acp.snakemath.feature.classic

import com.acp.snakemath.core.model.BoardSize
import android.content.Intent
import android.os.SystemClock
import android.os.Trace
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.compose.runtime.LaunchedEffect
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.acp.snakemath.app.MainActivity
import com.acp.snakemath.core.model.ClassicConfig
import com.acp.snakemath.core.ui.drawing.ClassicTrace
import com.acp.snakemath.core.ui.drawing.MESH_WORK_EXTRA
import com.acp.snakemath.core.ui.drawing.RENDERER_MODE_EXTRA
import com.acp.snakemath.core.ui.drawing.RENDERER_RUN_EXTRA
import com.acp.snakemath.core.ui.drawing.WithClassicRendererExperiment
import com.acp.snakemath.core.ui.theme.SnakeMathTheme
import com.acp.snakemath.feature.game.ClassicGameRoute
import com.acp.snakemath.feature.game.GamePhase
import com.acp.snakemath.feature.game.GameViewModel
import java.io.File
import kotlin.math.abs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assume.assumeTrue
import org.junit.Test

internal fun validateClassicReplay(run: String, mode: String, placement: String, profile: String): Boolean {
    require(profile in listOf("phone", "tablet"))
    if (run.startsWith("T021-")) {
        require(run.matches(Regex("T021-[a-f0-9]{16}")))
        require(mode == "canvas_mesh" && placement == "wrap_xy")
        return true
    }
    require(run.matches(Regex("T020-[a-f0-9]{16}")))
    require(mode in listOf("reference", "canvas_mesh"))
    return false
}

class ClassicMeshReplayTest {
    @Test fun twoMeasuredLaps() = runBlocking {
        val args = InstrumentationRegistry.getArguments()
        val placement = args.getString("smMeshPlacement")
        val requestedRun = args.getString(RENDERER_RUN_EXTRA)
        assumeTrue("Opt-in Classic mesh trace fixture", placement != null || requestedRun?.startsWith("T021-") == true)
        val run = requireNotNull(args.getString(RENDERER_RUN_EXTRA))
        val mode = requireNotNull(args.getString(RENDERER_MODE_EXTRA))
        val profile = requireNotNull(args.getString("smMeshProfile"))
        val timing = validateClassicReplay(run, mode, requireNotNull(placement), profile)
        val series = if (timing) "t021" else "t020"
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val directory = File(context.filesDir, series).apply { mkdirs() }
        check(File(directory, "$run.claim").createNewFile()) { "Use a fresh Classic replay run ID" }
        val result = JSONObject().put("runId", run).put("mode", mode).put("profile", profile)
            .put("placement", placement)
        val completed = CompletableDeferred<Unit>()
        val intent = Intent(context, MainActivity::class.java).putExtra(RENDERER_RUN_EXTRA, run)
            .putExtra(RENDERER_MODE_EXTRA, mode).putExtra(MESH_WORK_EXTRA, true)
        try {
            ActivityScenario.launch<MainActivity>(intent).use { scenario ->
                scenario.onActivity { activity ->
                    val tablet = activity.resources.configuration.smallestScreenWidthDp >= 600
                    check(tablet == (profile == "tablet")) { "Selected emulator has the wrong board profile" }
                    // The matched courses are drawn on 16 rows, on phones too.
                    val board = BoardSize(if (tablet) 20 else 12, 16)
                    val course = matchedClassicCourse(board, requireNotNull(placement))
                    val owner = GameViewModel(course.config, SystemClock::elapsedRealtime, { course.appleIndex })
                    activity.viewModelStore.put("classic-mesh-replay", owner)
                    activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    activity.setContent {
                        WithClassicRendererExperiment(activity.intent) {
                            SnakeMathTheme { ClassicGameRoute(owner, {}, { true }) }
                        }
                        LaunchedEffect(owner) {
                            try {
                                replay(owner, course, run, result, series, timing)
                                completed.complete(Unit)
                            } catch (failure: Throwable) {
                                completed.completeExceptionally(failure)
                                if (failure is CancellationException) throw failure
                            }
                        }
                    }
                }
                withTimeout(215_000) { completed.await() }
            }
            result.put("status", "passed")
        } catch (failure: Throwable) {
            result.put("status", "failed").put("error", failure.toString())
            throw failure
        } finally {
            val temp = File(directory, "$run.tmp")
            temp.writeText(result.toString(2))
            check(temp.renameTo(File(directory, "$run.json")))
        }
        Unit
    }

    private suspend fun replay(
        owner: GameViewModel,
        course: MatchedClassicCourse,
        run: String,
        result: JSONObject,
        series: String,
        timing: Boolean,
    ) {
        val initial = owner.uiState.first { it.phase == GamePhase.READY && it.foregroundEligible }
        val session = initial.sessionId
        val board = course.config.board
        val initialHead = initial.history.headOrdinal
        val moves = JSONArray()
        result.put("session", session).put("initialHead", initialHead)
            .put("columns", board.columns).put("rows", board.rows).put("moves", moves)
        var history = course.config.initialSnake
        check(initial.classic.snake == history && initial.classic.apple == course.apple && Trace.isEnabled())
        if (timing) result.put("clockStart", anchor(owner, "clock-start", run, session, initialHead))
        owner.turn(course.headingAt(0), session)
        for (step in 0 until course.lapSize * 3) {
            val before = owner.uiState.value
            check(before.phase == GamePhase.RUNNING && before.sessionId == session && before.foregroundEligible)
            val ordinal = initialHead + step
            if (step == course.lapSize) mark(series, "start", run, session, ordinal)
            val direction = course.headingAt(step)
            val previous = history.first()
            val expected = board.neighbor(previous, direction)
            val move = requireNotNull(before.classic.plannedMove)
            check(move == com.acp.snakemath.core.model.PlannedMove(direction, expected, false, false))
            val nextDirection = course.headingAt(step + 1)
            if (nextDirection != direction) {
                ClassicTrace.swipe(run, session, nextDirection) { owner.turn(nextDirection, session) }
                check(owner.uiState.value.classic.pendingTurns == listOf(nextDirection))
            }
            val after = owner.uiState.first {
                it.phase != GamePhase.RUNNING || it.history.headOrdinal > ordinal || it.sessionId != session
            }
            val tail = history.last()
            val nextTail = history[history.lastIndex - 1]
            history = listOf(expected) + history.dropLast(1)
            check(after.phase == GamePhase.RUNNING && after.sessionId == session && after.foregroundEligible)
            check(after.history.headOrdinal == ordinal + 1 && after.classic.direction == direction)
            check(after.classic.snake == history && after.classic.apple == course.apple && after.classic.score == 0)
            check(after.interval.tickMillis == 240L)
            val facts = JSONObject().put("head", ordinal + 1).put("x", expected.x).put("y", expected.y)
                .put("direction", direction.name).put("wrapX", abs(expected.x - previous.x) > 1)
                .put("wrapY", abs(expected.y - previous.y) > 1).put("tailX", abs(tail.x - nextTail.x) > 1)
                .put("tailY", abs(tail.y - nextTail.y) > 1)
            if (timing) {
                check(before.interval.tickMillis == 240L && before.interval.elapsedMillis == 0L &&
                    after.interval.elapsedMillis == 0L)
                facts.put("incomingStartMs", checkNotNull(before.interval.startedAtMillis))
                    .put("outgoingStartMs", checkNotNull(after.interval.startedAtMillis))
            }
            moves.put(facts)
        }
        val end = initialHead + course.lapSize * 3
        check(owner.uiState.value.history.headOrdinal == end && history == course.config.initialSnake)
        mark(series, "end", run, session, end)
        owner.pause(session)
        if (timing) result.put("clockEnd", anchor(owner, "clock-end", run, session, end))
    }

    private fun anchor(owner: GameViewModel, boundary: String, run: String, session: Long, head: Long): JSONObject {
        val beforeMs = owner.currentTimeMillis()
        val beforeNs = SystemClock.elapsedRealtimeNanos()
        mark("t021", boundary, run, session, head)
        val afterNs = SystemClock.elapsedRealtimeNanos()
        val afterMs = owner.currentTimeMillis()
        return JSONObject().put("beforeMs", beforeMs).put("afterMs", afterMs)
            .put("beforeNs", beforeNs).put("afterNs", afterNs)
    }

    private fun mark(series: String, boundary: String, run: String, session: Long, head: Long) {
        Trace.beginSection("SM.$series.$boundary run=$run s=$session h=$head")
        Trace.endSection()
    }
}
