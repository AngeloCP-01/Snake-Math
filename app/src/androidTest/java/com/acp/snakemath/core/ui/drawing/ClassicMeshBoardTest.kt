package com.acp.snakemath.core.ui.drawing

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Build
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import com.acp.snakemath.app.MainActivity
import com.acp.snakemath.core.model.Direction
import com.acp.snakemath.core.model.PlannedMove
import com.acp.snakemath.core.ui.theme.SnakeMathTheme
import com.acp.snakemath.feature.classic.ClassicRendererReplayCourse
import java.io.File
import kotlin.math.abs
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

class ClassicMeshBoardTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    @Test fun fourCopiesUseBatchedShading() {
        assumeTrue(Build.VERSION.SDK_INT >= 29)
        val pose = densePose(50)
        val selected = mutableStateOf("reference")
        val work = mutableListOf<ClassicMeshWork>()
        rule.activity.setContent {
            WithClassicRendererExperiment(Intent().putExtra(RENDERER_MODE_EXTRA, selected.value)
                .putExtra(RENDERER_RUN_EXTRA, "T020-board").putExtra(MESH_WORK_EXTRA, true)) {
                CompositionLocalProvider(LocalClassicMeshObserver provides { work.add(it); Unit }) {
                    SnakeMathTheme {
                        GameBoard(pose, listOf(RenderApple(ClassicRendererReplayCourse.TWO_AXIS_WRAP.apple)), { 0f },
                            Modifier.size(268.dp, 348.dp).testTag("meshBoard"), classicRunning = true)
                    }
                }
            }
        }
        val reference = capture()
        val control = rule.runOnIdle {
            work.last().also {
                assertEquals("reference", it.effectiveMode)
                assertEquals(4, it.copies)
                assertEquals(224, it.paths)
                assertEquals(0, it.calls)
                selected.value = "canvas_mesh"
            }
        }
        val candidate = capture()
        rule.runOnIdle {
            val mesh = work.last()
            assertEquals("canvas_mesh", mesh.effectiveMode)
            assertEquals(control.copies, mesh.copies)
            assertEquals(0, mesh.paths)
            assertTrue(mesh.calls > 0 && mesh.calls * 10 <= control.paths)
            assertEquals(1, mesh.headPreparations)
            assertEquals(control.spotPreparations / control.copies, mesh.spotPreparations)
        }
        val folder = File(rule.activity.filesDir, "t020/visual").apply { mkdirs() }
        save(reference, File(folder, "head50-reference.png"))
        save(candidate, File(folder, "head50-mesh.png"))
        val difference = Bitmap.createBitmap(reference.width, reference.height, Bitmap.Config.ARGB_8888)
        var large = 0
        for (y in 0 until reference.height) for (x in 0 until reference.width) {
            val a = reference.getPixel(x, y)
            val b = candidate.getPixel(x, y)
            val delta = listOf(0, 8, 16).maxOf { abs((a shr it and 255) - (b shr it and 255)) }
            if (delta > 20) large++
            val level = (delta * 8).coerceAtMost(255)
            difference.setPixel(x, y, 0xff000000.toInt() or (level shl 16) or (level shl 8) or level)
        }
        save(difference, File(folder, "head50-difference-x8.png"))
        assertTrue("Large differences at $large pixels", large < reference.width * reference.height / 1000)
    }

    @Test fun unsupportedCanvasUsesEffectiveReferenceIdentity() {
        val session = rendererLaunchSelection("canvas_mesh", "T020-soft")
        val bitmap = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val mesh = createClassicMesh(densePose(50), bitmap, session)
        assertEquals("run=T020-soft mode=reference", effectiveClassicRenderer(session, mesh, canvas).identity)
    }

    private fun capture() = rule.onNodeWithTag("meshBoard").captureToImage().asAndroidBitmap()

    private fun save(bitmap: Bitmap, file: File) {
        file.outputStream().use { assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
    }

    private fun densePose(ordinal: Long): SnakeRenderPose {
        val course = ClassicRendererReplayCourse.TWO_AXIS_WRAP
        val board = course.config.board
        var history = RenderHistoryReducer.reset(1, board, course.config.initialSnake)
        var head = course.config.initialSnake.first()
        var heading: Direction = course.config.initialDirection
        var step = 0
        while (true) {
            val nextHeading = course.headingAt(step++)
            val next = board.neighbor(head, nextHeading)
            val move = PlannedMove(nextHeading, next, false, false)
            if (history.headOrdinal == ordinal) return SnakeRenderPose(history, heading, move, step == 1)
            history = RenderHistoryReducer.commit(history, move)
            head = next
            heading = nextHeading
        }
    }
}
