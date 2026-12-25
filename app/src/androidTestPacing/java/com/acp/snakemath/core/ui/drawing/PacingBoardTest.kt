package com.acp.snakemath.core.ui.drawing

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Rect
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.platform.app.InstrumentationRegistry
import com.acp.snakemath.app.MainActivity
import com.acp.snakemath.core.model.ClassicConfig
import com.acp.snakemath.core.model.ClassicState
import com.acp.snakemath.core.model.ClassicStatus
import com.acp.snakemath.core.model.Direction
import com.acp.snakemath.core.model.GridPoint
import com.acp.snakemath.core.model.PlannedMove
import com.acp.snakemath.core.ui.theme.SnakeMathTheme
import com.acp.snakemath.feature.classic.ClassicGameScreen
import com.acp.snakemath.feature.classic.ClassicRendererReplayCourse
import com.acp.snakemath.feature.classic.matchedClassicCourse
import com.acp.snakemath.feature.game.GameInterval
import com.acp.snakemath.feature.game.GamePhase
import com.acp.snakemath.feature.game.GameUiState
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.math.floor
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class PacingBoardTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val config = if (context.resources.configuration.smallestScreenWidthDp >= 600)
        ClassicConfig.tablet() else ClassicConfig.phone()
    private val board = config.board
    private val folder by lazy {
        File(checkNotNull(context.getExternalFilesDir(null)), "t022/visual").apply { mkdirs() }
    }

    private data class Pose(val name: String, val state: GameUiState, val phase: Float)
    private data class Request(val pose: Pose, val scene: Char, val time: Long?) {
        val mode = if (scene == 'A') "reference" else "canvas_mesh"
    }
    private data class Frame(val image: Bitmap, val work: ClassicMeshWork)

    private val request = mutableStateOf<Request?>(null)
    private var recorded: ClassicMeshWork? = null
    private var insetPx = 0.0

    private fun install() {
        rule.activity.setContent {
            val frame = request.value ?: return@setContent
            val intent = Intent().putExtra(RENDERER_RUN_EXTRA, "T022-0000000000000000")
                .putExtra(RENDERER_MODE_EXTRA, frame.mode).putExtra(MESH_WORK_EXTRA, true)
                .putExtra("smPacingScene", frame.scene.toString())
            WithClassicRendererExperiment(intent) {
                CompositionLocalProvider(LocalClassicMeshObserver provides { recorded = it },
                    LocalPacingTimeOverride provides frame.time) {
                    SnakeMathTheme {
                        val dims = SnakeMathTheme.dimens
                        insetPx = with(LocalDensity.current) {
                            val clearance = if (board.rows > board.columns) dims.classicPhoneClearance else dims.boardClearance
                            dims.boardFrame.toPx().toDouble() + clearance.toPx().toDouble()
                        }
                        ClassicGameScreen(frame.pose.state, { frame.pose.phase }, {}, {}, {}, {}, {})
                    }
                }
            }
        }
    }

    private fun capture(pose: Pose, scene: Char, time: Long = 0L): Frame {
        val next = Request(pose, scene, time)
        rule.runOnIdle {
            recorded = null
            request.value = next
        }
        val image = copyCommittedBoard("${pose.name} $scene")
        val work = rule.runOnIdle { checkNotNull(recorded) }
        assertEquals(next.mode, work.effectiveMode)
        assertEquals(scene, work.requestedScene)
        assertEquals(scene, work.effectiveScene)
        assertEquals(time, work.activeNs)
        if (scene <= 'C') {
            assertEquals(0, work.objectCount)
            assertEquals(0, work.movingCount)
        }
        return Frame(image, work)
    }

    // The dense reference can exceed captureToImage's two-second forced redraw limit.
    // Hold the exact same phase until the hardware frame commits, then copy 1:1 in window pixels.
    private fun copyCommittedBoard(label: String): Bitmap {
        check(Build.VERSION.SDK_INT >= 29)
        val bounds = rule.onNodeWithTag("classic_board").fetchSemanticsNode().boundsInWindow
        val region = Rect(bounds.left.roundToInt(), bounds.top.roundToInt(),
            bounds.right.roundToInt(), bounds.bottom.roundToInt())
        val bitmap = Bitmap.createBitmap(region.width(), region.height(), Bitmap.Config.ARGB_8888)
        val window = rule.activity.window
        val committed = CountDownLatch(1)
        rule.runOnIdle {
            checkNotNull(recorded)
            val root = window.decorView
            check(root.isHardwareAccelerated)
            root.viewTreeObserver.registerFrameCommitCallback { committed.countDown() }
            root.invalidate()
        }
        assertTrue("$label frame commit", committed.await(15, TimeUnit.SECONDS))
        val copied = CountDownLatch(1)
        var result = -1
        PixelCopy.request(window, region, bitmap, {
            result = it
            copied.countDown()
        }, Handler(Looper.getMainLooper()))
        assertTrue("$label pixel copy", copied.await(15, TimeUnit.SECONDS))
        assertEquals(label, PixelCopy.SUCCESS, result)
        return bitmap
    }

    @Test fun boundedCopiesMatchMesh() {
        install()
        for (pose in matrix()) {
            val original = capture(pose, 'B')
            val bounded = capture(pose, 'C')
            assertTrue("B/C pixel mismatch at ${pose.name}", original.image.sameAs(bounded.image))
            assertEquals(original.work.triangles, bounded.work.triangles)
            assertEquals(original.work.calls, bounded.work.calls)
            if (pose.name == "head50" || pose.name == "wrap_xy") {
                val reference = capture(pose, 'A')
                save(reference.image, "${pose.name}-A")
                save(original.image, "${pose.name}-B")
                save(bounded.image, "${pose.name}-C")
            }
        }
    }

    @Test fun skipsInvisibleSubmissions() {
        install()
        val results = File(folder, "submissions.csv")
        results.writeText("pose,scene,width,height,copies,shadows,bases,spots,heads,calls,triangles\n")
        for (pose in matrix()) {
            fun sample(scene: Char): ClassicMeshWork {
                val (image, work) = capture(pose, scene)
                with(work) {
                    results.appendText("${pose.name},$scene,${image.width},${image.height},$copies," +
                        "$shadows,$bases,$spots,$heads,$calls,$triangles\n")
                }
                return work
            }
            val b = sample('B')
            val c = sample('C')
            assertEquals(b.copies, c.copies)
            assertEquals(b.copies, b.shadows)
            assertEquals(b.copies, b.bases)
            assertEquals(b.copies, b.heads)
            assertEquals(b.copies * b.spotPreparations, b.spots)
            assertEquals(b.spotPreparations, c.spotPreparations)
            assertEquals(b.headPreparations, c.headPreparations)
            assertTrue(pose.name, c.shadows <= b.shadows && c.bases <= b.bases &&
                c.spots <= b.spots && c.heads <= b.heads)
            if (pose.name == "head50") {
                assertEquals(4, b.copies)
                assertTrue("head50 spots B=${b.spots} C=${c.spots}", c.spots < b.spots)
                assertTrue("head50 heads B=${b.heads} C=${c.heads}", c.heads < b.heads)
            }
        }
    }

    @Test fun foregroundLossFreezesLoadedBoardUntilResume() {
        rule.mainClock.autoAdvance = false
        install()
        val pose = matrix().single { it.name == "wrap_xy" }
        fun advance(eligible: Boolean, durationMs: Long): Long {
            rule.runOnUiThread {
                request.value = Request(pose.copy(state = pose.state.copy(foregroundEligible = eligible)), 'E', null)
            }
            rule.mainClock.advanceTimeBy(durationMs)
            return rule.runOnIdle { checkNotNull(recorded).activeNs }
        }
        val before = advance(true, 160)
        assertTrue(before > 0)
        val frozen = advance(false, 80)
        assertEquals(frozen, advance(false, 5_000))
        val resumed = advance(true, 160)
        assertTrue("Pause leaked into animation", resumed - frozen in 1..160_000_000L)
    }

    @Test fun loadsAnimateOnceBehindStationarySnake() {
        install()
        val fixed = matrix().single { it.name == "wrap_xy" }
        val unloaded = capture(fixed, 'C')
        assertEquals(4, unloaded.work.copies)
        val receipt = File(folder, "animation.csv")
        receipt.writeText("scene,ns,copies,visible,changedSinceZero\n")
        for (scene in "DE") {
            val objects = objectsFor(scene, board)
            val all = objects.map { it.cell }.toSet()
            val moving = objects.filter { it.moving }.map { it.cell }.toSet()
            assertEquals(if (scene == 'D') 14 else 28, all.size)
            assertEquals(if (scene == 'D') 6 else 12, moving.size)
            val animated = mutableSetOf<GridPoint>()
            var first: Bitmap? = null
            for (time in listOf(0L, 420_000_000L, 840_000_000L)) {
                val (image, work) = capture(fixed, scene, time)
                assertEquals(4, work.copies)
                assertEquals(all.size, work.objectCount)
                assertEquals(moving.size, work.movingCount)
                assertEquals(unloaded.work.spots, work.spots)
                assertEquals(unloaded.work.heads, work.heads)
                // Compare every pixel. Any change in snake, apple or field outside these cells fails.
                val visible = changedCells(unloaded.image, image)
                assertEquals("$scene at $time", all, visible)
                if (first == null) first = image
                val changed = changedCells(first, image)
                animated.addAll(changed)
                receipt.appendText("$scene,$time,${work.copies},${visible.size},${changed.size}\n")
                if (time != 840_000_000L) save(image, "wrap_xy-$scene-$time")
            }
            assertEquals(scene.toString(), moving, animated)
        }
    }

    private fun changedCells(a: Bitmap, b: Bitmap): Set<GridPoint> {
        assertEquals(a.width, b.width)
        assertEquals(a.height, b.height)
        val layout = checkNotNull(fitBoard(board, a.width.toDouble(), a.height.toDouble(), insetPx, 0.0))
        fun Bitmap.pixels() = IntArray(width * height).also { getPixels(it, 0, width, 0, 0, width, height) }
        val before = a.pixels()
        val after = b.pixels()
        return buildSet {
            for (i in before.indices) if (before[i] != after[i]) {
                val x = floor((i % a.width + .5 - layout.playable.left) / layout.cellPx).toInt()
                val y = floor((i / a.width + .5 - layout.playable.top) / layout.cellPx).toInt()
                add(GridPoint(x, y))
            }
        }
    }

    private fun save(image: Bitmap, name: String) {
        File(folder, "$name.png").outputStream().use {
            assertTrue(image.compress(Bitmap.CompressFormat.PNG, 100, it))
        }
    }

    private fun matrix(): List<Pose> = buildList {
        val original = ClassicRendererReplayCourse.TWO_AXIS_WRAP
        // Align the historical phone course to the tablet's right seam too.
        fun shift(p: GridPoint) = GridPoint(p.x + board.columns - 12, p.y)
        val initial = original.config.initialSnake
        val lifted = initial.zipWithNext().runningFold(shift(initial.first())) { point, (from, to) ->
            val direction = Direction.entries.single { original.config.board.neighbor(from, it) == to }
            board.neighbor(point, direction)
        }
        val wide = ClassicConfig(board, lifted, Direction.UP)
        add(pose("head50", wide, shift(original.apple), 19, 0f, original::headingAt))
        for (placement in listOf("inside", "wrap_x", "wrap_y", "wrap_xy")) {
            val course = matchedClassicCourse(board, placement)
            add(pose(placement, course.config, course.apple, 5, .173f, course::headingAt))
        }
        val right = Direction.RIGHT
        val atEdge = ClassicConfig(board, (1..3).map { GridPoint(board.columns - it, 0) }, right)
        val beforeEdge = ClassicConfig(board, (2..4).map { GridPoint(board.columns - it, 0) }, right)
        val apple = GridPoint(3, 5)
        add(pose("tongue-entry", atEdge, apple, 0, .055f, { right }))
        // Commit first so the head rotates through the corner instead of snapping on the first swipe.
        add(pose("grazing-corner", beforeEdge, apple, 1, .18f, { if (it == 0) right else Direction.UP }))
        add(pose("tail-exit", atEdge, apple, 2, .847f, { right }))
        add(pose("growth", atEdge, GridPoint(0, 0), 0, .73f, { right }, grows = true))
        add(pose("restart", config, apple, 0, 0f, { right }, session = 2L))
    }

    private fun pose(name: String, start: ClassicConfig, apple: GridPoint, steps: Int,
        fraction: Float, heading: (Int) -> Direction, grows: Boolean = false, session: Long = 1L): Pose {
        var cells = start.initialSnake
        var history = RenderHistoryReducer.reset(session, board, cells)
        var direction = start.initialDirection
        fun plan(index: Int, growth: Boolean) = PlannedMove(heading(index),
            board.neighbor(cells.first(), heading(index)), growth, false)
        repeat(steps) {
            val move = plan(it, false)
            history = RenderHistoryReducer.commit(history, move)
            direction = move.direction
            cells = listOf(move.destination) + cells.dropLast(1)
        }
        val state = ClassicState(start, cells, direction, emptyList(), apple, 0,
            ClassicStatus.RUNNING, plan(steps, grows))
        return Pose(name, GameUiState(session, state, GamePhase.RUNNING, history, steps == 0,
            GameInterval(240, 0, 0L), true), fraction)
    }
}
