package com.acp.snakemath.feature.classic

import com.acp.snakemath.core.model.BoardSize
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.os.Trace
import android.util.Base64
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.acp.snakemath.app.MainActivity
import com.acp.snakemath.core.model.ClassicConfig
import com.acp.snakemath.core.ui.drawing.ClassicTrace
import com.acp.snakemath.core.ui.drawing.MESH_WORK_EXTRA
import com.acp.snakemath.core.ui.drawing.RENDERER_MODE_EXTRA
import com.acp.snakemath.core.ui.drawing.RENDERER_RUN_EXTRA
import com.acp.snakemath.core.ui.drawing.WithClassicRendererExperiment
import com.acp.snakemath.core.ui.drawing.objectsFor
import com.acp.snakemath.core.ui.theme.SnakeMathTheme
import com.acp.snakemath.feature.game.ClassicGameRoute
import com.acp.snakemath.feature.game.GamePhase
import com.acp.snakemath.feature.game.GameViewModel
import java.io.File
import java.security.MessageDigest
import kotlin.math.abs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertThrows
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

private data class Replay(
    val run: String,
    val scene: String,
    val profile: String,
    val kind: String,
    val warmUp: Int,
    val moves: Int,
) {
    val mode = if (scene == "A") "reference" else "canvas_mesh"
}

private fun claimReplay(directory: File, run: String, scene: String, profile: String, kind: String): Replay {
    require(run.matches(Regex("T022-[0-9a-f]{16}")))
    require(scene.length == 1 && scene[0] in 'A'..'E')
    require(profile == "phone" || profile == "tablet")
    val (warmUp, moves) = when (kind) {
        "smoke" -> 0 to 8
        "qualify" -> 4 to 12
        "timed" -> 96 to 288
        else -> throw IllegalArgumentException("Unknown replay kind")
    }
    require(File(directory, "$run.claim").createNewFile()) { "Use a fresh pacing run ID" }
    return Replay(run, scene, profile, kind, warmUp, moves)
}

class PacingReplayTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test fun rejectsInvalidSceneOrRun() {
        val run = "T022-0123456789abcdef"
        fun claim(id: String = run, scene: String = "A", profile: String = "phone", kind: String = "timed") {
            claimReplay(temporary.root, id, scene, profile, kind)
        }
        assertThrows(IllegalArgumentException::class.java) { claim(scene = "F") }
        assertThrows(IllegalArgumentException::class.java) { claim(scene = "AB") }
        assertThrows(IllegalArgumentException::class.java) { claim(profile = "desktop") }
        assertThrows(IllegalArgumentException::class.java) { claim(kind = "other") }
        for (invalid in listOf(run.dropLast(1), run + "0", run.uppercase(), run.replace("022", "021"), "../$run")) {
            assertThrows(IllegalArgumentException::class.java) { claim(id = invalid) }
        }
        claim()
        assertThrows(IllegalArgumentException::class.java) { claim(scene = "E", profile = "tablet", kind = "smoke") }
    }

    @Test fun replay() = runBlocking {
        val args = InstrumentationRegistry.getArguments()
        val keys = listOf(RENDERER_RUN_EXTRA, "smPacingScene", "smPacingProfile", "smPacingKind")
        assumeTrue("Opt-in pacing replay", keys.any(args::containsKey))
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val request = claimReplay(
            context.getDir("t022", 0),
            requireNotNull(args.getString(RENDERER_RUN_EXTRA)),
            requireNotNull(args.getString("smPacingScene")),
            requireNotNull(args.getString("smPacingProfile")),
            requireNotNull(args.getString("smPacingKind")),
        )
        val result = JSONObject().put("runId", request.run).put("mode", request.mode)
            .put("profile", request.profile).put("scene", request.scene)
            .put("kind", request.kind).put("placement", "wrap_xy")
        val completed = CompletableDeferred<Unit>()
        val intent = Intent(context, MainActivity::class.java)
            .putExtra(RENDERER_RUN_EXTRA, request.run).putExtra(RENDERER_MODE_EXTRA, request.mode)
            .putExtra("smPacingScene", request.scene).putExtra(MESH_WORK_EXTRA, true)
        try {
            ActivityScenario.launch<MainActivity>(intent).use { scenario ->
                scenario.onActivity { activity ->
                    val tablet = activity.resources.configuration.smallestScreenWidthDp >= 600
                    check(tablet == (request.profile == "tablet")) { "Selected emulator has the wrong board profile" }
                    // The matched courses are drawn on 16 rows, on phones too.
                    val board = BoardSize(if (tablet) 20 else 12, 16)
                    val course = matchedClassicCourse(board, "wrap_xy")
                    val objects = JSONArray()
                    for (item in objectsFor(request.scene.single(), board)) {
                        objects.put(JSONObject().put("x", item.cell.x).put("y", item.cell.y)
                            .put("kind", item.kind.name).put("phaseDegrees", item.phase)
                            .put("periodNs", item.periodNs).put("width", item.width).put("height", item.height)
                            .put("leftMin", item.left(-1f)).put("leftMax", item.left(1f))
                            .put("topMin", item.top(1f)).put("topMax", item.top(-1f))
                            .put("shadowTop", item.shadowTop).put("shadowHeight", item.shadowHeight))
                    }
                    result.put("objects", objects)
                    val owner = GameViewModel(course.config, SystemClock::elapsedRealtime, { course.appleIndex })
                    activity.viewModelStore.put("pacing-replay", owner)
                    activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    activity.setContent {
                        WithClassicRendererExperiment(activity.intent) {
                            SnakeMathTheme { ClassicGameRoute(owner, {}, { true }) }
                        }
                        LaunchedEffect(owner) {
                            try {
                                request.drive(owner, course, result)
                                completed.complete(Unit)
                            } catch (failure: Throwable) {
                                completed.completeExceptionally(failure)
                                if (failure is CancellationException) throw failure
                            }
                        }
                    }
                }
                withTimeout(if (request.kind == "timed") 215_000L else 45_000L) { completed.await() }
            }
            result.put("status", "passed")
        } catch (failure: Throwable) {
            result.put("status", "failed").put("error", failure.toString())
            throw failure
        } finally {
            sendFixture(request.run, result.toString().toByteArray())
        }
        Unit
    }

    private suspend fun Replay.drive(owner: GameViewModel, course: MatchedClassicCourse, result: JSONObject) {
        val initial = owner.uiState.first { it.phase == GamePhase.READY && it.foregroundEligible }
        val session = initial.sessionId
        val board = course.config.board
        val initialHead = initial.history.headOrdinal
        val factsByMove = JSONArray()
        result.put("session", session).put("initialHead", initialHead)
            .put("columns", board.columns).put("rows", board.rows).put("moves", factsByMove)
        var history = course.config.initialSnake
        check(initial.classic.snake == history && initial.classic.apple == course.apple)
        check(initialHead == 31L && course.lapSize == 96)
        if (kind != "smoke") {
            // Exclude cold launch from the short qualification recording. Do not start a
            // move until this app's trace category is actually enabled by the controller.
            check(!Trace.isEnabled()) { "Unexpected active trace" }
            InstrumentationRegistry.getInstrumentation().sendStatus(2, Bundle().apply {
                putString("smPacingReady", run)
            })
            withTimeout(25_000L) { while (!Trace.isEnabled()) delay(10) }
        }
        result.put("firstHead", initialHead + warmUp).put("closingHead", initialHead + moves)
            .put("clockStart", anchor(owner, "clock-start", session, initialHead))
        owner.turn(course.headingAt(0), session)
        for (step in 0 until moves) {
            val before = owner.uiState.value
            check(before.phase == GamePhase.RUNNING && before.sessionId == session && before.foregroundEligible)
            val ordinal = initialHead + step
            if (step == warmUp) mark("start", session, ordinal)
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
            check(before.interval.tickMillis == 240L && before.interval.elapsedMillis == 0L &&
                after.interval.elapsedMillis == 0L)
            facts.put("incomingStartMs", checkNotNull(before.interval.startedAtMillis))
                .put("outgoingStartMs", checkNotNull(after.interval.startedAtMillis))
            if (nextDirection != direction) facts.put("acceptedTurn", nextDirection.name)
            factsByMove.put(facts)
        }

        val end = initialHead + moves
        check(owner.uiState.value.history.headOrdinal == end)
        if (kind == "timed") check(history == course.config.initialSnake)
        mark("end", session, end)
        result.put("clockEnd", anchor(owner, "clock-end", session, end))
        // Keep the board running past the boundary. Only FrameTimeline can prove presentation.
        repeat(3) { withFrameNanos { } }
        val closing = owner.uiState.value
        check(closing.phase == GamePhase.RUNNING && closing.foregroundEligible && closing.sessionId == session)
        check(kind == "smoke" || Trace.isEnabled())
        result.put("pauseHead", closing.history.headOrdinal)
        owner.pause(session)
    }

    private fun Replay.anchor(owner: GameViewModel, boundary: String, session: Long, head: Long): JSONObject {
        val beforeMs = owner.currentTimeMillis()
        val beforeNs = SystemClock.elapsedRealtimeNanos()
        mark(boundary, session, head)
        val afterNs = SystemClock.elapsedRealtimeNanos()
        val afterMs = owner.currentTimeMillis()
        return JSONObject().put("beforeMs", beforeMs).put("afterMs", afterMs)
            .put("beforeNs", beforeNs).put("afterNs", afterNs)
    }

    private fun Replay.mark(boundary: String, session: Long, head: Long) {
        val name = "SM.t022.$boundary run=$run s=$session h=$head scene=$scene profile=$profile kind=$kind"
        check(name.length < 127)
        Trace.beginSection(name)
        Trace.endSection()
    }

    private fun sendFixture(run: String, payload: ByteArray) {
        val digest = MessageDigest.getInstance("SHA-256").digest(payload).joinToString("") { "%02x".format(it) }
        val count = (payload.size + CHUNK_BYTES - 1) / CHUNK_BYTES
        check(count in 1..256)
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        repeat(count) { index ->
            val offset = index * CHUNK_BYTES
            val size = minOf(CHUNK_BYTES, payload.size - offset)
            val encoded = Base64.encodeToString(payload, offset, size, Base64.NO_WRAP)
            instrumentation.sendStatus(2, Bundle().apply {
                putString("smPacingChunk", "$run:$index:$count:$digest:$encoded")
            })
        }
    }

    private companion object {
        const val CHUNK_BYTES = 4096
    }
}
