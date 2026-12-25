package com.acp.snakemath.core.ui.drawing

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Rect
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.PixelCopy
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.acp.snakemath.app.MainActivity
import com.acp.snakemath.core.model.BoardSize
import com.acp.snakemath.core.model.Direction
import com.acp.snakemath.core.model.GridPoint
import com.acp.snakemath.core.model.PlannedMove
import com.acp.snakemath.core.ui.theme.GameDrawingTokens
import com.acp.snakemath.core.ui.theme.SnakeMathTheme
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

/** The board as MDAS uses it: three answer fruits and a body that may cross itself. 25 dp cells. */
class MdasBoardTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private val phone = BoardSize(12, 16)

    private data class Scene(val id: Int, val pose: SnakeRenderPose, val apples: List<RenderApple>,
        val phase: Float, val mesh: Boolean, val description: String?, val fruitWeight: Boolean)

    private val scene = mutableStateOf<Scene?>(null)
    private var drawn: ClassicMeshWork? = null
    private var hosted = false
    private var shown = 0

    @Test fun coursesAreLegalAndCrossThemselves() {
        for (board in listOf(phone, BoardSize(20, 16))) for (course in listOf("interior", "wrap")) {
            val path = crossingCourse(course, board)
            val moves = (0 until 1000).map { step ->
                Direction.entries.single { board.neighbor(path(step), it) == path(step + 1) }
            }
            moves.zipWithNext().forEach { (before, after) -> assertNotEquals(before.opposite(), after) }
        }
        val table = mapOf(
            "interior" to mapOf(32 to (0 to 7), 64 to (16 to 23), 96 to (48 to 48)),
            "wrap" to mapOf(32 to (1 to 2), 64 to (14 to 15), 96 to (26 to 28)),
        )
        // One lap of each course on the phone board, after which the path repeats.
        val laps = mapOf("interior" to 106, "wrap" to 240)
        for ((course, rows) in table) {
            val path = crossingCourse(course, phone)
            val lap = laps.getValue(course)
            assertEquals("$course lap", path(0), path(lap))
            for ((cells, expected) in rows) {
                val repeats = (0 until lap).map { start -> cells - (0 until cells).map { path(start + it) }.toSet().size }
                assertEquals("$course $cells", expected, repeats.min() to repeats.max())
            }
            val body = crossingSnake(course, phone, 96)
            assertEquals(96, body.size)
            assertEquals(path(95), body.first())
            assertEquals(path(0), body.last())
        }
        val interior = crossingCourse("interior", phone)
        assertTrue((0..106).all { interior(it).x in 2..9 && interior(it).y in 5..10 })
    }

    @Test fun ordinaryLaunchDrawsTheMeshWithCulledCopies() {
        assumeTrue(Build.VERSION.SDK_INT >= 29)
        for (course in listOf("interior", "wrap")) {
            show(coursePose(course, 96), emptyList(), .5f, mesh = true)
            rule.runOnIdle {
                val work = checkNotNull(drawn) { "No frame was drawn" }
                assertEquals(course, "canvas_mesh", work.effectiveMode)
                assertTrue(course, work.bases > 0)
                assertEquals(course, work.shadows + work.bases, work.culled)
            }
        }
    }

    @Test fun crossingSnakeHasNoHoles() {
        val failures = mutableListOf<String>()
        for (mesh in renderers()) for (course in listOf("interior", "wrap")) for (phase in listOf(0f, .5f, .9f)) {
            val cells = crossingSnake(course, phone, 96)
            // The head is above the body, so a cell it covers is skipped even where an older part crosses it.
            val underHead = cells.take(3) + crossingCourse(course, phone)(96)
            val image = show(coursePose(course, 96), emptyList(), phase, mesh)
            val layout = layout(image)
            for (cell in cells.drop(3).dropLast(3).distinct() - underHead.toSet()) {
                val color = image.getPixel((layout.playable.left + (cell.x + .5) * layout.cellPx).toInt(),
                    (layout.playable.top + (cell.y + .5) * layout.cellPx).toInt())
                // The body's yellow-green: the grass under it has little red or some blue.
                if (Color.green(color) <= .35f * 255 || Color.green(color) <= Color.red(color) ||
                    Color.red(color) <= .3f * 255 || Color.blue(color) >= .2f * 255) {
                    failures.add("${name(mesh)} $course $phase (${cell.x},${cell.y}) ${Integer.toHexString(color)}")
                }
            }
        }
        assertEquals(emptyList<String>(), failures)
    }

    /** The part nearer the head stays on top, also while the tail passes underneath. */
    @Test fun meshCrossingDoesNotFlipAsTheTailPasses() {
        assumeTrue(Build.VERSION.SDK_INT >= 29)
        // Tail far from the crossing, then about to reach it.
        for (moves in listOf(0, 2)) {
            val image = show(crossPose(moves), emptyList(), .9f, mesh = true)
            val layout = layout(image)
            fun color(x: Double, y: Double) = image.getPixel((layout.playable.left + x * layout.cellPx).toInt(),
                (layout.playable.top + y * layout.cellPx).toInt())
            var matching = 0
            var samples = 0
            // Near the edges of the column, where its shading differs most from the row it crosses.
            for (x in listOf(5.2, 5.22, 5.78, 5.8)) {
                // The column alone, one cell below. The median ignores any spot.
                val column = (0..20).map { color(x, 9.0 + it * .05) }.sortedBy { Color.green(it) }[10]
                for (step in -3..3) {
                    val crossing = color(x, 8.5 + step * .05)
                    // Spots of the lower part show through by design. Body shading never has this little red.
                    if (Color.red(crossing) < 130) continue
                    if (listOf(0, 8, 16).all { abs((crossing shr it and 255) - (column shr it and 255)) <= 10 }) {
                        matching++
                    }
                    samples++
                }
            }
            assertTrue("after $moves moves: $matching of $samples pixels show the newer part",
                samples >= 12 && matching >= samples * 3 / 4)
        }
    }

    private fun answerFruit(cell: GridPoint, fruit: Fruit) =
        RenderApple(cell, fruit, GameDrawingTokens.ANSWER_FRUIT_SCALE)

    @Test fun fruitLooksTheSameOnAndOffTheBody() {
        val cell = GridPoint(5, 8)
        fun row(y: Int) = straight((9 downTo 1).map { GridPoint(it, y) })
        for (mesh in renderers()) for (fruit in Fruit.entries) {
            val apples = listOf(answerFruit(cell, fruit))
            val on = show(row(8), apples, 0f, mesh)
            val off = show(row(2), apples, 0f, mesh)
            val layout = layout(on)
            var largest = 0
            // Well inside all three shapes, so that only the fruit itself is compared.
            for (y in pixels(layout.playable.top, cell.y + .4, cell.y + .75, layout.cellPx)) {
                for (x in pixels(layout.playable.left, cell.x + .3, cell.x + .7, layout.cellPx)) {
                    val a = on.getPixel(x, y)
                    val b = off.getPixel(x, y)
                    largest = maxOf(largest, listOf(0, 8, 16).maxOf { abs((a shr it and 255) - (b shr it and 255)) })
                }
            }
            assertTrue("${name(mesh)} $fruit differs by $largest levels", largest <= 8)
        }
    }

    /** Shape and brightness must tell the fruits apart, not only colour. */
    @Test fun threeFruitsDifferAndAreLarge() {
        val cell = GridPoint(5, 4)
        val pose = straight((9 downTo 7).map { GridPoint(it, 12) })
        for (mesh in renderers()) {
            // The fruit's own picture: without the ground giving way, which would count as its ink.
            val empty = show(pose, emptyList(), 0f, mesh, fruitWeight = false)
            val layout = layout(empty)
            val across = pixels(layout.playable.left, cell.x - .25, cell.x + 1.25, layout.cellPx)
            val down = pixels(layout.playable.top, cell.y - .25, cell.y + 1.25, layout.cellPx)
            val shapes = mutableMapOf<Fruit, Set<Pair<Int, Int>>>()
            val brightness = mutableMapOf<Fruit, Double>()
            for (fruit in Fruit.entries) {
                val image = show(pose, listOf(answerFruit(cell, fruit)), 0f, mesh, fruitWeight = false)
                val ink = buildSet {
                    for (y in down) for (x in across) {
                        val a = image.getPixel(x, y)
                        val b = empty.getPixel(x, y)
                        if (listOf(0, 8, 16).any { abs((a shr it and 255) - (b shr it and 255)) > 24 }) add(x to y)
                    }
                }
                assertTrue("${name(mesh)} $fruit is not drawn", ink.isNotEmpty())
                val width = (ink.maxOf { it.first } - ink.minOf { it.first } + 1) / layout.cellPx
                val height = (ink.maxOf { it.second } - ink.minOf { it.second } + 1) / layout.cellPx
                Log.i("MdasBoardTest", "ink ${name(mesh)} $fruit width=$width height=$height cell")
                assertTrue("${name(mesh)} $fruit is $width of a cell wide", width in .7..1.1)
                assertTrue("${name(mesh)} $fruit is $height of a cell tall", height in .8..1.25)
                shapes[fruit] = ink
                brightness[fruit] = ink.sumOf { (x, y) ->
                    val c = image.getPixel(x, y)
                    .2126 * Color.red(c) + .7152 * Color.green(c) + .0722 * Color.blue(c)
                } / ink.size
            }
            for ((first, second) in listOf(Fruit.ORANGE to Fruit.GUAVA, Fruit.ORANGE to Fruit.APPLE,
                Fruit.GUAVA to Fruit.APPLE)) {
                val a = shapes.getValue(first)
                val b = shapes.getValue(second)
                val apart = ((a - b).size + (b - a).size).toDouble() / (a + b).size
                val lighter = abs(brightness.getValue(first) - brightness.getValue(second))
                Log.i("MdasBoardTest", "${name(mesh)} $first/$second shape=$apart brightness=$lighter")
                assertTrue("${name(mesh)} $first and $second have the same shape: $apart", apart > .08)
                assertTrue("${name(mesh)} $first and $second are as bright: $lighter", lighter > 20)
            }
        }
    }

    @Test fun boardUsesTheGivenDescription() {
        val pose = straight((9 downTo 7).map { GridPoint(it, 8) })
        show(pose, emptyList(), 0f, mesh = true, description = "Answers")
        rule.onNodeWithContentDescription("Answers").assertExists()
        rule.onNodeWithContentDescription("Snake game board").assertDoesNotExist()
        show(pose, emptyList(), 0f, mesh = true)
        rule.onNodeWithContentDescription("Snake game board").assertExists()
    }

    /** Opt-in (t027Stills=true): pictures of crossings, the answer fruits and Classic's apple. */
    @Test fun saveCrossingStills() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("t027Stills") == "true")
        val folder = File(rule.activity.filesDir, "t027/stills").apply { mkdirs() }
        fun still(name: String, pose: SnakeRenderPose, apples: List<RenderApple>, phase: Float) {
            for (mesh in renderers()) {
                val image = show(pose, apples, phase, mesh)
                if (Build.VERSION.SDK_INT >= 29) rule.runOnIdle {
                    assertEquals(if (mesh) "canvas_mesh" else "reference", checkNotNull(drawn).effectiveMode)
                }
                File(folder, "$name-${name(mesh)}.png").outputStream().use {
                    assertTrue(image.compress(Bitmap.CompressFormat.PNG, 100, it))
                }
            }
        }
        for (course in listOf("interior", "wrap")) still("${course}96", coursePose(course, 96), emptyList(), .5f)

        still("cross12", crossPose(0), emptyList(), .5f)
        // The tail meets the crossing on the third move and leaves it on the fourth.
        var index = 1
        for (moves in listOf(2, 3)) for (phase in listOf(.1f, .9f)) {
            still("tail-${index++}", crossPose(moves), emptyList(), phase)
        }

        still("fruits", straight((10 downTo 1).map { GridPoint(it, 8) }),
            Fruit.entries.mapIndexed { at, fruit -> answerFruit(GridPoint(2 + at * 3, 8), fruit) } +
                Fruit.entries.mapIndexed { at, fruit -> answerFruit(GridPoint(2 + at * 3, 4), fruit) } +
                // The top corner, where the enlarged leaf reaches past the grid.
                answerFruit(GridPoint(0, 0), Fruit.APPLE), 0f)
        still("head-over-fruit", straight((6 downTo 2).map { GridPoint(it, 8) }),
            listOf(answerFruit(GridPoint(7, 8), Fruit.ORANGE)), .5f)
        still("classic-apple", straight((7 downTo 2).map { GridPoint(it, 8) }),
            listOf(RenderApple(GridPoint(3, 3)), RenderApple(GridPoint(4, 8)), RenderApple(GridPoint(0, 0))), 0f)
    }

    /**
     * Twelve cells with one right-angle crossing at (5,8): right along row 8, a small loop, then down
     * column 5. [moves] further moves go down, which draws the tail towards the crossing.
     */
    private fun crossPose(moves: Int): SnakeRenderPose {
        val tailFirst = listOf(2 to 8, 3 to 8, 4 to 8, 5 to 8, 6 to 8, 7 to 8, 7 to 7, 6 to 7, 5 to 7,
            5 to 8, 5 to 9, 5 to 10).map { GridPoint(it.first, it.second) }
        var history = RenderHistoryReducer.reset(1, phone, tailFirst.asReversed())
        var head = tailFirst.last()
        fun down() = PlannedMove(Direction.DOWN, phone.neighbor(head, Direction.DOWN), false, false)
        repeat(moves) {
            val move = down()
            history = RenderHistoryReducer.commit(history, move)
            head = move.destination
        }
        return SnakeRenderPose(history, Direction.DOWN, down(), false)
    }

    private fun coursePose(course: String, cells: Int): SnakeRenderPose {
        val body = crossingSnake(course, phone, cells)
        val next = crossingCourse(course, phone)(cells)
        fun step(from: GridPoint, to: GridPoint) = Direction.entries.single { phone.neighbor(from, it) == to }
        return SnakeRenderPose(RenderHistoryReducer.reset(1, phone, body), step(body[1], body[0]),
            PlannedMove(step(body[0], next), next, false, false), false)
    }

    /** A straight body heading right, with its next move planned. */
    private fun straight(cells: List<GridPoint>) = SnakeRenderPose(RenderHistoryReducer.reset(1, phone, cells),
        Direction.RIGHT, PlannedMove(Direction.RIGHT, phone.neighbor(cells.first(), Direction.RIGHT), false, false),
        false)

    private fun renderers() = if (Build.VERSION.SDK_INT >= 29) listOf(true, false) else listOf(false)

    private fun name(mesh: Boolean) = if (mesh) "mesh" else "reference"

    /** Draws the board with the renderer that the intent picks, and returns what reached the screen. */
    private fun show(pose: SnakeRenderPose, apples: List<RenderApple>, phase: Float, mesh: Boolean,
        description: String? = null, fruitWeight: Boolean = true): Bitmap {
        if (!hosted) {
            hosted = true
            rule.activity.setContent {
                val current = scene.value ?: return@setContent
                key(current.id) {
                    val intent = remember {
                        Intent().putExtra(MESH_WORK_EXTRA, true).apply {
                            if (!current.mesh) {
                                putExtra(RENDERER_MODE_EXTRA, "reference").putExtra(RENDERER_RUN_EXTRA, "T027-board")
                            }
                        }
                    }
                    WithClassicRendererExperiment(intent) {
                        CompositionLocalProvider(LocalClassicMeshObserver provides { drawn = it },
                            LocalBoardEffects provides BoardEffects(fruitWeight = current.fruitWeight)) {
                            SnakeMathTheme {
                                GameBoard(current.pose, current.apples, { current.phase },
                                    Modifier.size(328.dp, 428.dp).testTag("mdasBoard"),
                                    classicRunning = true, description = current.description)
                            }
                        }
                    }
                }
            }
        }
        rule.runOnIdle {
            drawn = null
            scene.value = Scene(++shown, pose, apples, phase, mesh, description, fruitWeight)
        }
        rule.waitForIdle()
        val started = SystemClock.elapsedRealtime()
        return capture().also {
            Log.i("MdasBoardTest", "captured ${name(mesh)} ${pose.history.visits.size} visits in " +
                "${SystemClock.elapsedRealtime() - started} ms")
        }
    }

    private fun layout(image: Bitmap): BoardLayout {
        val density = rule.activity.resources.displayMetrics.density.toDouble()
        return checkNotNull(fitBoard(phone, image.width.toDouble(), image.height.toDouble(), 6 * density, 8 * density))
    }

    private fun pixels(origin: Double, from: Double, to: Double, cellPx: Double) =
        (origin + from * cellPx).roundToInt().coerceAtLeast(0) until (origin + to * cellPx).roundToInt()

    /**
     * A long snake can exceed captureToImage's time limit, so copy the window after its frame commits.
     * The reference renderer takes several seconds for one frame of a 96-cell wrapping snake on the
     * emulator, and the redraw asked for here waits behind the first, hence the long wait.
     */
    private fun capture(): Bitmap {
        val bounds = rule.onNodeWithTag("mdasBoard").fetchSemanticsNode().boundsInWindow
        val region = Rect(bounds.left.roundToInt(), bounds.top.roundToInt(),
            bounds.right.roundToInt(), bounds.bottom.roundToInt())
        val bitmap = Bitmap.createBitmap(region.width(), region.height(), Bitmap.Config.ARGB_8888)
        val window = rule.activity.window
        val committed = CountDownLatch(1)
        rule.runOnIdle {
            window.decorView.viewTreeObserver.registerFrameCommitCallback { committed.countDown() }
            window.decorView.invalidate()
        }
        assertTrue("frame commit", committed.await(60, TimeUnit.SECONDS))
        val copied = CountDownLatch(1)
        var result = -1
        PixelCopy.request(window, region, bitmap, {
            result = it
            copied.countDown()
        }, Handler(Looper.getMainLooper()))
        assertTrue("pixel copy", copied.await(60, TimeUnit.SECONDS))
        assertEquals(PixelCopy.SUCCESS, result)
        return bitmap
    }
}
