package com.acp.snakemath.feature.classic

import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.os.Trace
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.acp.snakemath.app.MainActivity
import com.acp.snakemath.core.ui.drawing.LocalWrapDrawCompletion
import com.acp.snakemath.core.ui.drawing.RENDERER_MODE_EXTRA
import com.acp.snakemath.core.ui.drawing.RENDERER_RUN_EXTRA
import com.acp.snakemath.core.ui.drawing.WRAP_WORK_EXTRA
import com.acp.snakemath.core.ui.drawing.WithClassicRendererExperiment
import com.acp.snakemath.core.ui.drawing.rendererLaunchSelection
import com.acp.snakemath.core.ui.theme.SnakeMathTheme
import com.acp.snakemath.feature.game.ClassicGameRoute
import com.acp.snakemath.feature.game.GamePhase
import com.acp.snakemath.feature.game.GameViewModel
import java.io.File
import kotlin.math.abs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assume.assumeTrue
import org.junit.Test

class ClassicRendererTraceTest {
    @Test fun productionRendererTraceFixture() = runBlocking {
        val args = InstrumentationRegistry.getArguments()
        val requestedMode = args.getString(RENDERER_MODE_EXTRA)
        val runId = args.getString(RENDERER_RUN_EXTRA)
        val requestedSeconds = args.getString("smRunSeconds")
        val requestedRoute = args.getString("smReplayRoute")
        assumeTrue("Opt-in renderer trace fixture",
            runId != null || requestedMode != null || requestedSeconds != null || requestedRoute != null)
        require(runId != null && runId.matches(Regex("[A-Za-z0-9_-]{1,32}"))) { "Invalid smRunId" }
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val files = File(context.filesDir, "t014").apply { mkdirs() }
        check(File(files, "$runId.claim").createNewFile()) { "Use a fresh smRunId" }
        val ready = CompletableDeferred<Unit>()
        val start = CompletableDeferred<Unit>()
        val completed = CompletableDeferred<Unit>()
        val result = JSONObject().put("runId", runId).put("requestedMode", requestedMode)
        try {
            check(Build.VERSION.SDK_INT >= 29) { "Trace markers require API 29" }
            val seconds = requireNotNull(requestedSeconds?.toIntOrNull()) { "Invalid smRunSeconds" }
            require(seconds in 8..600) { "Use 8 to 600 seconds" }
            val requestedCourse = ClassicRendererReplayCourse.entries.find { it.argument == requestedRoute }
            val intent = Intent(context, MainActivity::class.java)
                .putExtra(RENDERER_MODE_EXTRA, requestedMode)
                .putExtra(RENDERER_RUN_EXTRA, runId)
                .putExtra(WRAP_WORK_EXTRA, requestedCourse?.matchedOffset != null)
            val selection = rendererLaunchSelection(intent)
            result.put("mode", selection.options.mode).put("seconds", seconds)
            require(selection.options.mode == requestedMode) { "Unknown renderer mode: $requestedMode" }
            val course = if (requestedRoute == null) ClassicRendererReplayCourse.STRAIGHT_DOWN else
                requireNotNull(requestedCourse) { "Unknown replay route: $requestedRoute" }
            result.put("replayRoute", course.argument)
            val drawCompletions = if (course.matchedOffset != null) DrawCompletions() else null
            ActivityScenario.launch<MainActivity>(intent).use { scenario ->
                scenario.onActivity { activity ->
                    check(activity.resources.configuration.smallestScreenWidthDp < 600) { "Use a phone host" }
                    activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    val owner = GameViewModel(course.config, SystemClock::elapsedRealtime, { course.appleIndex })
                    activity.viewModelStore.put("classic-renderer-trace", owner)
                    activity.setContent {
                        WithClassicRendererExperiment(activity.intent) {
                            CompositionLocalProvider(LocalWrapDrawCompletion provides drawCompletions?.record) {
                                SnakeMathTheme { ClassicGameRoute(owner, {}, { true }) }
                            }
                        }
                        LaunchedEffect(owner) {
                            try {
                                owner.uiState.first { it.foregroundEligible && it.phase == GamePhase.READY }
                                withFrameNanos { }
                                ready.complete(Unit)
                                start.await()
                                replay(owner, course, seconds, selection.identity, result)
                                drawCompletions?.let { result.put("drawCompletions", it.receipt()) }
                                completed.complete(Unit)
                            } catch (failure: CancellationException) {
                                throw failure
                            } catch (failure: Exception) {
                                ready.completeExceptionally(failure)
                                completed.completeExceptionally(failure)
                            }
                        }
                    }
                }
                withTimeout(15_000) { ready.await() }
                receipt(files, "$runId.ready.json", JSONObject()
                    .put("runId", runId).put("mode", selection.options.mode)
                    .put("replayRoute", course.argument)
                    .put("pid", android.os.Process.myPid()))
                withTimeout(45_000) {
                    while (!File(files, "$runId.start").isFile) delay(50)
                }
                start.complete(Unit)
                withTimeout((seconds + 10L) * 1_000) { completed.await() }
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

    private suspend fun replay(
        owner: GameViewModel,
        course: ClassicRendererReplayCourse,
        seconds: Int,
        identity: String,
        result: JSONObject,
    ) {
        val initial = owner.uiState.value
        val start = course.config.initialSnake
        check(initial.phase == GamePhase.READY && initial.foregroundEligible)
        check(initial.classic.snake == start && initial.classic.apple == course.apple)
        check(initial.interval.tickMillis == 240L)
        val session = initial.sessionId
        val crossings = JSONArray()
        val horizontal = JSONArray()
        val vertical = JSONArray()
        val initialHead = initial.history.headOrdinal
        result.put("session", session).put("tickMillis", initial.interval.tickMillis)
            .put("length", start.size).put("start", JSONArray(start.map { "${it.x},${it.y}" }))
            .put("headCrossings", crossings).put("horizontalWraps", horizontal).put("verticalWraps", vertical)
        if (course.matchedOffset != null) {
            result.put("initialHead", initialHead)
                .put("startDirection", initial.classic.direction.name)
                .put("startStatus", initial.phase.name)
                .put("startScore", initial.classic.score)
                .put("apple", "${course.apple.x},${course.apple.y}")
        }
        val started = SystemClock.elapsedRealtime()
        val deadline = started + seconds * 1_000L
        marker("start", identity, session)
        owner.turn(course.headingAt(0), session)
        var headOrdinal = initialHead
        var head = start.first()
        var commits = 0
        var turns = 0
        while (true) {
            val remaining = deadline - SystemClock.elapsedRealtime()
            if (remaining <= 0) break
            val before = owner.uiState.value
            val direction = course.headingAt(commits)
            val destination = course.config.board.neighbor(head, direction)
            check(before.classic.plannedMove?.let {
                it.direction == direction && it.destination == destination &&
                    (course.matchedOffset == null || (!it.grows && !it.hitsBody))
            } == true) {
                "Unexpected replay plan at ordinal $headOrdinal for ${course.argument}"
            }
            val nextDirection = course.headingAt(commits + 1)
            // The pending turn is consumed when the current move commits at the corner.
            if (nextDirection != direction) {
                owner.turn(nextDirection, session)
                check(owner.uiState.value.classic.pendingTurns == listOf(nextDirection))
            }
            val observed = withTimeoutOrNull(remaining) {
                owner.uiState.first { state ->
                    state.sessionId != session || !state.foregroundEligible || state.phase != GamePhase.RUNNING ||
                        state.history.headOrdinal > headOrdinal
                }
            }
            // The owner and fixture resume on Main. The timer can cancel the flow wait after a
            // commit has already published. Check that final state before we pause the owner.
            val next = observed ?: if (course.matchedOffset != null) {
                owner.uiState.value.takeIf { it.history.headOrdinal > headOrdinal } ?: break
            } else break
            check(next.sessionId == session && next.foregroundEligible && next.phase == GamePhase.RUNNING)
            headOrdinal++
            check(next.history.headOrdinal == headOrdinal && next.classic.snake.first() == destination) {
                "Unexpected replay commit at ordinal $headOrdinal for ${course.argument}"
            }
            check(next.classic.direction == direction && next.classic.snake.size == start.size)
            if (course.matchedOffset != null) {
                check((1 until start.size).all { next.classic.snake[it] == before.classic.snake[it - 1] })
            }
            check(next.classic.score == 0 && next.classic.apple == course.apple && next.interval.tickMillis == 240L)
            if (before.classic.direction != direction) turns++
            val wrappedX = abs(destination.x - head.x) > 1
            val wrappedY = abs(destination.y - head.y) > 1
            if (wrappedX) horizontal.put(headOrdinal)
            if (wrappedY) vertical.put(headOrdinal)
            if (wrappedX || wrappedY) crossings.put(headOrdinal)
            head = destination
            commits++
        }
        check(commits >= course.minimumCommits) { "Insufficient checked replay movement" }
        val offset = course.matchedOffset
        if (offset == null) {
            check(crossings.length() > 0) { "Insufficient checked replay movement" }
        } else {
            check(owner.uiState.value.history.headOrdinal == headOrdinal) { "Unchecked final replay commit" }
            val x = course.expectedCrossings(commits, if (offset.x != 0) listOf(24, 72) else emptyList())
            val y = course.expectedCrossings(commits, if (offset.y != 0) listOf(48, 96) else emptyList())
            fun checkCrossings(actual: JSONArray, expected: List<Int>) {
                check(actual.length() == expected.size &&
                    expected.indices.all { actual.getLong(it) == initialHead + expected[it] }
                ) { "Unexpected crossings for ${course.argument}: $actual" }
            }
            checkCrossings(horizontal, x)
            checkCrossings(vertical, y)
            checkCrossings(crossings, (x + y).sorted())
        }
        if (course == ClassicRendererReplayCourse.TWO_AXIS_WRAP) {
            check(turns >= 4 && horizontal.length() >= 2 && vertical.length() >= 2)
        }
        check(owner.uiState.value.foregroundEligible && owner.uiState.value.phase == GamePhase.RUNNING)
        marker("end", identity, session)
        owner.pause(session)
        result.put("commits", commits).put("turns", turns).put("activeMillis", SystemClock.elapsedRealtime() - started)
    }

    private fun receipt(directory: File, name: String, content: JSONObject) {
        val temp = File(directory, "$name.tmp")
        temp.writeText(content.toString())
        check(temp.renameTo(File(directory, name))) { "Unable to publish $name" }
    }

    private fun marker(event: String, identity: String, session: Long) {
        if (Build.VERSION.SDK_INT < 29 || !Trace.isEnabled()) return
        Trace.beginSection("SM.renderer.replay.$event $identity s=$session")
        Trace.endSection()
    }

    private class DrawCompletions {
        // Two primitive values per draw. Publish the receipt only after the owner pauses.
        private val values = LongArray(64_000)
        private var size = 0
        private var overflow = false
        val record: (Long, Long) -> Unit = { id, timestamp ->
            if (size < values.size) {
                values[size++] = id
                values[size++] = timestamp
            } else {
                overflow = true
            }
        }

        fun receipt(): JSONArray {
            check(!overflow) { "Draw completion receipt overflow" }
            val result = JSONArray()
            for (index in 0 until size step 2) {
                result.put(JSONArray().put(values[index]).put(values[index + 1]))
            }
            return result
        }
    }
}
