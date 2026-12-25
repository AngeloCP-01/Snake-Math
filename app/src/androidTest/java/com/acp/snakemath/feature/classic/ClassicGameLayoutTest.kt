package com.acp.snakemath.feature.classic

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.acp.snakemath.app.MainActivity
import android.content.Intent
import android.graphics.Color
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import com.acp.snakemath.core.model.BoardSize
import com.acp.snakemath.core.model.BoardTheme
import com.acp.snakemath.core.model.ClassicConfig
import com.acp.snakemath.core.model.Direction
import com.acp.snakemath.core.model.GridPoint
import com.acp.snakemath.core.ui.drawing.BoardLook
import com.acp.snakemath.core.ui.drawing.RENDERER_MODE_EXTRA
import com.acp.snakemath.core.ui.drawing.RENDERER_RUN_EXTRA
import com.acp.snakemath.core.ui.drawing.WithClassicRendererExperiment
import com.acp.snakemath.feature.game.GameUiState
import com.acp.snakemath.testutil.captureWindow
import kotlin.math.abs
import com.acp.snakemath.core.ui.theme.SnakeMathTheme
import com.acp.snakemath.feature.game.GamePhase
import com.acp.snakemath.feature.home.assertFullyContained
import com.acp.snakemath.feature.home.assertOneLine
import com.acp.snakemath.feature.home.assertTextFits
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class ClassicGameLayoutTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    @Test fun wideLayoutRetainsCompactLogo() {
        rule.activity.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f,1f)) {
                Box(Modifier.requiredSize(1024.dp,704.dp).consumeWindowInsets(WindowInsets.safeDrawing)) {
                    SnakeMathTheme { ClassicGameScreen(classicFixture(config = ClassicConfig.tablet()),{ 0f },{},{},{},{},{}) }
                }
            }
        }
        rule.onNodeWithText("SNAKE",substring = true).assertIsDisplayed()
    }
    @Test fun phoneTabletAndResizedTabletKeepControlsAndSquareBoard() {
        for ((w,h,tablet) in listOf(Triple(320,504,false),Triple(390,780,false),
            Triple(1024,704,true),Triple(360,576,true))) for (scale in listOf(1f,2f)) {
            rule.activity.setContent {
                CompositionLocalProvider(LocalDensity provides Density(1f,scale)) {
                    Box(Modifier.requiredSize(w.dp,h.dp).testTag("viewport").consumeWindowInsets(WindowInsets.safeDrawing)) {
                        SnakeMathTheme { ClassicGameScreen(classicFixture(config = if (tablet) ClassicConfig.tablet() else ClassicConfig.phone()),
                            { 0f }, {}, {}, {}, {}, {}) }
                    }
                }
            }
            val viewport = rule.onNodeWithTag("viewport").getUnclippedBoundsInRoot()
            val pause = rule.onNodeWithContentDescription("Pause")
            assertFullyContained(pause,viewport)
            assertTrue((pause.getUnclippedBoundsInRoot().right - pause.getUnclippedBoundsInRoot().left) >= 48.dp)
            assertTrue((pause.getUnclippedBoundsInRoot().bottom - pause.getUnclippedBoundsInRoot().top) >= 48.dp)
            val board = rule.onNodeWithTag("classic_board")
            assertFullyContained(board,viewport)
            assertTrue((board.getUnclippedBoundsInRoot().bottom - board.getUnclippedBoundsInRoot().top) > 100.dp)
            val bounds = board.getUnclippedBoundsInRoot()
            val size = if (tablet) ClassicConfig.tablet().board else ClassicConfig.phone().board
            val margin = margin(tablet)
            val horizontalCell = ((bounds.right - bounds.left).value - margin) / size.columns
            val verticalCell = ((bounds.bottom - bounds.top).value - margin) / size.rows
            assertEquals("Playable cells must remain square",horizontalCell,verticalCell,.1f)
            assertTextFits(rule.onNodeWithText("COINS", useUnmergedTree = true))
            for (label in listOf("SCORE","0","SWIPE TO MOVE"))
                assertTextFits(rule.onNodeWithText(label))
            assertTextFits(rule.onNodeWithText("+0", useUnmergedTree = true))
            assertNoTexts()
        }
    }
    /** On both sides, the frame and the ring of ground inside it, which is narrow on phones. */
    private fun margin(tablet: Boolean) = if (tablet) 28f else 15f

    private fun assertNoTexts() {
        for (text in listOf("CLASSIC APPLE", "Collect apples.", "Wrap around"))
            rule.onNodeWithText(text, substring = true, useUnmergedTree = true).assertDoesNotExist()
    }

    private fun host(width: Int, height: Int, scale: Float, state: () -> GameUiState) {
        rule.activity.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, scale)) {
                Box(Modifier.requiredSize(width.dp, height.dp).testTag("viewport")
                    .consumeWindowInsets(WindowInsets.safeDrawing)) {
                    SnakeMathTheme { ClassicGameScreen(state(), { 0f }, {}, {}, {}, {}, {}) }
                }
            }
        }
    }

    private fun bounds(node: SemanticsNodeInteraction) = node.getUnclippedBoundsInRoot()

    private fun large(tablet: Boolean, score: Int, coins: Int): GameUiState {
        val fixture = classicFixture(config = if (tablet) ClassicConfig.tablet() else ClassicConfig.phone())
        return fixture.copy(round = fixture.classic.copy(score = score, coins = coins), best = 2390)
    }

    @Test fun theBoardTakesTheRoomLeftAndNothingOverlaps() {
        val failures = mutableListOf<String>()
        for ((width, height) in listOf(360 to 640, 360 to 780, 390 to 844, 411 to 891, 1024 to 704, 1280 to 800))
            for (scale in listOf(1f, 2f)) {
                val tablet = width > height
                val where = "${width}x$height text=$scale"
                try {
                    val shown = mutableStateOf(large(tablet, 0, 0))
                    host(width, height, scale) { shown.value }
                    // Where the labels stand before the numbers grow.
                    val labels = listOf("COINS", "SCORE").map { bounds(rule.onNodeWithText(it, useUnmergedTree = true)) }
                    val boardBefore = bounds(rule.onNodeWithTag("classic_board"))
                    rule.runOnIdle { shown.value = large(tablet, 2390, 240) }
                    assertEquals("A label moved as the numbers grew", labels,
                        listOf("COINS", "SCORE").map { bounds(rule.onNodeWithText(it, useUnmergedTree = true)) })
                    assertEquals("The board moved as the numbers grew", boardBefore,
                        bounds(rule.onNodeWithTag("classic_board")))
                    assertLayout(tablet, width, height)
                } catch (failure: AssertionError) { failures += "$where: ${failure.message}" }
            }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    private fun assertLayout(tablet: Boolean, width: Int, height: Int) {
        assertNoTexts()
        val viewport = bounds(rule.onNodeWithTag("viewport"))
        val board = assertFullyContained(rule.onNodeWithTag("classic_board"), viewport)
        val size = if (tablet) ClassicConfig.tablet().board else ClassicConfig.phone().board
        val across = ((board.right - board.left).value - margin(tablet)) / size.columns
        val down = ((board.bottom - board.top).value - margin(tablet)) / size.rows
        assertEquals("Squares", across, down, .1f)
        val hint = assertFullyContained(rule.onNodeWithText("SWIPE TO MOVE"), viewport)
        assertTrue("The board covers the hint: $board / $hint", board.bottom <= hint.top + .5.dp)
        val pause = assertFullyContained(rule.onNodeWithContentDescription("Pause"), viewport)
        val coins = assertFullyContained(rule.onNodeWithContentDescription("240 coins this round"), viewport)
        val best = assertFullyContained(rule.onNodeWithContentDescription("Best, 2390"), viewport)
        val score = assertFullyContained(rule.onNodeWithText("2390"), viewport)
        val label = assertFullyContained(rule.onNodeWithText("SCORE"), viewport)
        for (text in listOf("COINS", "SCORE", "2390", "SWIPE TO MOVE"))
            assertTextFits(rule.onNodeWithText(text, useUnmergedTree = text != "2390"))
        assertTextFits(rule.onNodeWithText("+240", useUnmergedTree = true))
        assertOneLine(rule.onNodeWithText("+240", useUnmergedTree = true))
        assertOneLine(rule.onNodeWithText("2390"))
        assertTrue("Coins, score and best in a row: $coins / $score / $best",
            coins.right <= minOf(score.left, label.left) + .5.dp && maxOf(score.right, label.right) <= best.left + .5.dp)
        assertTrue("The three values run together: $coins / $score / $best",
            score.left - coins.right >= 4.dp && best.left - score.right >= 4.dp)
        val header = listOf(coins, best, score, label, pause)
        val rail = tablet
        if (rail) {
            assertTrue("The board stands beside the top bar", header.all { it.right <= board.left + .5.dp })
        } else {
            assertTrue("Pause after best", best.right <= pause.left + .5.dp)
            assertTrue("The top bar covers the board: $header / $board", header.all { it.bottom <= board.top + .5.dp })
            // 16 dp at each side, unless the height allows less; then the board takes all of it.
            val byWidth = abs((board.right - board.left).value - (width - 32f)) <= 1f
            if (byWidth) assertEquals("Centred", 16f, board.left.value, .5f)
            else {
                val top = header.maxOf { it.bottom }
                assertTrue("The board leaves height free: $board between $top and ${hint.top}",
                    board.top - top <= 24.dp && hint.top - board.bottom <= 9.dp)
                assertEquals("Centred", width / 2f, (board.left + board.right).value / 2, 1f)
            }
        }
    }

    @Test fun thePhonesBoardIsTwelveByTwentyFromSideToSide() {
        host(411, 891, 1f) { classicFixture() }
        assertEquals(BoardSize(12, 20), classicFixture().classic.board)
        val board = bounds(rule.onNodeWithTag("classic_board"))
        assertEquals(16f, board.left.value, .5f)
        assertEquals(395f, board.right.value, .5f)
        assertEquals((379f - 15f) / 12 * 20 + 15, (board.bottom - board.top).value, 1f)
    }

    /** The cells meet the frame, so what is drawn in a corner cell must keep to the frame's rounded corner. */
    @Test fun theCornerCellsKeepInsideTheRoundedFrame() {
        val board = ClassicConfig.phone().board
        for (ordinary in listOf(true, false)) {
            val cells = (0 until board.rows).map { GridPoint(0, it) }
            val config = ClassicConfig(board, cells, Direction.UP)
            rule.activity.setContent {
                val screen = @Composable {
                    SnakeMathTheme { ClassicGameScreen(classicFixture(GamePhase.RUNNING, config), { .5f },
                        {}, {}, {}, {}, {}) }
                }
                if (ordinary) screen() else WithClassicRendererExperiment(
                    Intent().putExtra(RENDERER_MODE_EXTRA, "reference").putExtra(RENDERER_RUN_EXTRA, "test-corner"),
                ) { screen() }
            }
            rule.waitForIdle()
            val picture = rule.captureWindow(rule.onNodeWithTag("classic_board"))
            val density = rule.activity.resources.displayMetrics.density
            val frame = BoardLook.of(BoardTheme.GRASS).frame
            // Just inside the cells' corner, which is outside the rounded field, at both ends of the column.
            for ((name, y) in listOf("top" to (8 * density).toInt(),
                "bottom" to picture.height - 1 - (8 * density).toInt())) {
                val seen = picture.getPixel((8 * density).toInt(), y)
                val far = maxOf(abs(Color.red(seen) - Color.red(frame)), abs(Color.green(seen) - Color.green(frame)),
                    abs(Color.blue(seen) - Color.blue(frame)))
                assertTrue("${if (ordinary) "ordinary" else "reference"} $name corner #%06X is not the frame"
                    .format(seen and 0xFFFFFF), far <= 6)
            }
        }
    }

    @Test fun scoresFitTheHeader() {
        for ((w,h,tablet) in listOf(Triple(320,504,false),Triple(390,780,false),
            Triple(1024,704,true),Triple(360,576,true))) for (scale in listOf(1f,2f)) {
            fun bestHeight(score: Int, best: Int) = headerBestHeight(w,h,tablet,scale,score,best)
            val zero = bestHeight(0,0)
            for ((score,best) in listOf(550 to 990, 1890 to 3170))
                assertEquals("Best wrapped: ${w}x$h text=$scale score=$score best=$best",zero,bestHeight(score,best),.5f)
        }
    }
    /** Checks that the header and board stay inside the viewport, and returns the height of the best slot. */
    private fun headerBestHeight(w: Int, h: Int, tablet: Boolean, scale: Float, score: Int, best: Int): Float {
        val fixture = classicFixture(config = if (tablet) ClassicConfig.tablet() else ClassicConfig.phone())
        val state = fixture.copy(round = fixture.classic.copy(score = score), best = best)
        rule.activity.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f,scale)) {
                Box(Modifier.requiredSize(w.dp,h.dp).testTag("viewport").consumeWindowInsets(WindowInsets.safeDrawing)) {
                    SnakeMathTheme { ClassicGameScreen(state,{ 0f },{},{},{},{},{}) }
                }
            }
        }
        val viewport = rule.onNodeWithTag("viewport").getUnclippedBoundsInRoot()
        assertFullyContained(rule.onNodeWithContentDescription("Pause"),viewport)
        assertFullyContained(rule.onNodeWithTag("classic_board"),viewport)
        assertTextFits(rule.onNodeWithText("$score"))
        assertOneLine(rule.onNodeWithText("$score"))
        val bounds = assertFullyContained(rule.onNodeWithContentDescription("Best, $best"),viewport)
        return (bounds.bottom - bounds.top).value
    }
    @Test fun largeTextOverlaysAllowAllActionsWithinViewport() {
        for (phase in listOf(GamePhase.PAUSED,GamePhase.GAME_OVER,GamePhase.COMPLETED)) {
            rule.activity.setContent {
                CompositionLocalProvider(LocalDensity provides Density(1f,2f)) {
                    Box(Modifier.requiredSize(320.dp,440.dp).consumeWindowInsets(WindowInsets.safeDrawing)) {
                        SnakeMathTheme { ClassicGameScreen(classicFixture(phase),{ 0f },{},{},{},{},{}) }
                    }
                }
            }
            for (action in if (phase == GamePhase.PAUSED) listOf("RESUME","RESTART","HOME") else listOf("TRY AGAIN","HOME")) {
                val node = rule.onNodeWithText(action)
                if (!node.isDisplayed()) node.performScrollTo()
                node.assertIsDisplayed().assertHeightIsAtLeast(48.dp)
            }
        }
    }
    @Test fun gradualPhysicalDragOnCardTextRevealsHome() {
        var homes = 0
        rule.activity.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f,2f)) {
                Box(Modifier.requiredSize(320.dp,220.dp).consumeWindowInsets(WindowInsets.safeDrawing)) {
                    SnakeMathTheme { ClassicGameScreen(classicFixture(GamePhase.PAUSED),{ 0f },{},{},{},{},{ homes++ }) }
                }
            }
        }
        assertFalse("Fixture must require scrolling",rule.onNodeWithText("HOME").isDisplayed())
        rule.onNodeWithText("PAUSED").performTouchInput {
            down(center)
            repeat(5) { moveBy(Offset(0f,-1f)); advanceEventTime(16) }
            repeat(30) { moveBy(Offset(0f,-6f)); advanceEventTime(16) }
            up()
        }
        rule.onNodeWithText("HOME").assertIsDisplayed().performTouchInput { click() }
        rule.runOnIdle { assertEquals(1,homes) }
    }
}
