package com.acp.snakemath.feature.game

import android.graphics.Bitmap
import android.graphics.Color
import android.util.Log
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.rememberNavController
import com.acp.snakemath.app.MainActivity
import com.acp.snakemath.app.navigation.SnakeMathNavHost
import com.acp.snakemath.core.model.*
import com.acp.snakemath.core.ui.components.BackdropLayout
import com.acp.snakemath.core.ui.components.BackdropObserver
import com.acp.snakemath.core.ui.components.BoardBackground
import com.acp.snakemath.core.ui.components.LocalBackdropObserver
import com.acp.snakemath.core.ui.drawing.BackdropBox
import com.acp.snakemath.core.ui.drawing.BackdropRoom
import com.acp.snakemath.core.ui.drawing.BoardEffects
import com.acp.snakemath.core.ui.drawing.BoardRect
import com.acp.snakemath.core.ui.drawing.LocalBoardEffects
import com.acp.snakemath.core.ui.drawing.PictureCell
import com.acp.snakemath.core.ui.drawing.PictureScene
import com.acp.snakemath.core.ui.drawing.backdropOf
import com.acp.snakemath.core.ui.drawing.renderBackdrop
import com.acp.snakemath.core.ui.drawing.renderNight
import com.acp.snakemath.core.ui.drawing.renderPicture
import com.acp.snakemath.core.ui.theme.SnakeMathTheme
import com.acp.snakemath.core.ui.theme.boardColors
import com.acp.snakemath.data.repository.CoinsState
import com.acp.snakemath.feature.classic.ClassicGameScreen
import com.acp.snakemath.feature.classic.classicFixture
import com.acp.snakemath.feature.mdas.MdasGameScreen
import com.acp.snakemath.feature.mdas.asking
import com.acp.snakemath.feature.mdas.mdasFixture
import com.acp.snakemath.feature.mdas.questionFor
import com.acp.snakemath.testutil.FakeBestScoreRepository
import com.acp.snakemath.testutil.FakeCoinRepository
import com.acp.snakemath.testutil.FakeMusic
import com.acp.snakemath.testutil.FakeSettingsRepository
import com.acp.snakemath.testutil.FakeSounds
import com.acp.snakemath.testutil.FakeVibration
import com.acp.snakemath.testutil.captureWindow
import kotlin.math.abs
import kotlin.math.pow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** The game screen takes the colours and the scenery of the board in use (T-044). */
class BoardSurroundingsTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private val shown = mutableStateOf<GameUiState?>(null)
    private val fraction = mutableFloatStateOf(0f)
    private val baked = mutableListOf<Pair<Bitmap, BackdropRoom?>>()
    private var drawn = 0
    private var hosted = 0

    /** A new screen: the window's own, or of [width] × [height] dp at one pixel to a dp. */
    private fun host(width: Int? = null, height: Int = 0, text: Float = 1f) {
        rule.runOnIdle { shown.value = null }
        rule.waitForIdle()
        baked.clear()
        val number = ++hosted
        rule.activity.setContent {
            key(number) {
                val density = if (width == null) Density(LocalDensity.current.density, text) else Density(1f, text)
                CompositionLocalProvider(LocalDensity provides density,
                    LocalBoardEffects provides BoardEffects(animate = false),
                    LocalBackdropObserver provides BackdropObserver({ picture, room -> baked += picture to room },
                        { drawn++ })) {
                    val size = if (width == null) Modifier else Modifier.requiredSize(width.dp, height.dp)
                        .consumeWindowInsets(WindowInsets.safeDrawing)
                    Box(size.testTag("viewport")) {
                        SnakeMathTheme {
                            val state = shown.value ?: return@SnakeMathTheme
                            if (state.round is ClassicState) {
                                ClassicGameScreen(state, { fraction.floatValue }, {}, {}, {}, {}, {})
                            } else MdasGameScreen(state, { fraction.floatValue }, {}, {}, {}, {}, {})
                        }
                    }
                }
            }
        }
    }

    private fun show(state: GameUiState) {
        rule.runOnIdle { shown.value = state }
        rule.waitForIdle()
    }

    private fun awaitScenery(theme: BoardTheme) {
        if (theme != BoardTheme.GRASS) rule.waitUntil(20_000) { baked.isNotEmpty() }
        rule.waitForIdle()
    }

    private fun screen(): Bitmap = rule.captureWindow(rule.onRoot())

    private fun far(a: Int, b: Int) = maxOf(abs(Color.red(a) - Color.red(b)),
        abs(Color.green(a) - Color.green(b)), abs(Color.blue(a) - Color.blue(b)))

    private fun hex(color: Int) = "#%06X".format(color and 0xFFFFFF)

    /** What the background of each board looks like beside the header, above the side scenery. */
    private fun isOf(theme: BoardTheme, color: Int): Boolean {
        val (r, g, b) = Triple(Color.red(color), Color.green(color), Color.blue(color))
        return when (theme) {
            BoardTheme.GRASS -> g > r + 30 && g > b + 15
            BoardTheme.SNOW -> b > r + 30 && b > g + 10
            BoardTheme.DESERT -> r > g && g - b > 16 && r > b + 30
            BoardTheme.NIGHT -> b > r && b > g + 8 && g < 70
            BoardTheme.CANDY -> r > g + 20 && r > b + 20 && g - b < 16
            BoardTheme.STONE -> abs(r - g) < 22 && abs(g - b) < 22
        }
    }

    private fun assertBoard(theme: BoardTheme, card: Boolean) {
        val picture = screen()
        val density = rule.activity.resources.displayMetrics.density
        val behind = picture.getPixel((4 * density).toInt(), (120 * density).toInt())
        assertTrue("$theme background ${hex(behind)}", isOf(theme, behind))
        if (theme != BoardTheme.GRASS) {
            // The screen shows the scenery that was made, not only the plain colour under it.
            val made = baked.last().first
            assertEquals("$theme size", picture.width to picture.height, made.width to made.height)
            val meant = made.getPixel((4 * density).toInt(), (120 * density).toInt())
            assertTrue("$theme ${hex(behind)} is not ${hex(meant)}", far(behind, meant) <= 3)
        }
        val score = rule.onNodeWithText("SCORE").fetchSemanticsNode().boundsInRoot
        val panel = picture.getPixel((score.left - 10 * density).toInt(), score.center.y.toInt())
        val colors = boardColors(theme)
        assertTrue("$theme panel ${hex(panel)}", far(panel, colors.panel.toArgb()) <= 3)
        if (card) {
            val heading = rule.onNodeWithText("FIND THE ANSWER").fetchSemanticsNode().boundsInRoot
            val inside = picture.getPixel((24 * density).toInt(), heading.center.y.toInt())
            assertTrue("$theme card ${hex(inside)}", far(inside, colors.questionCard.toArgb()) <= 3)
        }
    }

    @Test fun eachBoardHasItsOwnBackgroundAndPanelsInClassic() {
        for (theme in BoardTheme.entries) {
            host()
            show(classicFixture().copy(boardTheme = theme))
            awaitScenery(theme)
            assertBoard(theme, card = false)
        }
    }

    @Test fun eachBoardHasItsOwnBackgroundAndPanelsInMathFruits() {
        for (theme in BoardTheme.entries) {
            host()
            show(mdasFixture().copy(boardTheme = theme))
            awaitScenery(theme)
            assertBoard(theme, card = true)
        }
    }

    @Test fun aChangeOfBoardKeepsWhatTheScreenRemembers() {
        val theme = mutableStateOf(BoardTheme.GRASS)
        val remembered = mutableListOf<Pair<BoardTheme, Any>>()
        val layout = BackdropLayout()
        rule.activity.setContent {
            SnakeMathTheme {
                BoardBackground(theme.value, layout, listOf("SWIPE TO MOVE")) {
                    val token = remember { Any() }
                    // Read here too, so that a change of board composes this content again.
                    val board = theme.value
                    SideEffect { remembered += board to token }
                }
            }
        }
        for (next in BoardTheme.entries + BoardTheme.GRASS) {
            rule.runOnIdle { theme.value = next }
            rule.waitForIdle()
        }
        assertTrue("Changed ${remembered.size} times", remembered.size > 3)
        assertEquals("The content was made again", 1, remembered.map { it.second }.distinct().size)

        // The same on the game screen, where the wallet may name the board after the round has opened.
        host()
        show(classicFixture(GamePhase.RUNNING))
        val board = rule.onNodeWithTag("classic_board").fetchSemanticsNode().id
        show(classicFixture(GamePhase.RUNNING).copy(boardTheme = BoardTheme.SNOW))
        assertEquals("The board was made again", board,
            rule.onNodeWithTag("classic_board").fetchSemanticsNode().id)
    }

    @Test fun theSceneryIsMadeOnceAndNotDrawnAgainWhileTheSnakeMoves() {
        for (theme in listOf(BoardTheme.SNOW, BoardTheme.NIGHT)) {
            val classic = classicFixture(GamePhase.RUNNING).copy(boardTheme = theme)
            host()
            show(classic)
            awaitScenery(theme)
            val before = drawn
            assertTrue("$theme is drawn", before > 0)
            for (step in 1..20) {
                rule.runOnIdle { fraction.floatValue = step / 20f }
                rule.waitForIdle()
            }
            assertEquals("$theme drawn again while the snake moved", before, drawn)
            show(classicFixture(GamePhase.PAUSED).copy(boardTheme = theme))
            show(classic)
            // Retry is another session of the same screen.
            show(classic.copy(sessionId = 2))
            show(classicFixture(GamePhase.GAME_OVER).copy(boardTheme = theme))
            Thread.sleep(500)
            assertEquals("$theme made again", 1, baked.size)

            val math = mdasFixture(GamePhase.RUNNING).copy(boardTheme = theme)
            host()
            show(math)
            awaitScenery(theme)
            show(math.asking(questionFor(MathExpression(listOf(19, 81, 9),
                listOf(MathOperator.ADD, MathOperator.DIVIDE)))))
            show(math.copy(round = math.mdas.copy(lastAnswer = AnsweredQuestion(1, math.mdas.question,
                math.mdas.question.answer))))
            show(mdasFixture(GamePhase.PAUSED).copy(boardTheme = theme))
            show(math.copy(sessionId = 2))
            Thread.sleep(500)
            assertEquals("$theme made again in Math Fruits", 1, baked.size)
        }
    }

    private fun contrastWithCream(color: Int): Double {
        fun luminance(c: Int): Double {
            fun linear(part: Int): Double {
                val v = part / 255.0
                return if (v <= .04045) v / 12.92 else ((v + .055) / 1.055).pow(2.4)
            }
            return .2126 * linear(Color.red(c)) + .7152 * linear(Color.green(c)) + .0722 * linear(Color.blue(c))
        }
        return (luminance(0xF7F2BB) + .05) / (luminance(color) + .05)
    }

    @Test fun nothingBrightLiesUnderTheLineBelowTheBoard() {
        val failures = mutableListOf<String>()
        val sizes = listOf(Triple(390, 844, 1f), Triple(411, 891, 1f), Triple(360, 640, 2f),
            Triple(320, 568, 1.3f), Triple(360, 728, 1.5f), Triple(1280, 800, 1f), Triple(1024, 704, 2f))
        for ((width, height, text) in sizes) for (theme in BoardTheme.entries - BoardTheme.GRASS) {
            val solved = mdasFixture().let {
                it.copy(round = it.mdas.copy(lastAnswer = AnsweredQuestion(1, it.mdas.question,
                    it.mdas.question.answer)))
            }
            for ((name, state) in listOf("classic" to classicFixture(), "math" to mdasFixture(),
                "answered" to solved)) {
                host(width, height, text)
                show(state.copy(boardTheme = theme))
                awaitScenery(theme)
                val line = if (name == "classic") rule.onNodeWithText("SWIPE TO MOVE") else
                    rule.onNodeWithTag("mdas_message")
                // Where the letters are: Math Fruits' line is as wide as the screen, mostly empty.
                val node = line.fetchSemanticsNode()
                val results = mutableListOf<TextLayoutResult>()
                line.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(results) }
                val letters = results.single()
                val origin = rule.onNodeWithTag("viewport").fetchSemanticsNode().positionInRoot
                // Both lines are centred, so each is measured about the middle of its box.
                val middle = node.positionInRoot.x - origin.x + node.size.width / 2f
                // The line's box holds the text in its middle.
                val top = node.positionInRoot.y - origin.y + (node.size.height - letters.size.height) / 2
                val (made, room) = baked.last()
                var worst = 99.0
                var color = 0
                var seenPixels = 0
                for (row in 0 until letters.lineCount) {
                    val half = (letters.getLineRight(row) - letters.getLineLeft(row)) / 2
                    for (y in (top + letters.getLineTop(row)).toInt().coerceAtLeast(0)
                        until (top + letters.getLineBottom(row)).toInt().coerceAtMost(made.height)) {
                        for (x in (middle - half).toInt().coerceAtLeast(0)
                            until (middle + half).toInt().coerceAtMost(made.width)) {
                            seenPixels++
                            val seen = contrastWithCream(made.getPixel(x, y))
                            if (seen < worst) { worst = seen; color = made.getPixel(x, y) }
                        }
                    }
                }
                assertTrue("$theme $name ${width}x$height: nothing of the line was looked at", seenPixels > 500)
                val where = "$theme $name ${width}x$height text=$text"
                Log.i("T044", "$where: contrast $worst on ${hex(color)}, middle $middle, box ${node.size}, " +
                    "pixels $seenPixels, floor ${room?.floor}")
                if (worst < 4.5) failures += "$where: $worst on ${hex(color)}"
            }
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    @Suppress("DEPRECATION")
    @Test fun otherScreensStayGreenAfterANightRound() {
        val coins = FakeCoinRepository(CoinsState.Ready(0, bought = setOf(BoardTheme.NIGHT),
            chosen = mapOf(ShopKind.BOARD to BoardTheme.NIGHT)))
        val devices = GameDevices(FakeVibration(), { FakeSounds() }, { FakeMusic() })
        rule.runOnUiThread {
            rule.activity.setContent {
                CompositionLocalProvider(LocalBackdropObserver provides
                    BackdropObserver({ picture, room -> baked += picture to room })) {
                    SnakeMathTheme {
                        SnakeMathNavHost(rememberNavController(), coins = coins,
                            bestScores = FakeBestScoreRepository(), settings = FakeSettingsRepository(),
                            devices = devices)
                    }
                }
            }
        }
        val density = rule.activity.resources.displayMetrics.density
        fun behind() = screen().getPixel((4 * density).toInt(), (120 * density).toInt())
        rule.waitForIdle()
        val home = behind()
        val bar = rule.activity.window.navigationBarColor
        assertTrue("Home ${hex(home)}", isOf(BoardTheme.GRASS, home))

        rule.onNodeWithTag("mode_card_classic").performClick()
        rule.waitUntil(20_000) { baked.isNotEmpty() }
        rule.waitForIdle()
        val game = behind()
        assertTrue("Game ${hex(game)}", isOf(BoardTheme.NIGHT, game))
        assertEquals("The scenery runs behind the navigation bar", 0,
            rule.runOnIdle { Color.alpha(rule.activity.window.navigationBarColor) })

        rule.onNodeWithContentDescription("Pause").performClick()
        rule.onNodeWithText("HOME").performClick()
        rule.waitForIdle()
        val after = behind()
        assertTrue("Home after the round ${hex(after)}", far(home, after) <= 3)
        assertEquals("The bar is as it was", bar, rule.runOnIdle { rule.activity.window.navigationBarColor })
    }

    private fun parts(bitmap: Bitmap, matches: (Int, Int, Int) -> Boolean): Float {
        var count = 0
        for (y in 0 until bitmap.height) for (x in 0 until bitmap.width) {
            val c = bitmap.getPixel(x, y)
            if (matches(Color.red(c), Color.green(c), Color.blue(c))) count++
        }
        return count.toFloat() / (bitmap.width * bitmap.height)
    }

    private fun picture(tag: String): Bitmap {
        rule.waitUntil(20_000) {
            rule.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
        rule.waitForIdle()
        return rule.captureWindow(rule.onNodeWithTag(tag, useUnmergedTree = true))
    }

    @Test fun theCardPicturesShowThePlayersSnakeOnTheirBoard() {
        val orange: (Int, Int, Int) -> Boolean = { r, g, b -> r > 200 && g in 90..180 && b < 80 }
        val blue: (Int, Int, Int) -> Boolean = { r, g, b -> b > 180 && r < 110 && g > 90 }
        val lime: (Int, Int, Int) -> Boolean = { r, g, b -> g > 180 && r in 120..200 && b < 70 }
        val snowy: (Int, Int, Int) -> Boolean = { r, g, b -> r > 160 && g > 190 && b > 210 }
        val sandy: (Int, Int, Int) -> Boolean = { r, g, b -> r > 190 && g in 140..200 && b in 60..140 }
        val grassy: (Int, Int, Int) -> Boolean = { r, g, b -> g > 90 && g > r + 40 && g > b + 40 && g < 180 }

        host()
        show(classicFixture(GamePhase.PAUSED).copy(skin = SnakeSkin.TIGER, boardTheme = BoardTheme.SNOW))
        var seen = picture("pause_picture_tiger_snow")
        assertTrue("A tiger ${parts(seen, orange)}", parts(seen, orange) > .05f)
        assertTrue("On snow ${parts(seen, snowy)}", parts(seen, snowy) > .3f)

        host()
        show(classicFixture(GamePhase.GAME_OVER).copy(skin = SnakeSkin.BERRY, boardTheme = BoardTheme.DESERT))
        seen = picture("result_picture_berry_desert")
        assertTrue("A berry snake ${parts(seen, blue)}", parts(seen, blue) > .05f)
        assertTrue("On sand ${parts(seen, sandy)}", parts(seen, sandy) > .3f)

        host()
        show(mdasFixture(GamePhase.PAUSED))
        seen = picture("pause_picture_leafy_grass")
        assertTrue("Leafy ${parts(seen, lime)}", parts(seen, lime) > .05f)
        assertTrue("On grass ${parts(seen, grassy)}", parts(seen, grassy) > .3f)
    }

    /** How long a card's picture takes to make off the main thread, at the size of a phone's card. */
    @Test fun timeTheCardPictures() {
        val scene = PictureScene(BoardRect(-.2, -.3, 9.2, 3.3),
            listOf(4 to 1, 3 to 1, 3 to 0, 4 to 0, 5 to 0, 6 to 0, 6 to 1, 6 to 2, 5 to 2, 4 to 2, 3 to 2, 2 to 2)
                .map { PictureCell(it.first, it.second) },
            (1 downTo -4).map { PictureCell(it, 2) }, .52f, grows = true)
        val resources = rule.activity.resources
        for (theme in BoardTheme.entries) {
            val times = (0 until 6).map {
                val start = System.nanoTime()
                renderPicture(resources, SnakeSkin.LEAFY, scene, 1154, 430, theme)
                (System.nanoTime() - start) / 1e6
            }
            Log.i("T044", "card picture $theme: first ${times.first()} ms, median ${times.drop(1).sorted()[2]} ms")
        }
    }

    /** How long the plain colour shows before the scenery of a large phone's screen is ready. */
    @Test fun timeTheScenery() {
        val width = 1440
        val height = 3120
        val room = BackdropRoom(411f, 867f, 342f, 796f, 796f, emptyList(), rail = false)
        for (theme in BoardTheme.entries - BoardTheme.GRASS) {
            val scene = backdropOf(theme)
            val times = (0 until 4).map {
                val start = System.nanoTime()
                val picture = if (scene == null) renderNight(rule.activity.resources, width, height,
                        BackdropBox(120f, 806f, 291f, 833f), 3.5f)
                    else renderBackdrop(scene, room, width, height, 3.5f)
                val time = (System.nanoTime() - start) / 1e6
                picture.recycle()
                time
            }
            Log.i("T044", "scenery $theme: first ${times.first()} ms, median ${times.drop(1).sorted()[1]} ms")
        }
    }
}
