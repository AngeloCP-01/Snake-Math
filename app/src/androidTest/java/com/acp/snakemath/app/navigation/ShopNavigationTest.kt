package com.acp.snakemath.app.navigation

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import com.acp.snakemath.app.MainActivity
import com.acp.snakemath.core.model.BoardTheme
import com.acp.snakemath.core.model.ShopItem
import com.acp.snakemath.core.model.SnakeSkin
import com.acp.snakemath.core.ui.theme.SnakeMathTheme
import com.acp.snakemath.data.repository.CoinsState
import com.acp.snakemath.data.repository.boardTheme
import com.acp.snakemath.data.repository.snake
import com.acp.snakemath.feature.game.GameDevices
import com.acp.snakemath.testutil.FakeBestScoreRepository
import com.acp.snakemath.testutil.FakeCoinRepository
import com.acp.snakemath.testutil.FakeMusic
import com.acp.snakemath.testutil.FakeSettingsRepository
import com.acp.snakemath.testutil.FakeSounds
import com.acp.snakemath.testutil.FakeVibration
import com.acp.snakemath.testutil.captureWindow
import com.acp.snakemath.testutil.recreateWith
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** The shop through the app's navigation. The wallet, settings, scores and devices are fakes. */
class ShopNavigationTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private val coins = FakeCoinRepository(CoinsState.Ready(240))
    private val devices = GameDevices(FakeVibration(), { FakeSounds() }, { FakeMusic() })
    private lateinit var controller: NavHostController

    private val content: ComponentActivity.() -> Unit = {
        setContent {
            SnakeMathTheme {
                val navigation = rememberNavController()
                controller = navigation
                SnakeMathNavHost(navigation, coins = coins, bestScores = FakeBestScoreRepository(),
                    settings = FakeSettingsRepository(), devices = devices)
            }
        }
    }

    private fun start() = rule.runOnUiThread { rule.activity.content() }
    private fun card(item: ShopItem) = rule.onNodeWithTag("shop_card_${item.id}")
    private fun action() = rule.onNodeWithTag("shop_action")

    private fun assertShops(count: Int) = rule.runOnIdle {
        assertEquals(count, controller.currentBackStack.value.count { it.destination.hasRoute<Shop>() })
    }

    @Test fun repeatedTapsOpenOneShopAndBothBacksReturnHome() {
        start()
        val tap = rule.onNodeWithText("SHOP").fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
        rule.runOnIdle { repeat(3) { tap() } }
        assertShops(1)
        rule.onNodeWithContentDescription("Back to Home").performClick()
        rule.onNodeWithText("PLAY").assertIsDisplayed()
        assertShops(0)
        rule.onNodeWithText("SHOP").performClick()
        assertShops(1)
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.onNodeWithText("PLAY").assertIsDisplayed()
        assertShops(0)
    }

    @Test fun theBoardsTabAndBoardSurviveRecreationAndAUsedOneReachesTheRound() {
        start()
        rule.onNodeWithText("SHOP").performClick()
        card(SnakeSkin.BERRY).performClick()
        rule.onNodeWithTag("shop_tab_board").performClick()
        card(BoardTheme.SNOW).performClick()
        rule.activityRule.scenario.recreateWith(content)
        rule.waitForIdle()
        rule.onNodeWithTag("shop_tab_board").assertIsSelected()
        card(BoardTheme.SNOW).assertIsSelected()
        action().performClick()
        action().performClick()
        card(BoardTheme.SNOW).assertContentDescriptionEquals("SNOW, in use")
        assertEquals(BoardTheme.SNOW, coins.state.value.boardTheme)
        // The snake looked at on the other tab is still there.
        rule.onNodeWithTag("shop_tab_snake").performClick()
        card(SnakeSkin.BERRY).assertIsSelected()
        rule.onNodeWithContentDescription("Back to Home").performClick()
        rule.onNodeWithText("PLAY").performClick()
        rule.onNodeWithContentDescription("Play Classic Apple").performClick()
        val board = rule.onNodeWithContentDescription("Snake game board. Food: carrot")
        board.assertIsDisplayed()
        // A quiet place near the top left is snow, not grass.
        val picture = rule.captureWindow(board)
        val colour = picture.getPixel(picture.width / 5, picture.height / 5)
        assertTrue("Snow on the board: ${Integer.toHexString(colour)}",
            android.graphics.Color.red(colour) > 170 && android.graphics.Color.blue(colour) > 190)
    }

    @Test fun theShownSnakeSurvivesRecreationAndAUsedOneReachesTheRound() {
        start()
        rule.onNodeWithText("SHOP").performClick()
        card(SnakeSkin.TIGER).performClick()
        rule.activityRule.scenario.recreateWith(content)
        rule.waitForIdle()
        card(SnakeSkin.TIGER).assertIsSelected()
        action().performClick()
        action().performClick()
        card(SnakeSkin.TIGER).assertContentDescriptionEquals("TIGER, in use")
        assertEquals(SnakeSkin.TIGER, coins.state.value.snake)
        rule.onNodeWithContentDescription("Back to Home").performClick()
        // The shop opens again on the snake in use.
        rule.onNodeWithText("SHOP").performClick()
        card(SnakeSkin.TIGER).assertIsSelected()
        rule.onNodeWithContentDescription("Back to Home").performClick()
        rule.onNodeWithText("PLAY").performClick()
        rule.onNodeWithContentDescription("Play Classic Apple").performClick()
        rule.onNodeWithContentDescription("Snake game board. Food: apple").assertIsDisplayed()
        rule.runOnIdle { assertTrue(controller.currentDestination!!.hasRoute<Game>()) }
    }
}
