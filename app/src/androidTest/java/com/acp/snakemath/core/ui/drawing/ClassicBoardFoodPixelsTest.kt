package com.acp.snakemath.core.ui.drawing

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.os.Build
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.acp.snakemath.app.MainActivity
import com.acp.snakemath.core.model.BoardTheme
import com.acp.snakemath.core.model.ClassicConfig
import com.acp.snakemath.core.model.Cricket
import com.acp.snakemath.core.model.CricketFacing
import com.acp.snakemath.core.model.Direction
import com.acp.snakemath.core.model.GridPoint
import com.acp.snakemath.core.model.PlannedMove
import com.acp.snakemath.core.model.SnakeSkin
import com.acp.snakemath.core.ui.theme.SnakeMathTheme
import com.acp.snakemath.testutil.captureWindow
import java.io.File
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

class ClassicBoardFoodPixelsTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private val board = ClassicConfig.phone().board
    private val foodCell = GridPoint(9, 4)
    private val center = GridPoint(6, 4)
    private val left = GridPoint(0, 7)
    private val right = GridPoint(board.columns - 1, 7)
    private val bottom = GridPoint(8, board.rows - 1)
    private val apex = GridPoint(3, 0)

    private data class Colors(val spoken: String, val food: Int, val critter: Int, val detail: Int)

    private val colors = mapOf(
        BoardTheme.GRASS to Colors("apple", 0xD83D26, 0xE3BD59, 0x64402A),
        BoardTheme.DESERT to Colors("orange", 0xF28A1B, 0x74C247, 0xF7C62B),
        BoardTheme.SNOW to Colors("carrot", 0xF5862A, 0x5CC24A, 0xDDF3AE),
        BoardTheme.NIGHT to Colors("green apple", 0x86CC33, 0xFFE94F, 0xE8694A),
        BoardTheme.CANDY to Colors("candy", 0x3CC8EE, 0xE8402F, 0xFF9A76),
        BoardTheme.STONE to Colors("dragon fruit", 0xE83E8C, 0xE8743B, 0xF3DDA6),
    )

    private data class Frame(val theme: BoardTheme, val pose: SnakeRenderPose, val phase: Float,
        val fruits: List<RenderApple>, val ambient: ClassicAmbientBoard?, val skin: SnakeSkin = SnakeSkin.LEAFY)

    private val phase = mutableStateOf<Frame?>(null)
    private lateinit var layout: BoardLayout
    private var drawn: ClassicMeshWork? = null

    @Test fun referenceShowsEveryPairAndFullCrittersAtTheEdges() = pairsAndEdges("reference")

    @Test fun meshShowsEveryPairAndFullCrittersAtTheEdges() {
        assumeTrue(Build.VERSION.SDK_INT >= 29)
        pairsAndEdges("canvas_mesh")
    }

    private fun pairsAndEdges(mode: String) {
        setBoard(mode)
        val critters = listOf(
            Cricket(1, center, hopStep = 2), Cricket(2, left, hopStep = 2, facing = CricketFacing.LEFT),
            Cricket(3, right, hopStep = 2), Cricket(4, bottom, hopStep = 2),
            Cricket(5, apex, hopStep = 1),
        )
        val ambient = ClassicAmbientBoard(critters.map { ClassicCricketHop(it) })
        val foodEdges = listOf(GridPoint(5, 0), GridPoint(0, 4), GridPoint(board.columns - 1, 4),
            GridPoint(5, board.rows - 1))
        val food = (listOf(foodCell) + foodEdges).map { RenderApple(it) }
        for ((theme, expected) in colors) {
            val image = show(Frame(theme, pose(4, 11, theme.ordinal.toLong()), 0f, food, ambient))
            rule.onNodeWithContentDescription("Snake game board. Food: ${expected.spoken}").assertIsDisplayed()
            assertRenderer(mode)
            val foodPixels = count(image, foodCell, expected.food)
            assertTrue("$theme food", foodPixels >= 12)
            for (edge in foodEdges) {
                val visible = count(image, edge, expected.food)
                assertTrue("$theme food at $edge: $visible of $foodPixels", visible >= foodPixels * 4 / 5)
            }
            for (color in listOf(expected.critter, expected.detail)) {
                val resting = count(image, center, color)
                assertTrue("$theme interior ${color.toString(16)}: $resting", resting >= 3)
                for (edge in listOf(left, right, bottom, apex)) {
                    val visible = count(image, edge, color)
                    assertTrue("$theme at $edge: $visible of $resting", visible >= maxOf(2, resting * 4 / 5))
                }
            }
        }
        val snow = show(Frame(BoardTheme.SNOW, pose(4, 11, 7), 0f,
            listOf(RenderApple(foodCell)), ClassicAmbientBoard(emptyList())))
        rule.onNodeWithContentDescription("Snake game board. Food: carrot").assertIsDisplayed()
        assertTrue("Classic food before any critters spawn", count(snow, foodCell, 0xF5862A) >= 12)
    }

    @Test fun referenceDrawsMovingCrittersAndGroundedCrawlers() = movingCritters("reference")

    @Test fun meshDrawsMovingCrittersAndGroundedCrawlers() {
        assumeTrue(Build.VERSION.SDK_INT >= 29)
        movingCritters("canvas_mesh")
    }

    private fun movingCritters(mode: String) {
        setBoard(mode)
        val ambient = stillHop(center, center, step = 0)
        val feet = mapOf(BoardTheme.DESERT to 0x4B8C2B, BoardTheme.CANDY to 0xFF9A76,
            BoardTheme.STONE to 0xF3DDA6)
        for ((theme, expected) in colors) {
            val snake = pose(4, 11, theme.ordinal.toLong()).copy(plannedMove = null)
            val start = Frame(theme, snake, 0f, emptyList(), ambient)
            val before = show(start)
            val halfway = start.copy(phase = .55f)
            val moved = show(halfway)
            assertRenderer(mode)
            assertTrue("$theme first pose", count(before, center, expected.critter) >= 3)
            assertTrue("$theme moving pose", count(moved, center, expected.critter) >= 3)
            val pixels = critterRegion(moved)
            val first = critterRegion(before)
            assertTrue("$theme picture changes", !first.sameAs(pixels))
            assertTrue("$theme draws the intervening pose", first.sameAs(critterRegion(show(start))))
            assertTrue("$theme same step and fraction", pixels.sameAs(critterRegion(show(halfway))))
            feet[theme]?.let { color ->
                val planted = count(moved, center.x - .15, center.y + .83, center.x + 1.15, center.y + .93, color)
                assertTrue("$theme feet touch the ground mid-move: $planted", planted >= 3)
            }
        }
    }

    @Test fun referenceKeepsTheRenderedFrogInTheCornerCell() = cornerAnchors("reference")

    @Test fun meshKeepsTheRenderedFrogInTheCornerCell() {
        assumeTrue(Build.VERSION.SDK_INT >= 29)
        cornerAnchors("canvas_mesh")
    }

    private fun cornerAnchors(mode: String) {
        setBoard(mode, cellDp = 20)
        val right = board.columns - 1
        val bottom = board.rows - 1
        val corners = listOf(GridPoint(0, 0), GridPoint(right, 0), GridPoint(0, bottom), GridPoint(right, bottom))
        for (corner in corners) {
            val facing = if (corner.x == 0) CricketFacing.RIGHT else CricketFacing.LEFT
            val ambient = ClassicAmbientBoard(listOf(ClassicCricketHop(Cricket(0, corner, hopStep = 2, facing = facing))))
            val image = show(Frame(BoardTheme.SNOW, pose(4, 11, 1), 0f, emptyList(), ambient))
            assertRenderer(mode)
            assertTrue("Small-phone cell", layout.cellPx <= 20 * rule.activity.resources.displayMetrics.density + .5)
            val (cheekX, cheekY) = frogCheek(image, corner)
            val anchorX = cheekX - if (facing == CricketFacing.RIGHT) .252 else -.252
            val anchorY = cheekY + .06
            val shift = hypot(anchorX - corner.x - .5, anchorY - corner.y - .5)
            assertTrue("$corner renders its anchor at $anchorX, $anchorY", shift <= .3 + 1.0 / layout.cellPx)
            assertTrue(anchorX in corner.x.toDouble()..corner.x + 1.0 && anchorY in corner.y.toDouble()..corner.y + 1.0)
        }
    }

    private fun frogCheek(image: Bitmap, corner: GridPoint): Pair<Double, Double> {
        val cell = layout.cellPx
        val left = layout.playable.left
        val top = layout.playable.top
        var count = 0
        var sumX = 0.0
        var sumY = 0.0
        for (y in 0 until image.height) for (x in 0 until image.width) {
            val column = (x + .5 - left) / cell
            val row = (y + .5 - top) / cell
            if (abs(column - corner.x - .5) > 1.25 || abs(row - corner.y - .5) > 1.25) continue
            val pixel = image.getPixel(x, y)
            val r = pixel shr 16 and 255
            val g = pixel shr 8 and 255
            val b = pixel and 255
            if (r >= 200 && r - g >= 40 && abs(g - b) <= 36) {
                count++
                sumX += column
                sumY += row
            }
        }
        assertTrue("$corner shows the frog's cheek", count > 0)
        return sumX / count to sumY / count
    }

    private fun critterRegion(image: Bitmap): Bitmap {
        val cell = layout.cellPx
        val left = (layout.playable.left + (center.x - 1) * cell).toInt()
        val top = (layout.playable.top + (center.y - 1) * cell).toInt()
        return Bitmap.createBitmap(image, left, top, ceil(3 * cell).toInt(), ceil(3 * cell).toInt())
    }

    @Test fun preparedPosesChangeTheirLegsWingsOrFoot() {
        for (critter in ClassicCritter.entries) {
            val atlas = CritterAtlas(critter)
            val changedPose = if (critter == ClassicCritter.FIREFLY || critter == ClassicCritter.FROG) 3 else 4
            val color = when (critter) {
                ClassicCritter.CRICKET -> 0x64402A
                ClassicCritter.FROG -> 0x3F9A34
                ClassicCritter.FIREFLY -> null
                ClassicCritter.IGUANA -> 0x4B8C2B
                ClassicCritter.ANT -> 0xFF9A76
                ClassicCritter.SNAIL -> 0xF3DDA6
            }
            val region = if (critter == ClassicCritter.FIREFLY) 96 until 162 else 240 until 288
            fun poseBitmap(index: Int): Bitmap = Bitmap.createBitmap(400, 400, Bitmap.Config.ARGB_8888).also {
                val canvas = Canvas(it)
                canvas.translate(200f, 200f)
                canvas.scale(200f, 200f)
                atlas.draw(canvas, index)
            }
            fun part(pixel: Int): Boolean = if (color == null) {
                val red = pixel shr 16 and 255
                val blue = pixel and 255
                pixel ushr 24 > 70 && blue > red + 15
            } else pixel ushr 24 > 200 && (pixel and 0xFFFFFF) == color

            val first = poseBitmap(0)
            val changed = poseBitmap(changedPose)
            var different = 0
            for (y in region) for (x in 30 until 360) {
                if (part(first.getPixel(x, y)) != part(changed.getPixel(x, y))) different++
            }
            assertTrue("$critter has changing pixels in its moving part: $different", different >= 8)
            assertTrue("$critter draws the same pose again", first.sameAs(poseBitmap(0)))
        }
    }

    @Test fun newFoodAppearsInsideTheTopEdgeFromItsFirstFrame() {
        setBoard("reference", animate = true)
        val frame = Frame(BoardTheme.DESERT, pose(5, 8, 1), 0f, emptyList(), ClassicAmbientBoard(emptyList()))
        val start = GridPoint(5, 0)
        show(frame)
        val image = show(frame.copy(fruits = listOf(RenderApple(start))))
        assertTrue("The orange is visible at the start of its first drop", count(image, start, 0xF28A1B) >= 12)
    }

    @Test fun referenceDrawsTheOpenJawBeforeACritter() = mouthPixels("reference")

    @Test fun meshDrawsTheOpenJawBeforeACritter() {
        assumeTrue(Build.VERSION.SDK_INT >= 29)
        mouthPixels("canvas_mesh")
    }

    private fun mouthPixels(mode: String) {
        setBoard(mode)
        val initial = Frame(BoardTheme.GRASS, pose(5, 8, 1), .55f, emptyList(),
            ClassicAmbientBoard(listOf(ClassicCricketHop(Cricket(1, GridPoint(7, 8), hopStep = 2)))))
        val open = show(initial)
        val closed = show(initial.copy(pose = pose(5, 8, 2),
            ambient = ClassicAmbientBoard(listOf(ClassicCricketHop(Cricket(1, GridPoint(6, 7), hopStep = 2))))))
        val point = buildSnakeGeometry(initial.pose, initial.phase).samples.last().point
        val innerJaw = 0x7C1024
        val opened = count(open, point.x + .29, point.y - .18, point.x + .63, point.y + .18, innerJaw)
        assertTrue("Jaw has an interior ahead of the head: $opened", opened >= 3)
        assertEquals(0, count(closed, point.x + .29, point.y - .18, point.x + .63, point.y + .18, innerJaw))
        assertRenderer(mode)

        val across = ClassicAmbientBoard(listOf(ClassicCricketHop(Cricket(1, GridPoint(0, 8), hopStep = 2))))
        val bite = show(initial.copy(pose = pose(board.columns - 1, 8, 3, cricketId = 1), phase = .35f, ambient = across))
        assertRenderer(mode)
        val resting = show(initial.copy(pose = pose(5, 8, 4), ambient = across))
        val gold = 0xE3BD59
        val normal = count(resting, 0.0, 8.1, 1.17, 9.0, gold)
        val pulled = count(bite, 0.0, 8.1, 1.17, 9.0, gold)
        assertTrue("The swallowed cricket shrinks on the opposite edge: $pulled of $normal",
            pulled in 2 until normal)
    }

    @Test fun referenceKeepsSkinMarkingsAcrossTheCritterBump() {
        SkinHeads.of(rule.activity.resources, SnakeSkin.CORAL)
        setBoard("reference", animate = true)
        val cell = GridPoint(6, 8)
        val ambient = ClassicAmbientBoard(listOf(ClassicCricketHop(Cricket(1, cell, hopStep = 2))))
        val emptyAmbient = ClassicAmbientBoard(emptyList())
        val before = Frame(BoardTheme.GRASS, pose(5, 8, 20, cricketId = 1), .95f,
            emptyList(), ambient, SnakeSkin.CORAL)

        fun after(frame: Frame): Frame {
            val history = RenderHistoryReducer.commit(frame.pose.history, checkNotNull(frame.pose.plannedMove))
            return frame.copy(pose = SnakeRenderPose(history, Direction.RIGHT,
                PlannedMove(Direction.RIGHT, GridPoint(7, 8), false, false), false),
                phase = .5f, ambient = emptyAmbient)
        }
        val control = show(after(before.copy(pose = pose(5, 8, 21, cricketId = 1))))
        show(before)
        val bumped = show(after(before))
        assertRenderer("reference")
        val gold = 0xF7D548
        val marking = count(control, 5.98, 8.24, 6.12, 8.76, gold)
        assertTrue("The control shows a gold band", marking > 0)
        assertTrue("The band survives over the bump", count(bumped, 5.98, 8.24, 6.12, 8.76, gold) >= marking)
        val plainEdge = count(control, 5.98, 8.06, 6.12, 8.14, gold)
        val swollenEdge = count(bumped, 5.98, 8.06, 6.12, 8.14, gold)
        assertTrue("The band reaches the wider body: $plainEdge to $swollenEdge", swollenEdge > plainEdge)
    }

    @Test fun mathFruitsKeepsAllThreeAnswerFruitsOnEveryBoard() {
        setBoard("reference")
        val fruits = listOf(RenderApple(foodCell), RenderApple(GridPoint(2, 3), Fruit.ORANGE),
            RenderApple(GridPoint(6, 4), Fruit.GUAVA))
        for (theme in BoardTheme.entries) {
            val image = show(Frame(theme, pose(4, 11, theme.ordinal.toLong()), 0f, fruits, ambient = null))
            assertTrue("$theme apple", count(image, foodCell, 0xD83D26) >= 12)
            assertTrue("$theme orange", count(image, fruits[1].cell, 0xF28A1B) >= 12)
            assertTrue("$theme guava", count(image, fruits[2].cell, 0xF58A94) >= 12)
            assertEquals("$theme critter", 0, count(image, left, colors.getValue(theme).detail))
        }
    }

    @Test fun preparedArtworkFitsInsideItsBoxBeforeBaking() {
        for (critter in ClassicCritter.entries) {
            if (critter == ClassicCritter.CRICKET) {
                val bounds = assertArtFits(critter.name, -.45f, -.21f, .38f, .45f) {
                    CollectiblePainter(it).critter(critter, 0)
                }
                // The old cricket measured .564 by .365 cells, including its antennae and legs.
                assertTrue("Scaled width: ${bounds.width()}", abs(bounds.width() / 200f - .564f * 1.4f) < .02f)
                assertTrue("Scaled height: ${bounds.height()}", abs(bounds.height() / 200f - .365f * 1.4f) < .02f)
            }
            val box = critter.motion.box
            for (pose in 0 until critter.motion.poseCount) {
                assertArtFits("$critter pose ${pose + 1}", box.left, box.top, box.bottom, box.right, critter.motion.clearance) {
                    CollectiblePainter(it).critter(critter, pose)
                }
            }
        }
        for (food in ClassicFood.entries) {
            val top = if (food == ClassicFood.APPLE || food == ClassicFood.GREEN_APPLE) -.58f else -.5f
            val half = if (food == ClassicFood.CANDY) .55f else .5f
            assertArtFits(food.name, -half, top, .44f, half) { canvas ->
                if (food == ClassicFood.APPLE || food == ClassicFood.ORANGE || food == ClassicFood.GREEN_APPLE) {
                    canvas.translate(-.5f, -.5f)
                    AppleDrawing(food).draw(canvas, RenderApple(GridPoint(0, 0)))
                } else CollectiblePainter(canvas).food(food)
            }
        }
    }

    private fun assertArtFits(name: String, left: Float, top: Float, bottom: Float, right: Float,
        clearance: Array<CritterBox>? = null,
        draw: (Canvas) -> Unit): Rect {
        val pixelsPerCell = 200f
        val origin = 200f
        val image = Bitmap.createBitmap(400, 400, Bitmap.Config.ARGB_8888)
        draw(Canvas(image).apply {
            translate(origin, origin)
            scale(pixelsPerCell, pixelsPerCell)
        })
        var pixels = 0
        var outside = 0
        var outsideClearance = 0
        val checks = clearance?.map {
            Rect(floor(origin + it.left * pixelsPerCell).toInt(), floor(origin + it.top * pixelsPerCell).toInt(),
                ceil(origin + it.right * pixelsPerCell).toInt(), ceil(origin + it.bottom * pixelsPerCell).toInt())
        }
        val bounds = Rect()
        for (y in 0 until image.height) for (x in 0 until image.width) {
            if (image.getPixel(x, y) ushr 24 == 0) continue
            pixels++
            bounds.union(x, y, x + 1, y + 1)
            if (x < floor(origin + left * pixelsPerCell) || x >= ceil(origin + right * pixelsPerCell) ||
                y < floor(origin + top * pixelsPerCell) || y >= ceil(origin + bottom * pixelsPerCell)) outside++
            if (checks != null && checks.none { it.contains(x, y) }) outsideClearance++
        }
        assertTrue("$name artwork is visible", pixels > 100)
        assertEquals("$name outside its art box", 0, outside)
        assertEquals("$name outside its clearance bounds", 0, outsideClearance)
        return bounds
    }

    @Test fun saveCritterMotionStills() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("t047Stills") == "true")
        val folder = File(rule.activity.filesDir, "t047").apply { mkdirs() }
        val times = intArrayOf(0, 45, 88, 171, 250, 310, 451, 559)
        val tileWidth = 176
        val tileHeight = 142
        val captionTop = tileHeight - 23f
        val pixelsPerCell = 64f
        val groundLine = 79f
        val sheet = Bitmap.createBitmap(tileWidth * times.size, tileHeight * colors.size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 14f }
        val mode = if (Build.VERSION.SDK_INT >= 29) "canvas_mesh" else "reference"
        val skins = listOf(SnakeSkin.LEAFY, SnakeSkin.BERRY, SnakeSkin.TIGER, SnakeSkin.LEAFY,
            SnakeSkin.LOLLY, SnakeSkin.CORAL)
        for (skin in skins.toSet()) SkinHeads.of(rule.activity.resources, skin)
        setBoard(mode, animate = true)
        for ((row, theme) in colors.keys.withIndex()) {
            val look = BoardLook.of(theme)
            val critter = look.critter
            val drawing = ClassicAmbientDrawing(critter, board, CritterAtlas(critter))
            val motion = BoardMotion(board, look = look)
            val sample = CritterFrame(critter, board)
            for ((column, millis) in times.withIndex()) {
                val step = millis / 171
                val phase = (millis % 171) / 171f
                val source = if (step < 2) GridPoint(2, 4) else GridPoint(3, 4)
                val ambient = stillHop(source, GridPoint(3, 4), step, id = if (critter == ClassicCritter.FROG) 3 else 0)
                sample.set(ambient.hops.single(), phase)
                val shadowBottom = groundLine + (sample.shadowY + sample.shadowHeight - 4.5f) * pixelsPerCell
                assertTrue("$critter shadow fits above the caption at $millis ms", shadowBottom <= captionTop - 1f)
                canvas.save()
                canvas.translate(column * tileWidth.toFloat(), row * tileHeight.toFloat())
                paint.color = look.ground
                canvas.drawRect(0f, 0f, tileWidth.toFloat(), captionTop, paint)
                canvas.save()
                canvas.translate(tileWidth / 2f - 3f * pixelsPerCell, groundLine - 4.5f * pixelsPerCell)
                canvas.scale(pixelsPerCell, pixelsPerCell)
                drawing.draw(canvas, ambient, phase, motion)
                canvas.restore()
                paint.color = 0xFF202523.toInt()
                canvas.drawRect(0f, captionTop, tileWidth.toFloat(), tileHeight.toFloat(), paint)
                paint.color = 0xFFF7F2BB.toInt()
                val label = "${critter.name.lowercase()} $millis ms · ${sample.pose + 1}"
                canvas.drawText(label, (tileWidth - paint.measureText(label)) / 2f, tileHeight - 6f, paint)
                canvas.restore()
            }
            val live = ClassicAmbientBoard(listOf(
                ClassicCricketHop(Cricket(1, GridPoint(8, 5), GridPoint(9, 4))),
                ClassicCricketHop(Cricket(2, GridPoint(1, 14), GridPoint(0, 14), 1, CricketFacing.LEFT)),
            ))
            save(folder, "board-${theme.id}", show(Frame(theme, pose(8, 11, 1000L + row, length = 7),
                88f / 171f, listOf(RenderApple(foodCell)), live, skins[row])))
            assertRenderer(mode)
        }
        File(folder, "poses.png").outputStream().use {
            assertTrue(sheet.compress(Bitmap.CompressFormat.PNG, 100, it))
        }
    }

    private fun stillHop(source: GridPoint, target: GridPoint, step: Int, id: Long = 0) =
        ClassicAmbientBoard(listOf(ClassicCricketHop(Cricket(id, source, target, step))))

    @Test fun saveBoardFoodAndEatingStills() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("t046Stills") == "true")
        assumeTrue(Build.VERSION.SDK_INT >= 29)
        val folder = File(rule.activity.filesDir, "t046").apply { mkdirs() }
        val skins = mapOf(BoardTheme.GRASS to SnakeSkin.LEAFY, BoardTheme.DESERT to SnakeSkin.BERRY,
            BoardTheme.SNOW to SnakeSkin.TIGER, BoardTheme.NIGHT to SnakeSkin.LEAFY,
            BoardTheme.CANDY to SnakeSkin.LOLLY, BoardTheme.STONE to SnakeSkin.CORAL)
        for (skin in skins.values.toSet()) SkinHeads.of(rule.activity.resources, skin)
        setBoard("canvas_mesh", animate = true)
        val examples = ClassicAmbientBoard(listOf(
            ClassicCricketHop(Cricket(1, GridPoint(8, 7), GridPoint(9, 7), hopStep = 1)),
            ClassicCricketHop(Cricket(2, right, hopStep = 2, facing = CricketFacing.LEFT)),
        ))
        val food = listOf(RenderApple(GridPoint(2, 3)))
        for ((theme, skin) in skins) {
            val frame = Frame(theme, pose(7, 11, 100L + theme.ordinal, length = 7), 0f, food, examples, skin)
            save(folder, "board-${theme.id}", show(frame))
        }

        val start = pose(5, 8, 200, length = 5)
        val catchCell = GridPoint(7, 8)
        val critter = ClassicAmbientBoard(listOf(ClassicCricketHop(Cricket(1, catchCell, hopStep = 2))))
        val before = Frame(BoardTheme.GRASS, start, .2f, food, critter)
        save(folder, "eat-two-ahead", show(before))
        val catching = PlannedMove(Direction.RIGHT, catchCell, grows = true, hitsBody = false,
            collectsApple = false, cricketId = 1)
        val oneAhead = before.copy(pose = start.copy(
            history = RenderHistoryReducer.commit(start.history, checkNotNull(start.plannedMove)),
            plannedMove = catching), phase = 0f)
        save(folder, "eat-one-ahead", show(oneAhead))
        val halfPhase = 1f - (SWALLOW_FROM - .75f / 2f)
        save(folder, "eat-half-pulled", show(oneAhead.copy(phase = halfPhase)))
        val caught = oneAhead.copy(pose = oneAhead.pose.copy(
            history = RenderHistoryReducer.commit(oneAhead.pose.history, catching),
            plannedMove = PlannedMove(Direction.RIGHT, GridPoint(8, 8), false, false)),
            phase = .5f, ambient = ClassicAmbientBoard(emptyList()))
        save(folder, "eat-bump", show(caught))
        assertRenderer("canvas_mesh")
    }

    private fun save(folder: File, name: String, bitmap: Bitmap) {
        File(folder, "$name.jpg").outputStream().use {
            assertTrue(bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it))
        }
    }

    private fun setBoard(mode: String, animate: Boolean = false, cellDp: Int? = null) {
        val intent = Intent().putExtra(MESH_WORK_EXTRA, true).apply {
            if (mode == "reference") {
                putExtra(RENDERER_MODE_EXTRA, mode)
                putExtra(RENDERER_RUN_EXTRA, "t046-pixels")
            }
        }
        rule.activity.setContent {
            WithClassicRendererExperiment(intent) {
                CompositionLocalProvider(
                    LocalClassicMeshObserver provides { drawn = it },
                    LocalBoardEffects provides BoardEffects(animate = animate),
                ) {
                    SnakeMathTheme {
                        val frame = phase.value ?: return@SnakeMathTheme
                        val dims = SnakeMathTheme.dimens
                        val clearance = if (frame.ambient == null) dims.boardClearance else dims.classicPhoneClearance
                        val boardSize = if (cellDp == null) {
                            Modifier.size((board.columns * 20 + 28).dp, (board.rows * 20 + 28).dp)
                        } else {
                            val border = (dims.boardFrame + clearance) * 2
                            Modifier.size((board.columns * cellDp).dp + border, (board.rows * cellDp).dp + border)
                        }
                        BoxWithConstraints(boardSize) {
                            with(LocalDensity.current) {
                                layout = checkNotNull(fitBoard(board, constraints.maxWidth.toDouble(),
                                    constraints.maxHeight.toDouble(), dims.boardFrame.toPx().toDouble(),
                                    clearance.toPx().toDouble()))
                            }
                            key(frame.pose.history.sessionId) {
                                GameBoard(frame.pose, frame.fruits, { frame.phase },
                                    Modifier.size(maxWidth, maxHeight).testTag("food_board"),
                                    classicRunning = true, ambient = frame.ambient,
                                    skin = frame.skin, theme = frame.theme, clearance = clearance)
                            }
                        }
                    }
                }
            }
        }
    }

    private fun show(frame: Frame): Bitmap {
        if (frame.ambient?.hops?.isNotEmpty() == true) CritterAtlas.prepare(BoardLook.of(frame.theme).critter)
        rule.runOnIdle { phase.value = frame }
        rule.waitUntil(10_000) { rule.onAllNodesWithTag("food_board").fetchSemanticsNodes().isNotEmpty() }
        return rule.captureWindow(rule.onNodeWithTag("food_board"))
    }

    private fun assertRenderer(mode: String) = rule.runOnIdle<Unit> {
        val work = checkNotNull(drawn)
        assertEquals(mode, work.effectiveMode)
        if (mode == "canvas_mesh") assertTrue("Ordinary mesh drew culled copies", work.culled > 0)
    }

    private fun pose(x: Int, y: Int, session: Long, cricketId: Long? = null, length: Int = 3) = SnakeRenderPose(
        RenderHistoryReducer.reset(session, board, (x downTo x - length + 1).map { GridPoint(it, y) }), Direction.RIGHT,
        PlannedMove(Direction.RIGHT, board.neighbor(GridPoint(x, y), Direction.RIGHT), grows = cricketId != null,
            hitsBody = false, collectsApple = false, cricketId = cricketId), false)

    private fun count(image: Bitmap, cell: GridPoint, color: Int) =
        count(image, cell.x - .36, cell.y - .25, cell.x + 1.37, cell.y + 1.12, color)

    private fun count(image: Bitmap, left: Double, top: Double, right: Double, bottom: Double, color: Int): Int {
        val x0 = floor(layout.playable.left + layout.cellPx * left).toInt().coerceAtLeast(0)
        val y0 = floor(layout.playable.top + layout.cellPx * top).toInt().coerceAtLeast(0)
        val x1 = ceil(layout.playable.left + layout.cellPx * right).toInt().coerceAtMost(image.width)
        val y1 = ceil(layout.playable.top + layout.cellPx * bottom).toInt().coerceAtMost(image.height)
        var count = 0
        for (y in y0 until y1) for (x in x0 until x1) {
            val pixel = image.getPixel(x, y)
            if (CHANNELS.all { abs((pixel shr it and 255) - (color shr it and 255)) <= 6 }) count++
        }
        return count
    }

    private companion object {
        val CHANNELS = intArrayOf(0, 8, 16)
    }
}
