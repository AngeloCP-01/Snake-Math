package com.acp.snakemath.app.navigation

import android.content.Intent
import androidx.activity.compose.setContent
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.ComposeNavigator
import androidx.navigation.testing.TestNavHostController
import com.acp.snakemath.app.MainActivity
import com.acp.snakemath.core.model.BestScores
import com.acp.snakemath.core.model.BoardSize
import com.acp.snakemath.core.model.GameMode
import com.acp.snakemath.core.model.MdasDifficulty
import com.acp.snakemath.core.ui.drawing.RENDERER_RUN_EXTRA
import com.acp.snakemath.core.ui.drawing.WithClassicRendererExperiment
import com.acp.snakemath.core.ui.theme.SnakeMathTheme
import com.acp.snakemath.data.repository.BestScoresState
import com.acp.snakemath.feature.game.GamePhase
import com.acp.snakemath.feature.game.GameViewModel
import com.acp.snakemath.testutil.FakeBestScoreRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import com.acp.snakemath.testutil.FakeCoinRepository

/** MDAS through the app's navigation. The scores are a fake's, so nothing reaches the score file. */
class MdasNavigationTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private val scores = FakeBestScoreRepository(BestScoresState.Ready(BestScores(classic = 20, mdas = 30)))
    private lateinit var controller: TestNavHostController

    private fun host(intent: Intent = Intent()) {
        rule.runOnUiThread {
            rule.activity.setContent {
                val context = LocalContext.current
                controller = remember { TestNavHostController(context).apply {
                    navigatorProvider.addNavigator(ComposeNavigator())
                } }
                WithClassicRendererExperiment(intent) {
                    SnakeMathTheme { SnakeMathNavHost(controller, coins = FakeCoinRepository(), bestScores = scores) }
                }
            }
        }
        rule.waitForIdle()
    }

    private fun click(label: String) {
        val node = rule.onNode(hasText(label) or hasContentDescription(label) or hasTestTag(label))
        if (!node.isDisplayed()) node.performScrollTo()
        node.performClick()
    }

    private fun back() {
        rule.waitForIdle()
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.waitForIdle()
    }

    private fun owner(): GameViewModel = rule.runOnIdle {
        ViewModelProvider(controller.currentBackStackEntry!!)[GameViewModel::class.java]
    }

    @Test fun everyLevelStartsItsOwnRound() {
        host()
        for ((label, level) in listOf("Easy" to MdasDifficulty.EASY, "Medium" to MdasDifficulty.MEDIUM,
            "Hard" to MdasDifficulty.HARD)) {
            click("mode_card_mdas"); click(label); click("PLAY")
            rule.onNodeWithText("SWIPE TO MOVE").assertIsDisplayed()
            val state = owner().uiState.value
            assertEquals(GamePhase.READY, state.phase)
            assertEquals(level, state.mdas.config.difficulty)
            val tablet = rule.activity.resources.configuration.smallestScreenWidthDp >= 600
            assertEquals(BoardSize(if (tablet) 20 else 12, 16), state.mdas.config.board)
            back(); click("HOME")
        }
    }

    @Test fun backPausesThenHomeLeaves() {
        host()
        click("mode_card_mdas"); click("Hard"); click("PLAY")
        back()
        rule.onNodeWithText("PAUSED").assertIsDisplayed()
        back()
        rule.onNodeWithText("PAUSED").assertIsDisplayed()
        click("HOME")
        rule.runOnIdle {
            assertTrue(controller.currentDestination!!.hasRoute<Home>())
            assertEquals(1, controller.currentBackStack.value.count { it.destination.hasRoute<Home>() })
            assertEquals(0, controller.currentBackStack.value.count { it.destination.hasRoute<Game>() })
        }
        click("mode_card_mdas")
        rule.onNodeWithText("Hard").assertIsSelected()
    }

    @Test fun mdasBestReachesHeaderAndHome() {
        host()
        click("mode_card_mdas"); click("PLAY")
        rule.onNodeWithContentDescription("Best, 30").assertIsDisplayed()
        rule.runOnIdle { scores.submit(GameMode.MDAS, 40) }
        rule.onNodeWithContentDescription("Best, 40").assertIsDisplayed()
        back(); click("HOME")
        rule.onNodeWithContentDescription("Play Math Fruits, Math best, 40").assertIsDisplayed()
        rule.onNodeWithContentDescription("Play Classic Apple, Classic best, 20").assertIsDisplayed()
    }

    @Test fun experimentLaunchDoesNotSaveMdas() {
        host(Intent().putExtra(RENDERER_RUN_EXTRA, "T027-navigation"))
        click("mode_card_mdas"); click("PLAY")
        rule.onNodeWithContentDescription("Best, unavailable").assertIsDisplayed()
        assertEquals(null, owner().uiState.value.best)
    }
}
