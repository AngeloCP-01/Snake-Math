package com.acp.snakemath.core.ui.drawing

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Build
import android.util.Log
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.acp.snakemath.app.MainActivity
import com.acp.snakemath.core.model.*
import com.acp.snakemath.core.ui.theme.SnakeMathTheme
import com.acp.snakemath.feature.classic.ClassicGameScreen
import com.acp.snakemath.feature.game.GameInterval
import com.acp.snakemath.feature.game.GamePhase
import com.acp.snakemath.feature.game.GameUiState
import com.acp.snakemath.feature.mdas.MdasGameScreen
import com.acp.snakemath.testutil.captureWindow
import java.io.File
import kotlin.math.abs
import kotlin.math.max
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

/** Every game board as it plays: its ground, the trail, the dents under the fruits and the fireflies. */
class BoardThemesTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private class Moves(val board: BoardSize, start: List<GridPoint>, var heading: Direction = Direction.RIGHT,
        session: Long = 1) {
        var history = RenderHistoryReducer.reset(session, board, start)
        var cells = start

        fun planned() = PlannedMove(heading, board.neighbor(cells.first(), heading), false, false)

        fun pose() = SnakeRenderPose(history, heading, planned(), false)

        fun move() {
            val next = board.neighbor(cells.first(), heading)
            history = RenderHistoryReducer.commit(history, PlannedMove(heading, next, false, false))
            cells = listOf(next) + cells.dropLast(1)
        }
    }

    private val phone = BoardSize(12, 16)
    private val pose = mutableStateOf<SnakeRenderPose?>(null)
    private val apples = mutableStateOf<List<RenderApple>>(emptyList())
    private val fraction = mutableFloatStateOf(0f)
    private var records = 0
    private var hosted = 0

    /** A new board of [theme], with [fruits] already lying on it. */
    private fun host(theme: BoardTheme, fruits: List<RenderApple> = emptyList(), animate: Boolean = false,
        layer: Boolean = true) {
        rule.runOnIdle {
            pose.value = null
            apples.value = fruits
            fraction.floatValue = 0f
        }
        rule.waitForIdle()
        records = 0
        val number = ++hosted
        rule.activity.setContent {
            key(number) {
                // As the app does it, so that the board is drawn by the renderer of ordinary play.
                WithClassicRendererExperiment(rule.activity.intent) {
                    CompositionLocalProvider(LocalBoardEffects provides
                        BoardEffects(animate = animate, layer = layer, onRecord = { records++ })) {
                        SnakeMathTheme {
                            val shown = pose.value ?: return@SnakeMathTheme
                            GameBoard(shown, apples.value, { fraction.floatValue },
                                Modifier.size(268.dp, 348.dp).testTag("themeBoard"), classicRunning = true,
                                theme = theme)
                        }
                    }
                }
            }
        }
    }

    private fun show(moves: Moves, at: Float = 0f) {
        rule.runOnIdle {
            pose.value = moves.pose()
            fraction.floatValue = at
        }
        rule.waitForIdle()
    }

    /** Plays the letters of [path], showing the board at the start of each move and late in it. */
    private fun play(moves: Moves, path: String) {
        for (letter in path) {
            moves.heading = heading(letter)
            show(moves)
            show(moves, .7f)
            moves.move()
        }
        show(moves)
    }

    private fun capture(): Bitmap = rule.onNodeWithTag("themeBoard").captureToImage().asAndroidBitmap()

    /** 268 x 348 dp holds 20 dp cells, 14 dp in from the sides. */
    private fun Bitmap.cell(x: Double, y: Double): Int {
        val scale = width / 268.0
        return getPixel(((14 + x * 20) * scale).toInt(), ((14 + y * 20) * scale).toInt())
    }

    /** The pixels between two places, given in cells. */
    private fun Bitmap.area(left: Double, top: Double, right: Double, bottom: Double): IntArray {
        val scale = width / 268.0
        val x = ((14 + left * 20) * scale).toInt()
        val y = ((14 + top * 20) * scale).toInt()
        val across = ((right - left) * 20 * scale).toInt().coerceAtLeast(1)
        val down = ((bottom - top) * 20 * scale).toInt().coerceAtLeast(1)
        return IntArray(across * down).also { getPixels(it, 0, across, x, y, across, down) }
    }

    /** How far apart two pictures are, on average, within an area: the largest difference of the three parts. */
    private fun difference(a: Bitmap, b: Bitmap, left: Double, top: Double, right: Double, bottom: Double): Double {
        val one = a.area(left, top, right, bottom)
        val two = b.area(left, top, right, bottom)
        return one.indices.sumOf { apart(one[it], two[it]) }.toDouble() / one.size
    }

    private fun apart(a: Int, b: Int) = maxOf(abs(Color.red(a) - Color.red(b)),
        abs(Color.green(a) - Color.green(b)), abs(Color.blue(a) - Color.blue(b)))

    /** The difference in the middle of one cell. */
    private fun mark(picture: Bitmap, bare: Bitmap, column: Int, row: Int) =
        difference(picture, bare, column + .35, row + .35, column + .65, row + .65)

    private fun start(row: Int, head: Int = 4) =
        Moves(phone, (0..2).map { GridPoint((head - it + 12) % 12, row) })

    /** [theme]'s board with the snake out of the way at the top, to compare the ground below with. */
    private fun bare(theme: BoardTheme): Bitmap {
        host(theme)
        show(start(2))
        return capture()
    }

    @Test fun eachBoardHasItsOwnGround() {
        for (theme in BoardTheme.entries) {
            val pixels = bare(theme).area(.0, 11.0, 12.0, 16.0)
            val mean = Color.rgb(pixels.sumOf { Color.red(it).toLong() }.div(pixels.size).toInt(),
                pixels.sumOf { Color.green(it).toLong() }.div(pixels.size).toInt(),
                pixels.sumOf { Color.blue(it).toLong() }.div(pixels.size).toInt())
            val nearest = BoardTheme.entries.minBy { apart(mean, BoardLook.of(it).ground) }
            Log.i(TAG, "$theme ground: mean ${Integer.toHexString(mean)}, ${apart(mean, BoardLook.of(theme).ground)}")
            assertEquals("$theme: mean ${Integer.toHexString(mean)}", theme, nearest)
        }
    }

    @Test fun theSnakeLeavesATrailThatFadesOnEveryBoard() {
        for (theme in BoardTheme.entries) {
            val empty = bare(theme)
            host(theme)
            val moves = start(8)
            play(moves, "RRRRR")
            val fresh = mark(capture(), empty, 3, 8)
            play(moves, "DDDD" + "LLLLLL")
            val later = mark(capture(), empty, 3, 8)
            play(moves, "DD" + "RRRRRRRR" + "UU" + "LLLLLLLL")
            val gone = mark(capture(), empty, 3, 8)
            Log.i(TAG, "$theme trail: fresh $fresh, later $later, gone $gone")
            assertTrue("$theme: a trail behind the snake, $fresh", fresh > 8)
            assertTrue("$theme: fading, $fresh then $later", later < fresh * .85)
            assertTrue("$theme: gone, $gone", gone < 3)
        }
    }

    @Test fun theTrailGoesOnAcrossTheEdge() {
        for (theme in BoardTheme.entries) {
            val empty = bare(theme)
            host(theme)
            play(start(8, head = 10), "RRRRR")
            val picture = capture()
            val before = mark(picture, empty, 11, 8)
            val after = mark(picture, empty, 0, 8)
            Log.i(TAG, "$theme edge: $before and $after")
            assertTrue("$theme: before the edge, $before", before > 8)
            assertTrue("$theme: after the edge, $after", after > 8)
        }
    }

    @Test fun whereTrailsCrossItIsNoStrongerThanOne() {
        // GRASS keeps the narrow trail it had, one laid over another.
        for (theme in BoardTheme.entries - BoardTheme.GRASS) {
            val empty = bare(theme)
            host(theme)
            // Along row 8, back above it and down column 3, soon enough that NIGHT's first trail still shows.
            play(start(8, head = 3), "RRR" + "U" + "LLL" + "DDDDD")
            val picture = capture()
            val old = mark(picture, empty, 2, 8)
            val crossing = mark(picture, empty, 3, 8)
            val beside = mark(picture, empty, 3, 9)
            Log.i(TAG, "$theme crossing: old $old, crossing $crossing, newer alone $beside")
            assertTrue("$theme: the older trail is still there, $old", old > 2)
            assertTrue("$theme: $crossing at the crossing, $beside beside it", abs(crossing - beside) < 14)
        }
    }

    @Test fun theGroundGivesWayUnderAFruitOnEveryBoard() {
        for (theme in BoardTheme.entries) {
            val empty = bare(theme)
            host(theme, listOf(RenderApple(GridPoint(9, 12))))
            show(start(2))
            val picture = capture()
            // Below the fruit's shadow, where only the dent reaches.
            val dent = difference(picture, empty, 9.42, 13.07, 9.58, 13.11)
            Log.i(TAG, "$theme dent: $dent")
            assertTrue("$theme: a dent under the fruit, $dent", dent > 8)
        }
    }

    /** As GrassBoardTest does for GRASS: the layer and the little drawn over it against all drawn afresh. */
    @Test fun aLayeredFrameMatchesOneDrawnAfreshOnEveryBoard() {
        assumeTrue(Build.VERSION.SDK_INT >= 29)
        for (theme in BoardTheme.entries - BoardTheme.GRASS) {
            fun frames(layer: Boolean): List<Bitmap> {
                host(theme, listOf(RenderApple(GridPoint(8, 12)), RenderApple(GridPoint(4, 9)),
                    RenderApple(GridPoint(10, 2))), animate = true, layer = layer)
                val moves = Moves(phone, (6 downTo 2).map { GridPoint(it, 4) })
                val frames = mutableListOf<Bitmap>()
                for (letter in "RRDDDDDLLLLDRRRRRUUUUUUU") {
                    moves.heading = heading(letter)
                    show(moves)
                    show(moves, .7f)
                    moves.move()
                    show(moves)
                    if (frames.size < 24) frames += capture()
                }
                rule.runOnIdle { assertEquals("$theme: layer drawn when allowed", layer, records > 0) }
                return frames
            }
            val layered = frames(true)
            val afresh = frames(false)
            var worst = 0
            for (step in layered.indices) {
                val ours = layered[step].area(.0, .0, 12.0, 16.0)
                val theirs = afresh[step].area(.0, .0, 12.0, 16.0)
                // Around a wide dent NIGHT draws a few standing blades again, as straight ones.
                worst = max(worst, ours.indices.count { apart(ours[it], theirs[it]) > 24 })
            }
            val pixels = layered[0].area(.0, .0, 12.0, 16.0).size
            Log.i(TAG, "$theme layered against afresh: worst $worst of $pixels pixels differ")
            assertTrue("$theme: $worst of $pixels pixels differ", worst * 1000 < pixels)
        }
    }

    @Test fun firefliesStandStillWhereAnimationsAreRemoved() {
        val flies = Fireflies(phone.columns, phone.rows)
        // The brightest one away from the snake's rows.
        val one = (0 until flies.count).filter { flies.y(it, 0f) > 5 && flies.x(it, 0f) in .5f..11.5f }
            .maxBy { flies.alpha(it, 0f) }
        val x = flies.x(one, 0f).toDouble()
        val y = flies.y(one, 0f).toDouble()
        fun lit(picture: Bitmap) = picture.cell(x, y).let { Color.red(it) > 110 && Color.red(it) > Color.blue(it) }
        host(BoardTheme.NIGHT)
        val moves = start(2)
        show(moves)
        assertTrue("A firefly at $x, $y", lit(capture()))
        play(moves, "RRRRRR")
        assertTrue("Still there after six moves", lit(capture()))
        host(BoardTheme.NIGHT, animate = true)
        val again = start(2)
        show(again)
        play(again, "RRRRRRRRRRRR")
        assertTrue("Flown on where animations are allowed", !lit(capture()))
    }

    // ---- Opt-in pictures (t042Stills=true), kept with the task. ----

    private fun stillsFolder(): File {
        assumeTrue(InstrumentationRegistry.getArguments().getString("t042Stills") == "true")
        return File(rule.activity.filesDir, "t042").apply { mkdirs() }
    }

    private fun File.keep(name: String, bitmap: Bitmap) = File(this, "$name.png").outputStream().use {
        assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
    }

    private fun cricket(x: Int, y: Int) =
        ClassicAmbientBoard(listOf(ClassicCricketHop(Cricket(1, GridPoint(x, y), hopStep = 3))))

    /** Each board in play: a snake that has turned, its trail, the three fruits, the coin and a cricket. */
    @Test fun saveBoardStills() {
        val folder = stillsFolder()
        val fruits = listOf(RenderApple(GridPoint(2, 2), Fruit.APPLE), RenderApple(GridPoint(9, 3), Fruit.ORANGE),
            RenderApple(GridPoint(4, 13), Fruit.GUAVA))
        val theme = mutableStateOf(BoardTheme.GRASS)
        rule.activity.setContent {
            key(theme.value) {
                WithClassicRendererExperiment(rule.activity.intent) {
                    SnakeMathTheme {
                        val shown = pose.value ?: return@SnakeMathTheme
                        GameBoard(shown, fruits, { fraction.floatValue },
                            Modifier.size(268.dp, 348.dp).testTag("themeBoard"), classicRunning = true,
                            ambient = cricket(2, 9), coin = RenderCoin(GridPoint(9, 12), 6_000, 240),
                            theme = theme.value)
                    }
                }
            }
        }
        for (each in BoardTheme.entries) {
            rule.runOnIdle {
                pose.value = null
                theme.value = each
            }
            rule.waitForIdle()
            val moves = Moves(phone, (7 downTo 0).map { GridPoint(it, 12) }, session = 100L + each.ordinal)
            play(moves, "UUU" + "LLLL" + "UUU" + "RRR")
            show(moves, .4f)
            folder.keep("board-${each.id}", capture())
        }
    }

    /** Every snake on every board, with an apple, an orange, a guava, a cricket and the coin, on one sheet. */
    @Test fun saveAllPairs() {
        val folder = stillsFolder()
        val size = BoardSize(8, 6)
        for (skin in SnakeSkin.entries) if (skin != SnakeSkin.LEAFY) SkinHeads.of(rule.activity.resources, skin)
        val pair = mutableStateOf(SnakeSkin.LEAFY to BoardTheme.GRASS)
        val fruits = listOf(RenderApple(GridPoint(6, 1), Fruit.APPLE), RenderApple(GridPoint(1, 1), Fruit.ORANGE),
            RenderApple(GridPoint(6, 4), Fruit.GUAVA))
        rule.activity.setContent {
            key(pair.value) {
                WithClassicRendererExperiment(rule.activity.intent) {
                    SnakeMathTheme {
                        val shown = pose.value ?: return@SnakeMathTheme
                        GameBoard(shown, fruits, { fraction.floatValue },
                            Modifier.size(188.dp, 148.dp).testTag("themeBoard"), classicRunning = true,
                            ambient = cricket(1, 4), coin = RenderCoin(GridPoint(4, 1), 6_000, 240),
                            skin = pair.value.first, theme = pair.value.second)
                    }
                }
            }
        }
        var sheet: Bitmap? = null
        var session = 200L
        for ((across, theme) in BoardTheme.entries.withIndex()) {
            for ((down, skin) in SnakeSkin.entries.withIndex()) {
                rule.runOnIdle {
                    pose.value = null
                    pair.value = skin to theme
                }
                rule.waitForIdle()
                val moves = Moves(size, (4 downTo 0).map { GridPoint(it, 5) }, session = session++)
                play(moves, "RUULL")
                moves.heading = Direction.LEFT
                show(moves, .3f)
                val tile = capture()
                val whole = sheet ?: Bitmap.createBitmap(tile.width * 6, tile.height * 6, Bitmap.Config.ARGB_8888)
                    .also { sheet = it }
                Canvas(whole).drawBitmap(tile, across * tile.width.toFloat(), down * tile.height.toFloat(), null)
            }
        }
        val whole = sheet!!
        folder.keep("pairs", Bitmap.createScaledBitmap(whole, whole.width / 2, whole.height / 2, true))
    }

    /** Classic and Math Fruits screens on the boards: playing on SNOW and NIGHT, Ready and Pause on the bright ones. */
    @Test fun saveGameScreens() {
        val folder = stillsFolder()
        val state = mutableStateOf<Pair<GameUiState, Boolean>?>(null)
        rule.activity.setContent {
            WithClassicRendererExperiment(rule.activity.intent) {
                SnakeMathTheme {
                    val (shown, mdas) = state.value ?: return@SnakeMathTheme
                    key(shown.sessionId) {
                        if (mdas) MdasGameScreen(shown, { fraction.floatValue }, {}, {}, {}, {}, {})
                        else ClassicGameScreen(shown, { fraction.floatValue }, {}, {}, {}, {}, {})
                    }
                }
            }
        }
        fun save(name: String) {
            Thread.sleep(400)
            folder.keep(name, rule.captureWindow(rule.onRoot()))
        }
        var session = 300L
        fun present(moves: Moves, mdas: Boolean, theme: BoardTheme, phase: GamePhase, id: Long, part: Float) {
            val round: RoundState = if (mdas) {
                val config = MdasConfig.phone(MdasDifficulty.HARD)
                val question = MathQuestion(MathExpression(listOf(6, 7), listOf(MathOperator.MULTIPLY)), 42,
                    listOf(36, 42, 48))
                val answers = listOf(AnswerApple(36, GridPoint(5, 9)), AnswerApple(42, GridPoint(3, 3)),
                    AnswerApple(48, GridPoint(9, 13)))
                MdasState(config, moves.cells, moves.heading, emptyList(), question, 3, answers, 4, 7,
                    MdasStatus.RUNNING, moves.planned(), null)
            } else {
                ClassicState(ClassicConfig.phone(), moves.cells, moves.heading, emptyList(), GridPoint(9, 3), 40,
                    ClassicStatus.RUNNING, moves.planned())
            }
            rule.runOnIdle {
                fraction.floatValue = part
                state.value = GameUiState(id, round, phase, moves.history, false, GameInterval(240, 0, 0L), true,
                    best = 120, boardTheme = theme) to mdas
            }
            rule.waitForIdle()
        }
        fun screen(name: String, mdas: Boolean, theme: BoardTheme, phase: GamePhase) {
            val id = session++
            val moves = Moves(phone, (4 downTo 0).map { GridPoint(it, 12) }, session = id)
            if (phase != GamePhase.READY) for (letter in "RRRRUUULL") {
                moves.heading = heading(letter)
                present(moves, mdas, theme, GamePhase.RUNNING, id, 0f)
                present(moves, mdas, theme, GamePhase.RUNNING, id, .6f)
                moves.move()
            }
            present(moves, mdas, theme, phase, id, if (phase == GamePhase.READY) 0f else .4f)
            save(name)
        }
        for (theme in listOf(BoardTheme.SNOW, BoardTheme.NIGHT)) {
            screen("classic-${theme.id}", false, theme, GamePhase.RUNNING)
            screen("mdas-${theme.id}", true, theme, GamePhase.RUNNING)
        }
        screen("ready-classic-desert", false, BoardTheme.DESERT, GamePhase.READY)
        screen("ready-mdas-snow", true, BoardTheme.SNOW, GamePhase.READY)
        screen("paused-snow", false, BoardTheme.SNOW, GamePhase.PAUSED)
        screen("paused-desert", true, BoardTheme.DESERT, GamePhase.PAUSED)
    }

    private fun heading(letter: Char) = when (letter) {
        'R' -> Direction.RIGHT
        'L' -> Direction.LEFT
        'U' -> Direction.UP
        else -> Direction.DOWN
    }

    private companion object {
        const val TAG = "SM.boards"
    }
}
