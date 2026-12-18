package com.acp.snakemath.feature.classic

import android.content.Intent
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import com.acp.snakemath.app.MainActivity
import com.acp.snakemath.core.game.ClassicEngine
import com.acp.snakemath.core.ui.drawing.GameBoard
import com.acp.snakemath.core.ui.drawing.LocalWrapWorkObserver
import com.acp.snakemath.core.ui.drawing.RENDERER_MODE_EXTRA
import com.acp.snakemath.core.ui.drawing.RENDERER_RUN_EXTRA
import com.acp.snakemath.core.ui.drawing.RenderApple
import com.acp.snakemath.core.ui.drawing.RenderHistoryReducer
import com.acp.snakemath.core.ui.drawing.SnakeRenderPose
import com.acp.snakemath.core.ui.drawing.WRAP_WORK_EXTRA
import com.acp.snakemath.core.ui.drawing.WithClassicRendererExperiment
import com.acp.snakemath.core.ui.drawing.WrapDrawWork
import com.acp.snakemath.core.ui.theme.SnakeMathTheme
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ClassicWrapPhaseTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private data class Sample(
        val course: ClassicRendererReplayCourse,
        val move: Int,
        val pose: SnakeRenderPose,
        val phase: Float,
    )

    @Test fun matchedPhasesUseTheActualReferenceCopies() {
        val moves = listOf(23, 24, 25, 30, 47, 48, 49, 55, 56, 71, 72, 73, 79, 80, 95, 96, 1, 7, 8)
        val samples = ClassicRendererReplayCourse.entries.filter { it.matchedOffset != null }.flatMap { course ->
            val initial = ClassicEngine.create(course.config) { course.appleIndex }
            var state = ClassicEngine.turn(initial, course.headingAt(0))
            var history = RenderHistoryReducer.reset(1, course.config.board, initial.snake)
            buildList {
                // One full lap supplies the same extra tail history used in ordinary running poses.
                for (ordinal in 0..191) {
                    val move = ordinal % 96 + 1
                    val plan = requireNotNull(state.plannedMove)
                    if (ordinal >= 96 && move in moves) {
                        val pose = SnakeRenderPose(history, state.direction, plan, false)
                        for (phase in listOf(0f, .35f, 1f)) add(Sample(course, move, pose, phase))
                    }
                    val next = course.headingAt(ordinal + 1)
                    if (next != plan.direction) state = ClassicEngine.turn(state, next)
                    state = ClassicEngine.tick(state) { error("Unexpected apple collection") }
                    history = RenderHistoryReducer.commit(history, plan)
                }
            }
        }
        val selection = Intent().putExtra(RENDERER_MODE_EXTRA, "reference")
            .putExtra(RENDERER_RUN_EXTRA, "matched-phase-probe").putExtra(WRAP_WORK_EXTRA, true)
        val requested = mutableStateOf(samples.first())
        val last = AtomicReference<Pair<Sample, WrapDrawWork>?>()
        rule.activity.setContent {
            WithClassicRendererExperiment(selection) {
                val sample = requested.value
                CompositionLocalProvider(LocalWrapWorkObserver provides { last.set(sample to it) }) {
                    SnakeMathTheme {
                        GameBoard(sample.pose, listOf(RenderApple(sample.course.apple)),
                            { sample.phase }, Modifier.size(252.dp, 332.dp), classicRunning = true)
                    }
                }
            }
        }
        val reference = mutableMapOf<Pair<Int, Float>, Int>()
        val copiesByCourse = mutableMapOf<ClassicRendererReplayCourse, MutableSet<Int>>()
        for (sample in samples) {
            rule.runOnIdle { requested.value = sample }
            rule.waitUntil(5_000) { last.get()?.first == sample }
            rule.runOnIdle {
                val work = requireNotNull(last.get()).second
                val copies = work.shadows
                val key = sample.move to sample.phase
                assertEquals(copies, work.headDraws)
                assertEquals(copies, work.bases)
                assertEquals(copies * 56, work.ribbons)
                assertEquals(work.spotSamples, work.spotDraws)
                if (sample.course == ClassicRendererReplayCourse.INSIDE) {
                    assertEquals("Interior copies at $key", 1, copies)
                    reference[key] = work.spotSamples
                } else {
                    assertTrue("Unexpected copies for ${sample.course} at $key", copies in listOf(1, 2, 4))
                    assertEquals("Same-position route samples for ${sample.course} at $key",
                        reference.getValue(key) * copies, work.spotSamples)
                }
                copiesByCourse.getOrPut(sample.course) { mutableSetOf() }.add(copies)
            }
        }
        for (course in listOf(ClassicRendererReplayCourse.WRAP_X, ClassicRendererReplayCourse.WRAP_Y)) {
            assertTrue(course.argument, 2 in copiesByCourse.getValue(course))
        }
        assertTrue(4 in copiesByCourse.getValue(ClassicRendererReplayCourse.WRAP_XY))
    }
}
