package com.acp.snakemath.feature.classic

import androidx.activity.compose.setContent
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.compose.ComposeNavigator
import androidx.navigation.testing.TestNavHostController
import androidx.lifecycle.ViewModelProvider
import com.acp.snakemath.app.navigation.SnakeMathNavHost
import com.acp.snakemath.feature.game.GameViewModel
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.acp.snakemath.app.MainActivity
import com.acp.snakemath.core.ui.theme.SnakeMathTheme
import com.acp.snakemath.feature.game.GamePhase
import com.acp.snakemath.core.model.ClassicConfig
import com.acp.snakemath.core.model.GridPoint
import com.acp.snakemath.core.model.Direction
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assume.assumeTrue
import java.io.File
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import com.acp.snakemath.testutil.FakeCoinRepository

class ClassicGameScreenTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private val actions = mutableListOf<String>()
    @Test fun freshHomePlayClassicCreatesThreeCellReadyOwner() {
        lateinit var controller: TestNavHostController
        rule.runOnUiThread {
            rule.activity.setContent {
                val context = LocalContext.current
                controller = remember { TestNavHostController(context).apply {
                    navigatorProvider.addNavigator(ComposeNavigator())
                } }
                SnakeMathTheme { SnakeMathNavHost(controller, coins = FakeCoinRepository()) }
            }
        }
        rule.onNodeWithTag("mode_card_classic").performClick()
        rule.onNodeWithText("SWIPE TO MOVE").assertIsDisplayed()
        rule.runOnIdle {
            val owner = ViewModelProvider(controller.currentBackStackEntry!!)[GameViewModel::class.java]
            val state = owner.uiState.value
            val phone = state.classic.config.board.columns == 12
            assertEquals(if (phone) 20 else 16, state.classic.config.board.rows)
            val headX = if (phone) 7 else 11
            val row = if (phone) 10 else 8
            assertEquals(listOf(GridPoint(headX, row), GridPoint(headX-1, row), GridPoint(headX-2, row)), state.classic.snake)
            assertEquals(GamePhase.READY, state.phase)
            assertEquals(Direction.RIGHT, state.classic.direction)
            assertNull(state.interval.startedAtMillis)
            assertEquals(0, state.classic.score)
        }
    }
    private fun show(phase: GamePhase = GamePhase.READY) {
        rule.activity.setContent { SnakeMathTheme {
            ClassicGameScreen(classicFixture(phase), { 0f }, {}, { actions += "pause" },
                { actions += "resume" }, { actions += "restart" }, { actions += "home" })
        } }
    }
    @Test fun readyShowsCoinsScoreAndBestWithoutModeNameOrHelp() {
        show()
        rule.onNodeWithText("CLASSIC APPLE").assertDoesNotExist()
        rule.onNodeWithText("Collect apples.", substring = true).assertDoesNotExist()
        rule.onNodeWithText("COINS", useUnmergedTree = true).assertIsDisplayed()
        rule.onNodeWithContentDescription("0 coins this round").assertIsDisplayed()
        rule.onNodeWithText("0").assertIsDisplayed()
        rule.onNodeWithContentDescription("Best, unavailable").assertIsDisplayed()
        rule.onNodeWithText("SWIPE TO MOVE").assertIsDisplayed()
        rule.onNodeWithText("Wrap around", substring = true).assertDoesNotExist()
        rule.onNodeWithText("MATH FRUITS").assertDoesNotExist()
        rule.onNodeWithContentDescription("Pause").performClick()
        rule.runOnIdle { assertEquals(listOf("pause"), actions) }
    }
    @Test fun theRoundsCoinsStandBeforeTheScoreInTheTopBar() {
        val coins = mutableStateOf(0)
        rule.activity.setContent { SnakeMathTheme {
            val state = classicFixture(GamePhase.RUNNING)
            ClassicGameScreen(state.copy(round = state.classic.copy(coins = coins.value)), { 0f }, {}, {}, {}, {}, {})
        } }
        rule.onNodeWithContentDescription("0 coins this round").assertIsDisplayed()
        rule.onNodeWithText("+0", useUnmergedTree = true).assertIsDisplayed()
        rule.runOnIdle { coins.value = 1 }
        rule.onNodeWithContentDescription("1 coin this round").assertIsDisplayed()
        rule.runOnIdle { coins.value = 11 }
        rule.onNodeWithText("+11", useUnmergedTree = true).assertIsDisplayed()
        val count = rule.onNodeWithContentDescription("11 coins this round").getUnclippedBoundsInRoot()
        val score = rule.onNodeWithText("SCORE").getUnclippedBoundsInRoot()
        val best = rule.onNodeWithContentDescription("Best, unavailable").getUnclippedBoundsInRoot()
        assertTrue("COINS, SCORE, BEST: $count / $score / $best", count.right <= score.left &&
            score.right <= best.left && count.top < score.bottom && score.top < count.bottom)
    }
    @Test fun pauseForwardsActionsAndBlocksBoardSemantics() {
        show(GamePhase.PAUSED)
        rule.onNodeWithText("PAUSED").assertIsDisplayed()
        rule.onNodeWithText("RESUME").performClick()
        rule.onNodeWithText("RESTART").performClick()
        rule.onNodeWithText("HOME").performClick()
        rule.onNodeWithContentDescription("Pause").assertDoesNotExist()
        rule.onNodeWithContentDescription("Snake game board. Food: apple").assertDoesNotExist()
        rule.runOnIdle { assertEquals(listOf("resume", "restart", "home"), actions) }
    }
    @Test fun lossShowsLastScoreAndRetry() {
        show(GamePhase.GAME_OVER)
        rule.onNodeWithText("GAME OVER").assertIsDisplayed()
        rule.onNodeWithContentDescription("Best score, unavailable").assertIsDisplayed()
        rule.onNodeWithText("TRY AGAIN").performClick()
        rule.onNodeWithText("HOME").performClick()
        rule.runOnIdle { assertEquals(listOf("restart", "home"), actions) }
    }
    private fun show(phase: GamePhase, best: Int) {
        rule.activity.setContent { SnakeMathTheme {
            ClassicGameScreen(classicFixture(phase).copy(best = best), { 0f }, {}, {}, {}, {}, {})
        } }
    }
    @Test fun headerShowsTheSavedBest() {
        show(GamePhase.READY, 120)
        rule.onNodeWithContentDescription("Best, 120").assertIsDisplayed()
    }
    @Test fun resultsShowTheSavedBest() {
        show(GamePhase.GAME_OVER, 120)
        rule.onNodeWithContentDescription("Best score, 120").assertIsDisplayed()
    }
    @Test fun completionShowsActualFinalScore() {
        show(GamePhase.COMPLETED)
        rule.onNodeWithText("BOARD COMPLETE").assertIsDisplayed()
        rule.onNodeWithText("10").assertIsDisplayed()
        rule.onNodeWithText("GAME OVER").assertDoesNotExist()
    }
    @Test fun captureClassicStatesForNativeReview() {
        assumeTrue("Opt-in capture fixture",InstrumentationRegistry.getArguments().getString("capture") == "true")
        val config = if (rule.activity.resources.configuration.smallestScreenWidthDp >= 600) ClassicConfig.tablet() else ClassicConfig.phone()
        val output = File(rule.activity.filesDir,"t009").apply { mkdirs() }
        for (phase in GamePhase.entries) {
            rule.activity.setContent { SnakeMathTheme {
                ClassicGameScreen(classicFixture(phase,config),{ .375f },{},{},{},{},{})
            } }
            rule.waitForIdle()
            val bitmap = rule.onRoot().captureToImage().asAndroidBitmap()
            File(output,"native-${phase.name.lowercase()}.png").outputStream().use {
                bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)
            }
        }
        val board = config.board
        for (direction in Direction.entries) {
            val snake = (0..5).map { index -> when (direction) {
                Direction.RIGHT -> GridPoint(board.columns-1-index,8)
                Direction.LEFT -> GridPoint(index,8)
                Direction.UP -> GridPoint(board.columns/2,index)
                Direction.DOWN -> GridPoint(board.columns/2,board.rows-1-index)
            } }
            val edgeConfig = ClassicConfig(board,snake,direction)
            rule.activity.setContent { SnakeMathTheme {
                ClassicGameScreen(classicFixture(GamePhase.RUNNING,edgeConfig),{ .5f },{},{},{},{},{})
            } }
            rule.waitForIdle()
            File(output,"native-wrap-${direction.name.lowercase()}.png").outputStream().use {
                rule.onRoot().captureToImage().asAndroidBitmap().compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)
            }
        }
    }
}
