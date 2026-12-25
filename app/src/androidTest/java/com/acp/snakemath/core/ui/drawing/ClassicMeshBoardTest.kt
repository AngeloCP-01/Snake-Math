package com.acp.snakemath.core.ui.drawing

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.os.Build
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalDensity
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
import com.acp.snakemath.core.model.SnakeSkin
import com.acp.snakemath.core.ui.theme.GameDrawingTokens
import com.acp.snakemath.core.ui.theme.SnakeMathTheme
import com.acp.snakemath.feature.classic.ClassicRendererReplayCourse
import com.acp.snakemath.testutil.captureWindow
import java.io.File
import kotlin.math.roundToInt
import kotlin.math.abs
import kotlin.math.hypot
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

class ClassicMeshBoardTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private val FIELD = 0xFF023E21.toInt()
    // For each screen pixel of body edge. Ordinary play differs in 11 pixels on 13,000 of edge.
    private val LARGE_PER_EDGE_PIXEL = .002

    @Test fun fourCopiesUseBatchedShading() {
        compareWithReference(densePose(50), ClassicRendererReplayCourse.TWO_AXIS_WRAP.apple, 4, "head50")
    }

    @Test fun longWrappingSnakeMatchesReference() {
        compareWithReference(wrapPose(96, firstRow = 12), GridPoint(6, 8), 18, "wrap96", longSnake = true)
    }

    @Test fun berryMatchesReference() = skinMatchesReference(SnakeSkin.BERRY)
    @Test fun tigerMatchesReference() = skinMatchesReference(SnakeSkin.TIGER)
    @Test fun lollyMatchesReference() = skinMatchesReference(SnakeSkin.LOLLY)
    @Test fun coralMatchesReference() = skinMatchesReference(SnakeSkin.CORAL)
    @Test fun galaxyMatchesReference() = skinMatchesReference(SnakeSkin.GALAXY)

    /** The long wrapping snake, whose marks lie on both ends, in turns and across every edge. */
    private fun skinMatchesReference(skin: SnakeSkin) {
        SkinHeads.of(rule.activity.resources, skin)
        compareWithReference(wrapPose(96, firstRow = 12), GridPoint(6, 8), 18, "wrap96-${skin.id}",
            longSnake = true, skin = skin)
    }

    /**
     * Where a patterned snake crosses itself, the marks of the part nearer the head stay on top: along the
     * upright stretch through the crossing, marks show where they do on a snake too short to lie under it,
     * and nowhere else. Only marks are compared: the two bodies' shading runs together at a crossing, as
     * LEAFY's does. The head is tried in three places, which moves the marks of the stretch below.
     */
    @Test fun marksNearerTheHeadStayOnTopAtACrossing() {
        assumeTrue(Build.VERSION.SDK_INT >= 29)
        val board = BoardSize(12, 16)
        // Right along row 5, down, back left and up through row 5.
        val path = listOf(2 to 5, 3 to 5, 4 to 5, 5 to 5, 6 to 5, 6 to 6, 6 to 7, 5 to 7, 4 to 7, 4 to 6,
            4 to 5, 4 to 4, 4 to 3, 4 to 2).map { GridPoint(it.first, it.second) }
        val heads = listOf(path, path + GridPoint(4, 1), path + GridPoint(4, 1) + GridPoint(4, 0))
        fun pose(cells: List<GridPoint>) = SnakeRenderPose(
            RenderHistoryReducer.reset(1, board, cells.asReversed()), Direction.UP,
            PlannedMove(Direction.UP, board.neighbor(cells.last(), Direction.UP), false, false), false)
        val shown = mutableStateOf(SnakeSkin.BERRY to pose(path))
        var strip = android.graphics.Rect()
        val modes = mutableSetOf<String>()
        setOrdinaryContent({ modes.add(it.effectiveMode) }) {
            val dims = SnakeMathTheme.dimens
            with(LocalDensity.current) {
                val layout = checkNotNull(fitBoard(board, 268.dp.roundToPx().toDouble(),
                    348.dp.roundToPx().toDouble(), dims.boardFrame.toPx().toDouble(),
                    dims.boardClearance.toPx().toDouble()))
                fun x(cells: Double) = (layout.playable.left + cells * layout.cellPx).roundToInt()
                fun y(cells: Double) = (layout.playable.top + cells * layout.cellPx).roundToInt()
                strip = android.graphics.Rect(x(4.25), y(5.0), x(4.75), y(6.0))
            }
            val (skin, pose) = shown.value
            GameBoard(pose, emptyList(), { 0f }, Modifier.size(268.dp, 348.dp).testTag("meshBoard"),
                classicRunning = true, skin = skin)
        }
        val failures = mutableListOf<String>()
        for (skin in SnakeSkin.entries - SnakeSkin.LEAFY) {
            SkinHeads.of(rule.activity.resources, skin)
            val look = SkinLook.of(skin)
            val body = look.ribbons + look.base
            fun marked(color: Int) = body.all { shade ->
                listOf(0, 8, 16).maxOf { abs((color shr it and 255) - (shade shr it and 255)) } > 30
            }
            for ((place, cells) in heads.withIndex()) {
                rule.runOnIdle { shown.value = skin to pose(cells) }
                val crossing = capture()
                rule.runOnIdle { shown.value = skin to pose(cells.drop(5)) }
                val alone = capture()
                var different = 0
                for (y in strip.top until strip.bottom) for (x in strip.left until strip.right) {
                    if (marked(crossing.getPixel(x, y)) != marked(alone.getPixel(x, y))) different++
                }
                val pixels = strip.width() * strip.height()
                if (place == 0) save(crossing, File(folder(), "crossing-${skin.id}.png"))
                android.util.Log.i("SM.crossing", "$skin head $place: $different of $pixels")
                if (different > pixels / 200) failures.add("$skin head $place: $different of $pixels pixels differ")
            }
        }
        rule.runOnIdle { assertEquals("ordinary play's renderer", setOf("canvas_mesh"), modes) }
        assertEquals(emptyList<String>(), failures)
    }

    /**
     * A board as a launch without renderer extras draws it, which on API 29 and newer is the mesh. Content
     * set without this gets the reference renderer, in a test only.
     */
    private fun setOrdinaryContent(observer: (ClassicMeshWork) -> Unit, content: @Composable () -> Unit) {
        rule.activity.setContent {
            WithClassicRendererExperiment(Intent().putExtra(MESH_WORK_EXTRA, true)) {
                CompositionLocalProvider(LocalClassicMeshObserver provides observer) {
                    SnakeMathTheme(content = content)
                }
            }
        }
    }

    private fun folder() = File(rule.activity.filesDir, "t041").apply { mkdirs() }

    /** Every snake in two turns, the five bought ones across an edge, and two of them across themselves. */
    @Test fun screenshotsOfTheSnakes() {
        val small = BoardSize(6, 5)
        fun pose(board: BoardSize, vararg cells: Pair<Int, Int>): SnakeRenderPose {
            val body = cells.map { GridPoint(it.first, it.second) }
            val heading = Direction.entries.single { board.neighbor(body[1], it) == body[0] }
            return SnakeRenderPose(RenderHistoryReducer.reset(1, board, body), heading,
                PlannedMove(heading, board.neighbor(body[0], heading), false, false), false)
        }
        val turns = pose(small, 4 to 1, 3 to 1, 2 to 1, 2 to 2, 2 to 3, 1 to 3, 0 to 3)
        val edge = pose(small, 1 to 2, 0 to 2, 5 to 2, 4 to 2, 4 to 3, 3 to 3, 2 to 3)
        val cross = pose(small, 2 to 0, 2 to 1, 2 to 2, 2 to 3, 3 to 3, 4 to 3, 4 to 2, 3 to 2, 2 to 2, 1 to 2,
            0 to 2)
        val shown = mutableStateOf(SnakeSkin.entries.map { it to turns })
        SnakeSkin.entries.forEach { SkinHeads.of(rule.activity.resources, it) }
        val modes = mutableSetOf<String>()
        setOrdinaryContent({ modes.add(it.effectiveMode) }) {
            Column(Modifier.testTag("snakes")) {
                for (row in shown.value.chunked(2)) Row {
                    for ((skin, pose) in row) {
                        key(skin) {
                            GameBoard(pose, emptyList(), { .4f }, Modifier.size(190.dp, 165.dp),
                                classicRunning = true, skin = skin)
                        }
                    }
                }
            }
        }
        fun keep(name: String) = save(rule.captureWindow(rule.onNodeWithTag("snakes")), File(folder(), "$name.png"))
        keep("snakes-turns")
        rule.runOnIdle { shown.value = (SnakeSkin.entries - SnakeSkin.LEAFY).map { it to edge } }
        keep("snakes-edge")
        rule.runOnIdle { shown.value = SnakeSkin.entries.map { it to cross } }
        keep("snakes-crossing")
        rule.runOnIdle { assertEquals("ordinary play's renderer", setOf("canvas_mesh"), modes) }
    }

    /**
     * The long snake's differences are along its edges, so its limit follows the length of edge on the
     * board (ISS-029). It also checks ordinary play, which draws culled copies with a soft edge.
     *
     * A patterned [skin] keeps that limit but judges a pixel differently. The same half-covered edge row is
     * a much bigger step for a red or purple body on green grass than for LEAFY's green one, so there a
     * pixel counts only if it is also unlike everything the reference has within one pixel of it: a blend of
     * its neighbours is an edge drawn a little differently, anything else is something missing or moved.
     */
    private fun compareWithReference(pose: SnakeRenderPose, apple: GridPoint, copies: Int, name: String,
        longSnake: Boolean = false, skin: SnakeSkin = SnakeSkin.LEAFY) {
        assumeTrue(Build.VERSION.SDK_INT >= 29)
        // Null is a launch without extras, which is ordinary play.
        val selected = mutableStateOf<String?>("reference")
        val work = mutableListOf<ClassicMeshWork>()
        var cellPx = 0.0
        rule.activity.setContent {
            val intent = selected.value?.let {
                Intent().putExtra(RENDERER_MODE_EXTRA, it).putExtra(RENDERER_RUN_EXTRA, "T020-board")
            } ?: Intent()
            WithClassicRendererExperiment(intent.putExtra(MESH_WORK_EXTRA, true)) {
                CompositionLocalProvider(LocalClassicMeshObserver provides { work.add(it); Unit }) {
                    SnakeMathTheme {
                        val dims = SnakeMathTheme.dimens
                        with(LocalDensity.current) {
                            cellPx = checkNotNull(fitBoard(pose.history.board, 268.dp.roundToPx().toDouble(),
                                348.dp.roundToPx().toDouble(), dims.boardFrame.toPx().toDouble(),
                                dims.boardClearance.toPx().toDouble())).cellPx.toDouble()
                        }
                        GameBoard(pose, listOf(RenderApple(apple)), { 0f },
                            Modifier.size(268.dp, 348.dp).testTag("meshBoard"), classicRunning = true, skin = skin)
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
        val limit = if (longSnake) visibleEdgePixels(pose, cellPx) * LARGE_PER_EDGE_PIXEL
            else reference.width * reference.height / 1000.0
        val edges = skin != SnakeSkin.LEAFY
        assertClose(reference, candidate, limit, name, "mesh", edges)
        if (!longSnake) return
        rule.runOnIdle { selected.value = null }
        val ordinary = capture()
        rule.runOnIdle {
            val mesh = work.last()
            assertEquals("canvas_mesh", mesh.effectiveMode)
            assertEquals(control.copies, mesh.copies)
            assertTrue(mesh.culled > 0)
        }
        assertClose(reference, ordinary, limit, name, "ordinary", edges)
    }

    private fun assertClose(reference: Bitmap, candidate: Bitmap, limit: Double, name: String, kind: String,
        betweenNeighbours: Boolean = false) {
        val folder = File(rule.activity.filesDir, "t020/visual").apply { mkdirs() }
        save(reference, File(folder, "$name-reference.png"))
        save(candidate, File(folder, "$name-$kind.png"))
        val difference = Bitmap.createBitmap(reference.width, reference.height, Bitmap.Config.ARGB_8888)
        var large = 0
        var unlike = 0
        val histogram = IntArray(256)
        for (y in 0 until reference.height) for (x in 0 until reference.width) {
            val a = reference.getPixel(x, y)
            val b = candidate.getPixel(x, y)
            val delta = listOf(0, 8, 16).maxOf { abs((a shr it and 255) - (b shr it and 255)) }
            histogram[delta]++
            if (delta > 20) {
                large++
                if (betweenNeighbours && !isBlendOfNeighbours(reference, x, y, b)) unlike++
            }
            val level = (delta * 8).coerceAtMost(255)
            difference.setPixel(x, y, 0xff000000.toInt() or (level shl 16) or (level shl 8) or level)
        }
        save(difference, File(folder, "$name-$kind-difference-x8.png"))
        val counted = if (betweenNeighbours) unlike else large
        val told = if (betweenNeighbours) " unlikeNeighbours=$unlike" else ""
        File(folder, "$name-$kind-count.txt").writeText("$name $kind large=$large$told limit=${limit.toInt()}" +
            listOf(4, 8, 12, 16, 30).joinToString("") { at -> " over$at=${histogram.drop(at + 1).sum()}" } +
            " max=${histogram.indexOfLast { it > 0 }}\n")
        assertTrue("$name $kind: large differences at $counted pixels, limit $limit", counted < limit)
    }

    /** True if each channel of [color] lies, give or take 20, in the range [picture] has around the pixel. */
    private fun isBlendOfNeighbours(picture: Bitmap, x: Int, y: Int, color: Int): Boolean {
        val around = buildList {
            for (j in maxOf(y - 1, 0)..minOf(y + 1, picture.height - 1)) {
                for (i in maxOf(x - 1, 0)..minOf(x + 1, picture.width - 1)) add(picture.getPixel(i, j))
            }
        }
        return listOf(0, 8, 16).all { shift ->
            val values = around.map { it shr shift and 255 }
            (color shr shift and 255) in values.min() - 20..values.max() + 20
        }
    }

    /** Screen pixels of the body's two sides that show on the board, over all copies. */
    private fun visibleEdgePixels(pose: SnakeRenderPose, cellPx: Double): Double {
        val board = pose.history.board
        val geometry = buildSnakeGeometry(pose, 0f)
        val frame = SnakeBodySections(pose).at(geometry)
        val points = geometry.samples.map { it.point }
        val copies = wrapTranslations(BoardRect(points.minOf { it.x }, points.minOf { it.y },
            points.maxOf { it.x }, points.maxOf { it.y }).expanded(1.0), board)
        var cells = 0.0
        for (part in listOf(frame.tail, frame.middle, frame.head)) for ((a, b) in part.zipWithNext()) {
            for (side in listOf(-1, 1)) {
                val ax = a.point.x + side * a.normal.x * a.radius
                val ay = a.point.y + side * a.normal.y * a.radius
                val bx = b.point.x + side * b.normal.x * b.radius
                val by = b.point.y + side * b.normal.y * b.radius
                cells += hypot(bx - ax, by - ay) * copies.count {
                    (ax + bx) / 2 + it.x in 0.0..board.columns.toDouble() &&
                        (ay + by) / 2 + it.y in 0.0..board.rows.toDouble()
                }
            }
        }
        return cells * cellPx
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
                            mesh.shadows(canvas, copies, board, cell.toDouble())
                            mesh.bodies(canvas, copies, board, cell.toDouble())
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
            case("cross-interior96", crossingPose("interior", 96)),
            case("cross-wrap96", crossingPose("wrap", 96)),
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
                // What the shadows receive: whole for every copy, bounds-checked whole, and culled.
                val (every, boundsOnly, pieces) = rule.runOnIdle {
                    listOf(false to false, true to false, true to true).map { (bounded, cull) ->
                        val mesh = ClassicMeshDrawing(pose, checkNotNull(art), "canvas_mesh", cull)
                        mesh.boundedCopies = bounded
                        mesh.prepare(at, null)
                        val length = outlineLength(mesh, pose.history.board, cellPx)
                        // Culled copies must submit no path at all; whole copies still do.
                        val paths = pathCalls(mesh, pose.history.board, cellPx)
                        if (bounded && cull) {
                            if (paths != 0) failures.add("$name at $at: culled copies make $paths path calls")
                        } else if (paths == 0) failures.add("$name at $at: whole copies made no path call")
                        length
                    }
                }
                val one = every / all.copies
                receipt.appendText("$name,$at,$pixels,$different,$large,$blocks,${all.copies},${all.bases}," +
                    "${culled.bases},${one.roundToInt()},${boundsOnly.roundToInt()},${pieces.roundToInt()}\n")
                // Where the snake crosses itself inside the board the upper part's edge is now smooth, which
                // the whole copies' outline is not, so that count is only recorded.
                if (large >= pixels / 1000 && name != "cross-interior96") {
                    failures.add("$name at $at: $large large differences")
                }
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

    @Test fun cellSizeChangeRebuildsTheSoftEdge() {
        assumeTrue(Build.VERSION.SDK_INT >= 29)
        rule.runOnIdle {
            val pose = wrapPose(32, firstRow = 15)
            val head = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
            val mesh = ClassicMeshDrawing(pose, head, "canvas_mesh", cullCopies = true)
            mesh.boundedCopies = true
            mesh.prepare(.5f, null)
            val board = pose.history.board
            for (cellPx in listOf(40.0, 80.0, 40.0)) {
                val recorder = Recorder()
                mesh.shadows(recorder, wrapTranslations(mesh.artBounds(), board), board, cellPx)
                // Half a pixel beyond the body on each side.
                assertEquals("widest section at $cellPx",
                    (GameDrawingTokens.BODY_WIDTH + 1 / cellPx).toFloat(), recorder.widest, 1e-4f)
            }
        }
    }

    /** Total contour length the shadows submit for one frame: paths, or both outer sides of a strip. */
    private fun outlineLength(mesh: ClassicMeshDrawing, board: BoardSize, cellPx: Double): Double {
        val recorder = Recorder()
        mesh.shadows(recorder, wrapTranslations(mesh.artBounds(), board), board, cellPx)
        return recorder.length
    }

    /** The drawPath and clipPath calls of one frame's shadows and bodies. */
    private fun pathCalls(mesh: ClassicMeshDrawing, board: BoardSize, cellPx: Double): Int {
        val recorder = Recorder()
        val copies = wrapTranslations(mesh.artBounds(), board)
        mesh.shadows(recorder, copies, board, cellPx)
        mesh.bodies(recorder, copies, board, cellPx)
        return recorder.paths
    }

    /** A software canvas that notes what the body drawing submits. */
    private class Recorder : Canvas(Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)) {
        var paths = 0
        var length = 0.0
        var widest = 0f

        override fun drawPath(path: Path, paint: Paint) {
            paths++
            val contours = PathMeasure(path, false)
            do length += contours.length
            while (contours.nextContour())
        }

        override fun clipPath(path: Path): Boolean {
            paths++
            return true
        }

        override fun drawVertices(mode: Canvas.VertexMode, vertexCount: Int, verts: FloatArray, vertOffset: Int,
            texs: FloatArray?, texOffset: Int, colors: IntArray?, colorOffset: Int, indices: ShortArray?,
            indexOffset: Int, indexCount: Int, paint: Paint) {
            // The first triangle's last corner is the first point of the next section.
            val points = checkNotNull(indices)[indexOffset + 2].toInt()
            val stride = points * 2
            val intervals = indexCount / ((points - 1) * 6)
            check(vertexCount == (intervals + 1) * stride) { "$vertexCount values for $intervals intervals" }
            fun distance(a: Int, b: Int) = hypot(verts[b] - verts[a], verts[b + 1] - verts[a + 1])
            for (section in 0..intervals) {
                val first = vertOffset + section * stride
                widest = maxOf(widest, distance(first, first + stride - 2))
                if (section == intervals) continue
                length += distance(first, first + stride) + distance(first + stride - 2, first + 2 * stride - 2)
            }
        }
    }

    /** The courses of the pictures: the body crosses itself, and on "wrap" every edge too. */
    private fun crossingPose(course: String, length: Int): SnakeRenderPose {
        val board = BoardSize(12, 16)
        val body = crossingSnake(course, board, length)
        val next = crossingCourse(course, board)(length)
        fun step(from: GridPoint, to: GridPoint) = Direction.entries.single { board.neighbor(from, it) == to }
        return SnakeRenderPose(RenderHistoryReducer.reset(1, board, body), step(body[1], body[0]),
            PlannedMove(step(body[0], next), next, false, false), false)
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


    private fun capture() = rule.captureWindow(rule.onNodeWithTag("meshBoard"))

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
