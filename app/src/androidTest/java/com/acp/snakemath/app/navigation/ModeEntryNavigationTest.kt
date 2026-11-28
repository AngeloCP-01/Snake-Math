package com.acp.snakemath.app.navigation

import androidx.activity.compose.setContent
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.ComposeNavigator
import androidx.navigation.testing.TestNavHostController
import androidx.navigation.toRoute
import com.acp.snakemath.app.MainActivity
import com.acp.snakemath.core.ui.theme.SnakeMathTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class ModeEntryNavigationTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private fun host(): TestNavHostController {
        lateinit var controller: TestNavHostController
        rule.activity.setContent {
            val context = LocalContext.current
            controller = remember { TestNavHostController(context).apply { navigatorProvider.addNavigator(ComposeNavigator()) } }
            SnakeMathTheme { SnakeMathNavHost(controller) }
        }
        rule.waitForIdle()
        rule.onNodeWithText("PLAY").performClick()
        return controller
    }
    private fun node(label: String) = rule.onNode(hasText(label) or hasContentDescription(label))
    private fun click(label: String) { val target = node(label); if (!target.isDisplayed()) target.performScrollTo(); target.performClick() }
    private fun action(label: String): () -> Boolean = node(label).fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
    private fun back() = rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }

    @Test fun classicAndEveryMdasLevelCarryExactConfiguration() {
        val controller = host()
        click("CLASSIC")
        rule.onNodeWithText("Gameplay is not available yet.").assertIsDisplayed()
        rule.runOnIdle { assertEquals(Game("CLASSIC"), controller.currentBackStackEntry!!.toRoute<Game>()) }
        click("Back to modes")
        for ((label, value) in listOf("Easy" to "EASY", "Medium" to "MEDIUM", "Hard" to "HARD")) {
            click("MDAS")
            rule.runOnIdle { assertTrue(controller.currentDestination!!.hasRoute<Difficulty>()) }
            click(label); click("PLAY")
            rule.runOnIdle { assertEquals(Game("MDAS", value), controller.currentBackStackEntry!!.toRoute<Game>()) }
            back()
            rule.onNodeWithText(label).assertIsSelected()
            click("Back to modes")
        }
    }

    @Test fun sameTurnSelectionAndMixedStartsUseFirstActionAndLatestLevel() {
        val controller = host()
        val classic = action("CLASSIC")
        val mdas = action("MDAS")
        rule.runOnIdle { mdas(); classic(); mdas() }
        rule.runOnIdle { assertEquals(1, controller.currentBackStack.value.count { it.destination.hasRoute<Difficulty>() }) }
        val hard = action("Hard")
        val start = action("PLAY")
        rule.runOnIdle { hard(); start(); classic(); start() }
        rule.runOnIdle {
            assertEquals(Game("MDAS", "HARD"), controller.currentBackStackEntry!!.toRoute<Game>())
            assertEquals(1, controller.currentBackStack.value.count { it.destination.hasRoute<Game>() })
        }
    }

    @Test fun classicReturnRetainsHardAndHomeDiscardsIt() {
        host()
        click("MDAS"); rule.onNodeWithText("Easy").assertIsSelected()
        click("Hard"); click("Back to modes"); click("CLASSIC"); click("Back to modes")
        click("MDAS"); rule.onNodeWithText("Hard").assertIsSelected()
        click("PLAY"); click("Home")
        click("PLAY"); click("MDAS"); rule.onNodeWithText("Easy").assertIsSelected()
        click("Hard"); click("Back to modes"); click("Back to Home")
        click("PLAY"); click("MDAS"); rule.onNodeWithText("Easy").assertIsSelected()
    }

    @Test fun departedEntryCallbacksCannotAffectNewerScreens() {
        val controller = host()
        val oldClassic = action("CLASSIC")
        val oldMdas = action("MDAS")
        val oldBack = action("Back to Home")
        click("MDAS")
        val oldHard = action("Hard")
        val oldPlay = action("PLAY")
        val oldDiffBack = action("Back to modes")
        click("PLAY")
        val oldReturn = action("Back to modes")
        val oldHome = action("Home")
        click("Home"); click("Settings")
        rule.runOnIdle { oldHard(); oldPlay(); oldDiffBack(); oldClassic(); oldMdas(); oldBack(); oldReturn(); oldHome() }
        rule.runOnIdle { assertTrue(controller.currentDestination!!.hasRoute<Settings>()) }
    }

    @Test fun oldDifficultyCallbacksCannotChangeRestoredVisit() {
        val controller = host()
        click("MDAS")
        val staleHard = action("Hard")
        val stalePlay = action("PLAY")
        val staleBack = action("Back to modes")
        click("Back to modes"); click("MDAS"); click("Medium")
        rule.runOnIdle { staleHard(); stalePlay(); staleBack() }
        rule.onNodeWithText("Medium").assertIsSelected()
        rule.runOnIdle { assertTrue(controller.currentDestination!!.hasRoute<Difficulty>()) }
    }

    @Test fun invalidTypedRoutesReturnToOneModesEntry() {
        val controller = host()
        for (route in listOf(Game("UNKNOWN"), Game("CLASSIC", "EASY"), Game("MDAS"), Game("MDAS", "UNKNOWN"))) {
            rule.runOnIdle { controller.navigate(route) }
            rule.waitForIdle()
            rule.runOnIdle {
                assertTrue(controller.currentDestination!!.hasRoute<Modes>())
                assertEquals(1, controller.currentBackStack.value.count { it.destination.hasRoute<Modes>() })
            }
        }
    }

    @Test fun orphanDifficultyRecoversOneModesAboveOriginalHome() {
        val controller = host()
        rule.runOnIdle { controller.popBackStack<Home>(false); controller.navigate(Difficulty) }
        rule.waitForIdle()
        rule.runOnIdle {
            assertTrue(controller.currentDestination!!.hasRoute<Modes>())
            assertEquals(1, controller.currentBackStack.value.count { it.destination.hasRoute<Home>() })
            assertEquals(1, controller.currentBackStack.value.count { it.destination.hasRoute<Modes>() })
            assertEquals(0, controller.currentBackStack.value.count { it.destination.hasRoute<Difficulty>() })
        }
        click("MDAS"); rule.onNodeWithText("Easy").assertIsSelected()
    }

    @Test fun injectedValidGameWithoutDifficultyUsesActualHistory() {
        val controller = host()
        rule.runOnIdle { controller.navigate(Game("MDAS", "HARD")) }
        back()
        rule.runOnIdle { assertTrue(controller.currentDestination!!.hasRoute<Modes>()) }
        rule.runOnIdle { controller.popBackStack<Home>(false); controller.navigate(Game("CLASSIC")) }
        click("Back to modes")
        rule.runOnIdle {
            assertTrue(controller.currentDestination!!.hasRoute<Modes>())
            assertEquals(1, controller.currentBackStack.value.count { it.destination.hasRoute<Home>() })
        }
    }

    @Test fun systemBackTraversesBothFlowsAndRetainsLevel() {
        host(); click("CLASSIC"); back()
        rule.onNodeWithText("Modes").assertIsDisplayed()
        click("MDAS"); click("Hard"); click("PLAY"); back()
        rule.onNodeWithText("Hard").assertIsSelected()
        back(); rule.onNodeWithText("Modes").assertIsDisplayed()
        back(); rule.onNodeWithText("PLAY").assertIsDisplayed()
    }

    @Test fun repeatedMixedReturnsKeepFirstTargetAndOriginalHome() {
        val controller = host()
        click("MDAS")
        val staleHard = action("Hard")
        click("Back to modes")
        val start = action("CLASSIC")
        rule.runOnIdle { start(); staleHard() }
        val back = action("Back to modes")
        val home = action("Home")
        rule.runOnIdle { back(); home(); back() }
        rule.onNodeWithText("Modes").assertIsDisplayed()
        click("MDAS"); rule.onNodeWithText("Easy").assertIsSelected(); click("PLAY")
        val backAgain = action("Back to modes")
        val homeAgain = action("Home")
        rule.runOnIdle { homeAgain(); backAgain(); homeAgain() }
        rule.runOnIdle {
            assertTrue(controller.currentDestination!!.hasRoute<Home>())
            assertEquals(1, controller.currentBackStack.value.count { it.destination.hasRoute<Home>() })
            assertEquals(0, controller.currentBackStack.value.count { it.destination.hasRoute<Modes>() || it.destination.hasRoute<Difficulty>() || it.destination.hasRoute<Game>() })
        }
    }
}
