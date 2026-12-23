package com.acp.snakemath.core.ui.drawing

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.Rect
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import com.acp.snakemath.app.MainActivity
import com.acp.snakemath.core.model.BoardSize
import com.acp.snakemath.core.model.Direction
import com.acp.snakemath.core.model.GridPoint
import com.acp.snakemath.core.model.PlannedMove
import com.acp.snakemath.core.ui.theme.GameDrawingTokens
import com.acp.snakemath.core.ui.theme.SnakeMathTheme
import com.acp.snakemath.feature.classic.ClassicRendererReplayCourse
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt
import kotlin.math.abs
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

class ClassicMeshBoardTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private val FIELD = 0xFF023E21.toInt()

    @Test fun fourCopiesUseBatchedShading() {
        compareWithReference(densePose(50), ClassicRendererReplayCourse.TWO_AXIS_WRAP.apple, 4, "head50")
    }

    // Fails on edge anti-aliasing of the unculled mesh; awaiting a visual decision, see ISS-029.
    @Test fun longWrappingSnakeMatchesReference() {
        compareWithReference(wrapPose(96, firstRow = 12), GridPoint(6, 8), 18, "wrap96")
    }

    private fun compareWithReference(pose: SnakeRenderPose, apple: GridPoint, copies: Int, name: String) {
        assumeTrue(Build.VERSION.SDK_INT >= 29)
        val selected = mutableStateOf("reference")
        val work = mutableListOf<ClassicMeshWork>()
        rule.activity.setContent {
            WithClassicRendererExperiment(Intent().putExtra(RENDERER_MODE_EXTRA, selected.value)
                .putExtra(RENDERER_RUN_EXTRA, "T020-board").putExtra(MESH_WORK_EXTRA, true)) {
                CompositionLocalProvider(LocalClassicMeshObserver provides { work.add(it); Unit }) {
                    SnakeMathTheme {
                        GameBoard(pose, listOf(RenderApple(apple)), { 0f },
                            Modifier.size(268.dp, 348.dp).testTag("meshBoard"), classicRunning = true)
                    }
                }
            }
        }
        val reference = capture()
        val control = rule.runOnIdle {
            work.last().also {
                assertEquals("reference", it.effectiveMode)
                assertEquals(copies, it.copies)
                assertEquals(copies * 2 * GameDrawingTokens.RIBBONS, it.paths)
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
        save(reference, File(folder, "$name-reference.png"))
        save(candidate, File(folder, "$name-mesh.png"))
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
        save(difference, File(folder, "$name-difference-x8.png"))
        assertTrue("Large differences at $large pixels", large < reference.width * reference.height / 1000)
    }

    private data class Layer(val pose: SnakeRenderPose, val bounded: Boolean)
    private data class Case(val name: String, val pose: SnakeRenderPose, val phases: List<Float>, val still: Float)

    /** Draws the mesh layer alone, in the board's order, to compare culled copies with whole ones. */
    @Test fun boundedCopiesKeepEveryBoardPixel() {
        assumeTrue(Build.VERSION.SDK_INT >= 29)
        val layer = mutableStateOf<Layer?>(null)
        val phase = mutableStateOf(0f)
        var drawn: ClassicMeshWork? = null
        var art: Bitmap? = null
        val session = rendererLaunchSelection("canvas_mesh", "T024-cull", meshWork = true)
        rule.activity.setContent {
            SnakeMathTheme {
                val head = rememberPreparedSnakeHead().asAndroidBitmap()
                art = head
                val shown = layer.value ?: return@SnakeMathTheme
                Spacer(Modifier.size(268.dp, 348.dp).testTag("meshLayer").drawWithCache {
                    // One mesh for all phases of a pose, so that cached parts of a copy are reused.
                    val mesh = ClassicMeshDrawing(shown.pose, head, "canvas_mesh", cullCopies = true)
                    mesh.boundedCopies = shown.bounded
                    val board = shown.pose.history.board
                    onDrawBehind {
                        drawIntoCanvas { composeCanvas ->
                            val canvas = composeCanvas.nativeCanvas
                            check(mesh.supports(canvas))
                            val cell = size.width / board.columns
                            val work = checkNotNull(ClassicMeshWork.start(session, session, false, true))
                            canvas.save()
                            canvas.clipRect(0f, 0f, cell * board.columns, cell * board.rows)
                            canvas.drawColor(FIELD)
                            canvas.scale(cell, cell)
                            mesh.prepare(phase.value, work)
                            val copies = wrapTranslations(mesh.artBounds(), board)
                            fun each(draw: (RoutePoint) -> Unit) {
                                for (copy in copies) {
                                    canvas.save()
                                    canvas.translate(copy.x.toFloat(), copy.y.toFloat())
                                    draw(copy)
                                    canvas.restore()
                                }
                            }
                            each { mesh.shadow(canvas, it, board, cell.toDouble()) }
                            each { mesh.body(canvas, it, board, cell.toDouble()) }
                            each { mesh.head(canvas, it, board, cell.toDouble()) }
                            canvas.restore()
                            work.finish(phase.value, copies.size, false) { drawn = it }
                        }
                    }
                })
            }
        }
        val folder = File(rule.activity.filesDir, "t024/visual").apply { mkdirs() }
        val receipt = File(folder, "culling.csv")
        receipt.writeText("pose,phase,pixels,different,large,blocks,copies,bases_whole,bases_bounded," +
            "outline_one,outline_bounds_only,outline_culled\n")
        val phases = listOf(0f, .173f, .5f, .847f, 1f)
        val cellPx = with(rule.density) { 268.dp.roundToPx() } / 12.0
        // The tail tip stops 2.5 px above the top edge: past the two pixels of margin, while its shadow shows.
        val tailEdge = (.85 + 2.5 / cellPx).toFloat()
        fun case(name: String, pose: SnakeRenderPose) = Case(name, pose, phases, .5f)
        val cases = listOf(
            case("three-cell-corner", cornerPose()),
            case("wrap32", wrapPose(32, firstRow = 15)),
            case("wrap32-down", wrapPose(32, firstRow = 13, turn = Direction.DOWN)),
            case("wrap96", wrapPose(96, firstRow = 12)),
            case("wrap96-down", wrapPose(96, firstRow = 8, turn = Direction.DOWN)),
            case("tall96", tallPose(96, firstColumn = 9)),
            Case("tail-edge", tailEdgePose(), listOf(tailEdge), tailEdge),
        )
        val failures = mutableListOf<String>()
        for ((name, pose, shownPhases, still) in cases) {
            fun frames(bounded: Boolean): List<Pair<Bitmap, ClassicMeshWork>> {
                rule.runOnIdle { layer.value = Layer(pose, bounded) }
                return shownPhases.map { at ->
                    rule.runOnIdle { phase.value = at }
                    val image = rule.onNodeWithTag("meshLayer").captureToImage().asAndroidBitmap()
                    image to rule.runOnIdle { checkNotNull(drawn) }
                }
            }
            val whole = frames(false)
            val bounded = frames(true)
            for ((index, at) in shownPhases.withIndex()) {
                val (expected, all) = whole[index]
                val (actual, culled) = bounded[index]
                val difference = Bitmap.createBitmap(expected.width, expected.height, Bitmap.Config.ARGB_8888)
                var different = 0
                var large = 0
                val solid = BooleanArray(expected.width * expected.height)
                for (y in 0 until expected.height) for (x in 0 until expected.width) {
                    val a = expected.getPixel(x, y)
                    val b = actual.getPixel(x, y)
                    val delta = listOf(0, 8, 16).maxOf { abs((a shr it and 255) - (b shr it and 255)) }
                    if (a != b) different++
                    if (delta > 20) large++
                    solid[y * expected.width + x] = delta > 8
                    difference.setPixel(x, y, if (a != b) 0xffff0000.toInt() else 0xff000000.toInt())
                }
                val pixels = expected.width * expected.height
                val blocks = solidBlocks(solid, expected.width)
                // What drawPath receives: whole for every copy, bounds-checked whole, and culled.
                val (every, boundsOnly, pieces) = rule.runOnIdle {
                    listOf(false to false, true to false, true to true).map { (bounded, cull) ->
                        val mesh = ClassicMeshDrawing(pose, checkNotNull(art), "canvas_mesh", cull)
                        mesh.boundedCopies = bounded
                        mesh.prepare(at, null)
                        outlineLength(mesh, pose.history.board, cellPx)
                    }
                }
                val one = every / all.copies
                receipt.appendText("$name,$at,$pixels,$different,$large,$blocks,${all.copies},${all.bases}," +
                    "${culled.bases},${one.roundToInt()},${boundsOnly.roundToInt()},${pieces.roundToInt()}\n")
                if (large >= pixels / 1000) failures.add("$name at $at: $large large differences")
                if (blocks > 0) failures.add("$name at $at: $blocks solid 3x3 differences")
                if (at == still) {
                    save(expected, File(folder, "$name-whole.png"))
                    save(actual, File(folder, "$name-bounded.png"))
                    save(difference, File(folder, "$name-changed-pixels.png"))
                }
                assertEquals(all.copies, culled.copies)
                assertEquals(all.copies, all.bases)
                if (name.startsWith("wrap96") || name == "tall96") {
                    assertTrue("$name skipped no copy", culled.bases < all.bases)
                    if (pieces >= 2 * one) failures.add("$name at $at: submits ${pieces / one} whole outlines")
                }
            }
        }
        // Culling turned on after a frame was prepared must still draw the body.
        rule.runOnIdle {
            val pose = wrapPose(32, firstRow = 15)
            val mesh = ClassicMeshDrawing(pose, checkNotNull(art), "canvas_mesh", cullCopies = true)
            mesh.prepare(0f, null)
            val whole = outlineLength(mesh, pose.history.board, cellPx) /
                wrapTranslations(mesh.artBounds(), pose.history.board).size
            mesh.boundedCopies = true
            val length = outlineLength(mesh, pose.history.board, cellPx)
            if (length < .9 * whole) failures.add("culling turned on after prepare submits $length of $whole")
        }
        assertEquals(emptyList<String>(), failures)
    }

    /** The number of 3 by 3 squares in which every pixel differs. Antialiasing differences are thinner. */
    private fun solidBlocks(differs: BooleanArray, width: Int): Int {
        var blocks = 0
        for (start in 0 until differs.size - 2 * width - 2) {
            if (differs[start] && start % width <= width - 3 &&
                (0..2).all { row -> (0..2).all { differs[start + row * width + it] } }) blocks++
        }
        return blocks
    }

    /** Total contour length passed to drawPath for one frame. A shadow submits the same path as its body. */
    private fun outlineLength(mesh: ClassicMeshDrawing, board: BoardSize, cellPx: Double): Double {
        var length = 0.0
        val recorder = object : Canvas(Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)) {
            override fun drawPath(path: Path, paint: Paint) {
                val contours = PathMeasure(path, false)
                do length += contours.length
                while (contours.nextContour())
            }
        }
        for (copy in wrapTranslations(mesh.artBounds(), board)) mesh.shadow(recorder, copy, board, cellPx)
        return length
    }

    /** Five cells going up through the top edge, the tail in row 0. */
    private fun tailEdgePose(): SnakeRenderPose {
        val board = BoardSize(12, 16)
        val cells = listOf(12, 13, 14, 15, 0).map { GridPoint(3, it) }
        return SnakeRenderPose(RenderHistoryReducer.reset(1, board, cells), Direction.UP,
            PlannedMove(Direction.UP, GridPoint(3, 11), false, false), false)
    }

    /** Three cells across a side edge, turning up over the top, so the cached middle is empty. */
    private fun cornerPose(): SnakeRenderPose {
        val board = BoardSize(12, 16)
        val cells = listOf(GridPoint(0, 0), GridPoint(11, 0), GridPoint(10, 0))
        return SnakeRenderPose(RenderHistoryReducer.reset(1, board, cells), Direction.RIGHT,
            PlannedMove(Direction.UP, GridPoint(0, 15), false, false), false)
    }

    /** Down fifteen cells and right one, so that the unrolled body is taller than it is wide. */
    private fun tallPose(length: Int, firstColumn: Int): SnakeRenderPose {
        val board = BoardSize(12, 16)
        fun cell(index: Int): GridPoint {
            val block = index / board.rows
            val start = (board.rows - block % board.rows) % board.rows
            return GridPoint((firstColumn + block) % board.columns, (start + index % board.rows) % board.rows)
        }
        val cells = List(length) { cell(length - 1 - it) }
        val heading = Direction.entries.single { board.neighbor(cells[1], it) == cells[0] }
        val next = Direction.entries.single { board.neighbor(cells[0], it) == cell(length) }
        return SnakeRenderPose(RenderHistoryReducer.reset(1, board, cells), heading,
            PlannedMove(next, board.neighbor(cells[0], next), false, false), false)
    }

    /** Right eleven cells and down one from [firstRow], which crosses the side and top/bottom edges. */
    private fun wrapPose(length: Int, firstRow: Int, turn: Direction? = null): SnakeRenderPose {
        val board = BoardSize(12, 16)
        fun cell(index: Int): GridPoint {
            val block = index / board.columns
            val start = (board.columns - block % board.columns) % board.columns
            return GridPoint((start + index % board.columns) % board.columns, (firstRow + block) % board.rows)
        }
        val cells = List(length) { cell(length - 1 - it) }
        val heading = Direction.entries.single { board.neighbor(cells[1], it) == cells[0] }
        val next = turn ?: Direction.entries.single { board.neighbor(cells[0], it) == cell(length) }
        return SnakeRenderPose(RenderHistoryReducer.reset(1, board, cells), heading,
            PlannedMove(next, board.neighbor(cells[0], next), false, false), false)
    }

    @Test fun unsupportedCanvasUsesEffectiveReferenceIdentity() {
        val session = rendererLaunchSelection("canvas_mesh", "T020-soft")
        val bitmap = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val mesh = createClassicMesh(densePose(50), bitmap, session)
        assertEquals("run=T020-soft mode=reference", effectiveClassicRenderer(session, mesh, canvas).identity)
    }


    /**
     * A long snake in the reference renderer can exceed captureToImage's two-second redraw limit, so
     * wait for the hardware frame to commit and copy it from the window, as PacingBoardTest does.
     */
    private fun capture(): Bitmap {
        val bounds = rule.onNodeWithTag("meshBoard").fetchSemanticsNode().boundsInWindow
        val region = Rect(bounds.left.roundToInt(), bounds.top.roundToInt(),
            bounds.right.roundToInt(), bounds.bottom.roundToInt())
        val bitmap = Bitmap.createBitmap(region.width(), region.height(), Bitmap.Config.ARGB_8888)
        val window = rule.activity.window
        val committed = CountDownLatch(1)
        rule.runOnIdle {
            window.decorView.viewTreeObserver.registerFrameCommitCallback { committed.countDown() }
            window.decorView.invalidate()
        }
        assertTrue("frame commit", committed.await(15, TimeUnit.SECONDS))
        val copied = CountDownLatch(1)
        var result = -1
        PixelCopy.request(window, region, bitmap, {
            result = it
            copied.countDown()
        }, Handler(Looper.getMainLooper()))
        assertTrue("pixel copy", copied.await(15, TimeUnit.SECONDS))
        assertEquals(PixelCopy.SUCCESS, result)
        return bitmap
    }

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
