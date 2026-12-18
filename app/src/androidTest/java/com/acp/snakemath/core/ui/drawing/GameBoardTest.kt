package com.acp.snakemath.core.ui.drawing

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import com.acp.snakemath.app.MainActivity
import com.acp.snakemath.core.model.*
import com.acp.snakemath.core.ui.theme.SnakeMathTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class GameBoardTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private val board = BoardSize(12, 16)
    private fun pose(cells: List<GridPoint>, direction: Direction = Direction.RIGHT) = SnakeRenderPose(
        RenderHistoryReducer.reset(1, board, cells), direction, null, false)
    private fun show(pose: SnakeRenderPose, apples: List<RenderApple>, phase: Float = 0f) {
        rule.activity.setContent { SnakeMathTheme {
            GameBoard(pose, apples, { phase }, Modifier.size(268.dp, 348.dp).testTag("board"))
        } }
        rule.waitForIdle()
    }
    private fun pixel(cellX: Double, cellY: Double): Color {
        val pixels = rule.onNodeWithTag("board").captureToImage().toPixelMap()
        val scale = pixels.width / 268.0
        return pixels[((14 + cellX * 20) * scale).toInt(), ((14 + cellY * 20) * scale).toInt()]
    }
    @Test fun wrapWorkCountsActualSubmissionsOnlyOnOptedInClassicBoard() {
        val cases = listOf(
            Triple(true, true, 1),
            Triple(true, true, 2),
            Triple(false, true, 1),
            Triple(true, false, 2),
        )
        for ((optedIn, classic, expectedCopies) in cases) {
            val observed = mutableListOf<WrapDrawWork>()
            val intent = android.content.Intent()
                .putExtra(RENDERER_MODE_EXTRA, "reference")
                .putExtra(RENDERER_RUN_EXTRA, "board-count-test")
                .putExtra(WRAP_WORK_EXTRA, optedIn)
            val cells = if (expectedCopies == 1) (6 downTo 3).map { GridPoint(it, 8) }
                else listOf(0, 11, 10, 9).map { GridPoint(it, 8) }
            rule.activity.setContent {
                WithClassicRendererExperiment(intent) {
                    CompositionLocalProvider(LocalWrapWorkObserver provides { observed.add(it); Unit }) {
                        SnakeMathTheme {
                            GameBoard(pose(cells), emptyList(), { 0f },
                                Modifier.size(268.dp, 348.dp), classicRunning = true.takeIf { classic })
                        }
                    }
                }
            }
            rule.waitForIdle()
            rule.runOnIdle {
                if (optedIn && classic) {
                    assertTrue(observed.isNotEmpty())
                    assertEquals(observed.size, observed.map { it.id }.distinct().size)
                    for (work in observed) {
                        // Four straight cells give four spot slots at the reference spacing.
                        assertEquals(expectedCopies * 4, work.spotSamples)
                        assertEquals(expectedCopies * 4, work.spotDraws)
                        assertEquals(expectedCopies, work.headPlacements)
                        assertEquals(expectedCopies, work.headDraws)
                        assertEquals(expectedCopies, work.shadows)
                        assertEquals(expectedCopies, work.bases)
                        assertEquals(expectedCopies * 56, work.ribbons)
                    }
                } else {
                    assertTrue(observed.isEmpty())
                }
            }
        }
    }

    @Test fun threeCellPoseKeepsContinuousJoinsAcrossDirectionsAndWraps() {
        // Both board inputs on this host; a synthetic 20x16 board is not a
        // physical tablet/device classification check.
        for (columns in listOf(12, 20)) {
            val profile = BoardSize(columns, 16)
            for (heading in Direction.entries) {
                val head = GridPoint(columns / 2, 8)
                val straight = (0..2).map { GridPoint(head.x - heading.dx * it, head.y - heading.dy * it) }
                val edgeHead = when (heading) {
                    Direction.RIGHT -> GridPoint(columns - 1, 8)
                    Direction.LEFT -> GridPoint(0, 8)
                    Direction.UP -> GridPoint(columns / 2, 0)
                    Direction.DOWN -> GridPoint(columns / 2, 15)
                }
                val edge = (0..2).map { GridPoint(edgeHead.x - heading.dx * it, edgeHead.y - heading.dy * it) }
                val turn = if (heading.dx == 0) Direction.RIGHT else Direction.UP
                val scenarios = listOf(
                    Triple(straight, heading, false), Triple(straight, turn, false),
                    Triple(straight, turn, true), Triple(edge, heading, false))
                for ((scene, scenario) in scenarios.withIndex()) {
                    val (cells, direction, grows) = scenario
                    val history = RenderHistoryReducer.reset(11, profile, cells)
                    val pose = SnakeRenderPose(history, heading,
                        PlannedMove(direction, profile.neighbor(cells.first(), direction), grows, false),
                        direction == heading)
                    for (fraction in listOf(0f, .35f, 1f)) {
                        show(pose, emptyList(), fraction)
                        val image = rule.onNodeWithTag("board").captureToImage()
                        val pixels = image.toPixelMap()
                        val output = java.io.File(rule.activity.filesDir, "t011").apply { mkdirs() }
                        java.io.File(output, "three-$columns-${heading.name}-$scene-${(fraction * 100).toInt()}.png")
                            .outputStream().use { stream ->
                                assertTrue(image.asAndroidBitmap().compress(android.graphics.Bitmap.CompressFormat.PNG, 100, stream))
                            }
                        val density = rule.activity.resources.displayMetrics.density.toDouble()
                        val layout = fitBoard(profile, pixels.width.toDouble(), pixels.height.toDouble(),
                            6 * density, 8 * density)!!
                        val geometry = buildSnakeGeometry(pose, fraction)
                        // Check the centerline from visible tail through body/neck.
                        // Wrap coordinates independently; no across-board diagonal.
                        var distance = geometry.tailDistance + .20
                        while (distance < geometry.headDistance - .40) {
                            val point = sampleRoute(geometry, distance).point
                            val x = ((point.x % columns) + columns) % columns
                            val y = ((point.y % 16) + 16) % 16
                            val px = (layout.playable.left + x * layout.cellPx).toInt().coerceIn(1, pixels.width-2)
                            val py = (layout.playable.top + y * layout.cellPx).toInt().coerceIn(1, pixels.height-2)
                            val visible = (-1..1).any { dx -> (-1..1).any { dy ->
                                val color = pixels[px+dx, py+dy]
                                color.green > .35f && color.green > color.red
                            } }
                            assertTrue("Continuous $columns $heading/$direction grow=$grows f=$fraction d=$distance", visible)
                            distance += .12
                        }
                        val middle = pixels[(layout.playable.left + columns * .15 * layout.cellPx).toInt(),
                            (layout.playable.top + 3.5 * layout.cellPx).toInt()]
                        assertTrue("No diagonal wrap shortcut", middle.green < .35f)
                    }
                }
            }
        }
    }
    @Test fun allFourCornerApplesRemainInsideFullRectangularClip() {
        show(pose(listOf(GridPoint(5, 8), GridPoint(4, 8))),
            listOf(GridPoint(0, 0), GridPoint(11, 0), GridPoint(0, 15), GridPoint(11, 15)).map { RenderApple(it) })
        for ((x, y) in listOf(0 to 0, 11 to 0, 0 to 15, 11 to 15)) {
            val color = pixel(x + .5, y + .55)
            assertTrue("Corner apple $x,$y: $color", color.red > color.green * 1.7f)
        }
        val outside = pixel(-.2, 8.5)
        assertTrue("No apple/snake in clearance", outside.green > outside.red)
    }
    @Test fun applesCompositeAboveBodyAndHeadAboveApples() {
        val p = pose((8 downTo 2).map { GridPoint(it, 8) })
        show(p, listOf(RenderApple(GridPoint(5, 8)), RenderApple(GridPoint(8, 8))))
        val apple = pixel(5.5, 8.55)
        assertTrue(apple.red > apple.green * 1.7f)
        val neck = pixel(7.3, 8.5)
        assertTrue(neck.green > neck.red)
        // Opaque atlas face must obscure a substantial part of the apple at the head.
        val pixels = rule.onNodeWithTag("board").captureToImage().toPixelMap()
        val scale = pixels.width / 268.0
        var greenFace = 0
        for (y in 176..191) for (x in 181..190) {
            val color = pixels[(x * scale).toInt(), (y * scale).toInt()]
            if (color.green > color.red && color.green > .35f) greenFace++
        }
        assertTrue("Head painted after overlapping apple", greenFace > 10)
    }
    @Test fun translatedHeadAndTailCoverBothSidesWithoutMiddleShortcut() {
        val history = RenderHistoryReducer.reset(2, board,
            listOf(GridPoint(0, 8), GridPoint(11, 8), GridPoint(10, 8), GridPoint(9, 8)))
        val p = SnakeRenderPose(history, Direction.RIGHT,
            PlannedMove(Direction.RIGHT, GridPoint(1, 8), false, false), false)
        show(p, emptyList(), .5f)
        assertTrue(pixel(.55, 8.5).green > .35f)
        assertTrue(pixel(11.5, 8.5).green > .35f)
        assertTrue("No across-board shortcut", pixel(6.5, 8.5).green < .35f)
        // Full native frame contains no engine transition.
        assertEquals(3L, history.headOrdinal)
        assertEquals(4, history.visits.size)
    }
    @Test fun twoDigitFixtureLabelKeepsSeparateGlyphAdvances() {
        show(pose((8 downTo 2).map { GridPoint(it, 8) }), listOf(RenderApple(GridPoint(5, 8), "51")))
        val pixels = rule.onNodeWithTag("board").captureToImage().toPixelMap()
        val scale = pixels.width / 268.0
        val cell = 20 * scale
        val centerX = 124 * scale
        val centerY = 184 * scale
        var left = pixels.width; var right = -1
        for (y in (centerY - cell * .25).toInt()..(centerY + cell * .35).toInt()) {
            for (x in (centerX - cell * .4).toInt()..(centerX + cell * .4).toInt()) {
                val color = pixels[x, y]
                if (color.red > .7f && color.green > .65f && color.blue > .4f) {
                    left = minOf(left, x); right = maxOf(right, x)
                }
            }
        }
        val width = right - left + 1
        assertTrue("Two digits must span separate advances: ${width}px / $cell", width > cell * .28)
        assertTrue("Label fill must stay inside the apple: ${width}px / $cell", width < cell * .62)
    }
}
