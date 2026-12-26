package com.acp.snakemath.app.navigation

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.SemanticsActions
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.ComposeNavigator
import androidx.navigation.testing.TestNavHostController
import com.acp.snakemath.core.ui.theme.SnakeMathTheme
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import com.acp.snakemath.app.MainActivity
import org.junit.Rule
import org.junit.Test
import com.acp.snakemath.testutil.FakeCoinRepository

class SnakeMathNavigationTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    @Test fun repeatedDifficultyBackRetainsHome() = assertRepeatedBack("mode_card_mdas")
    @Test fun repeatedSettingsBackRetainsHome() = assertRepeatedBack("SETTINGS")
    @Test fun staleSettingsActionCannotStackAfterDifficulty() = assertMixedActions("mode_card_mdas", "SETTINGS")
    @Test fun staleMathActionCannotStackAfterSettings() = assertMixedActions("SETTINGS", "mode_card_mdas")

    private fun controlledHost(): TestNavHostController {
        lateinit var controller: TestNavHostController
        setHostContent {
            val context = LocalContext.current
            controller = remember { TestNavHostController(context).apply {
                navigatorProvider.addNavigator(ComposeNavigator())
            } }
            SnakeMathTheme { SnakeMathNavHost(controller, coins = FakeCoinRepository()) }
        }
        rule.waitForIdle()
        return controller
    }

    private fun setHostContent(content: @Composable () -> Unit) {
        rule.runOnUiThread { rule.activity.setContent(content = content) }
    }

    private fun clickAction(label: String): () -> Boolean {
        val node = rule.onNode(hasText(label) or hasContentDescription(label) or hasTestTag(label))
        if (!node.isDisplayed()) node.performScrollTo()
        return node.fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
    }

    private fun assertRepeatedBack(label: String) {
        val controller = controlledHost()
        rule.onNode(hasText(label) or hasTestTag(label)).performClick()
        val back = clickAction("Back to Home")
        rule.runOnIdle { repeat(3) { back() } }
        rule.runOnIdle { assertTrue("Repeated Back must retain Home", controller.currentDestination?.hasRoute<Home>() == true) }
        rule.onNodeWithTag("mode_card_mdas").assertIsDisplayed()
    }

    private fun assertMixedActions(first: String, stale: String) {
        val controller = controlledHost()
        val firstAction = clickAction(first)
        val staleAction = clickAction(stale)
        rule.runOnIdle { firstAction(); staleAction(); firstAction() }
        rule.runOnIdle {
            assertTrue("First navigation must win", if (first == "mode_card_mdas") controller.currentDestination?.hasRoute<Difficulty>() == true
                else controller.currentDestination?.hasRoute<Settings>() == true)
            assertEquals(1, controller.currentBackStack.value.count { it.destination.hasRoute<Difficulty>() || it.destination.hasRoute<Settings>() })
        }
        rule.onNode(hasText("Back to Home") or hasContentDescription("Back to Home")).performClick()
        rule.runOnIdle { assertTrue(controller.currentDestination?.hasRoute<Home>() == true) }
    }

    @Test fun staleDifficultyBackCannotPopSettings() {
        val controller = controlledHost()
        rule.onNodeWithTag("mode_card_mdas").performClick()
        val staleBack = clickAction("Back to Home")
        rule.onNode(hasText("Back to Home") or hasContentDescription("Back to Home")).performClick()
        rule.onNodeWithText("SETTINGS").performClick()
        rule.runOnIdle { staleBack() }
        rule.runOnIdle { assertTrue(controller.currentDestination?.hasRoute<Settings>() == true) }
    }

    @Test fun homeIsStartAndRapidActionsKeepOneTarget() {
        lateinit var controller: TestNavHostController
        setHostContent {
            val context = LocalContext.current
            controller = remember { TestNavHostController(context).apply {
                navigatorProvider.addNavigator(ComposeNavigator())
            } }
            SnakeMathTheme { SnakeMathNavHost(controller, coins = FakeCoinRepository()) }
        }
        rule.runOnIdle { assertTrue(controller.currentDestination!!.hasRoute<Home>()) }
        for (label in listOf("mode_card_mdas", "SETTINGS")) {
            val click = clickAction(label)
            rule.runOnIdle { repeat(3) { click() } }
            rule.runOnIdle {
                assertTrue(if (label == "mode_card_mdas") controller.currentDestination!!.hasRoute<Difficulty>()
                    else controller.currentDestination!!.hasRoute<Settings>())
                assertEquals(1, controller.currentBackStack.value.count {
                    if (label == "mode_card_mdas") it.destination.hasRoute<Difficulty>() else it.destination.hasRoute<Settings>()
                })
            }
            rule.onNode(hasText("Back to Home") or hasContentDescription("Back to Home")).performClick()
            rule.runOnIdle { assertTrue(controller.currentDestination!!.hasRoute<Home>()) }
        }
    }

    @Test fun mathOpensDifficultyAndBackReturnsHome() {
        rule.onNodeWithTag("mode_card_mdas").performClick()
        rule.onNodeWithText("CHOOSE A LEVEL").assertIsDisplayed()
        rule.onNode(hasText("Back to Home") or hasContentDescription("Back to Home")).performClick()
        rule.onNodeWithTag("mode_card_mdas").assertIsDisplayed()
    }

    @Test fun settingsOpensSettingsAndSystemBackReturnsHome() {
        rule.onNodeWithText("SETTINGS").performClick()
        rule.onNodeWithContentDescription("Sound, Bites, wins and taps").assertIsDisplayed()
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.onNodeWithTag("mode_card_mdas").assertIsDisplayed()
    }
}
