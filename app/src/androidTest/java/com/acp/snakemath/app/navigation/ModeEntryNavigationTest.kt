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
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.Lifecycle
import com.acp.snakemath.feature.game.GameViewModel
import com.acp.snakemath.testutil.FakeCoinRepository

class ModeEntryNavigationTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private fun host(): TestNavHostController {
        lateinit var controller: TestNavHostController
        rule.runOnUiThread {
            rule.activity.setContent {
                val context = LocalContext.current
                controller = remember { TestNavHostController(context).apply { navigatorProvider.addNavigator(ComposeNavigator()) } }
                SnakeMathTheme { SnakeMathNavHost(controller, coins = FakeCoinRepository()) }
            }
        }
        rule.waitForIdle()
        return controller
    }
    private fun node(label: String) = rule.onNode(hasText(label) or hasContentDescription(label) or hasTestTag(label))
    private fun click(label: String) { val target = node(label); if (!target.isDisplayed()) target.performScrollTo(); target.performClick() }
    private fun action(label: String): () -> Boolean = node(label).fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
    private fun back() {
        rule.waitForIdle()
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.waitForIdle()
    }

    @Test fun classicAndEveryMdasLevelCarryExactConfiguration() {
        val controller = host()
        click("mode_card_classic")
        rule.onNodeWithText("SWIPE TO MOVE").assertIsDisplayed()
        rule.runOnIdle { assertEquals(Game("CLASSIC"), controller.currentBackStackEntry!!.toRoute<Game>()) }
        rule.runOnIdle {
            val entry = controller.currentBackStackEntry!!
            val owner = ViewModelProvider(entry)[GameViewModel::class.java]
            assertEquals("Classic destination lifecycle",Lifecycle.State.RESUMED,entry.lifecycle.currentState)
            assertTrue("Classic foreground owner: ${owner.uiState.value}",owner.uiState.value.foregroundEligible)
            val tablet = rule.activity.resources.configuration.smallestScreenWidthDp >= 600
            assertEquals(if (tablet) 20 else 12,owner.uiState.value.classic.config.board.columns)
            assertEquals(if (tablet) 16 else 20,owner.uiState.value.classic.config.board.rows)
            assertEquals(if (tablet) android.content.res.Configuration.ORIENTATION_LANDSCAPE
                else android.content.res.Configuration.ORIENTATION_PORTRAIT,rule.activity.resources.configuration.orientation)
        }
        back(); click("HOME")
        for ((label, value) in listOf("Easy" to "EASY", "Medium" to "MEDIUM", "Hard" to "HARD")) {
            click("mode_card_mdas")
            rule.runOnIdle { assertTrue(controller.currentDestination!!.hasRoute<Difficulty>()) }
            click(label); click("Back to Home"); click("mode_card_mdas")
            rule.onNodeWithText(label).assertIsSelected()
            click("PLAY")
            rule.runOnIdle { assertEquals(Game("MDAS", value), controller.currentBackStackEntry!!.toRoute<Game>()) }
            back(); click("HOME")
        }
    }

    @Test fun sameTurnSelectionAndMixedStartsUseFirstActionAndLatestLevel() {
        val controller = host()
        val classic = action("mode_card_classic")
        val mdas = action("mode_card_mdas")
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

    @Test fun homeRetainsHardAfterFinishingEitherMode() {
        host()
        click("mode_card_mdas"); rule.onNodeWithText("Easy").assertIsSelected()
        click("Hard"); click("Back to Home"); click("mode_card_classic"); back(); click("HOME")
        click("mode_card_mdas"); rule.onNodeWithText("Hard").assertIsSelected()
        click("PLAY"); back(); click("HOME")
        click("mode_card_mdas"); rule.onNodeWithText("Hard").assertIsSelected()
    }

    @Test fun repeatedClassicActionStartsOnlyOneRound() {
        val controller = host()
        val classic = action("mode_card_classic")
        rule.runOnIdle { repeat(3) { classic() } }
        rule.onNodeWithText("SWIPE TO MOVE").assertIsDisplayed()
        rule.runOnIdle {
            assertEquals(Game("CLASSIC"), controller.currentBackStackEntry!!.toRoute<Game>())
            assertEquals(1, controller.currentBackStack.value.count { it.destination.hasRoute<Game>() })
        }
    }

    @Test fun departedEntryCallbacksCannotAffectNewerScreens() {
        val controller = host()
        val oldClassic = action("mode_card_classic")
        val oldMdas = action("mode_card_mdas")
        val oldSettings = action("SETTINGS")
        click("mode_card_mdas")
        val oldHard = action("Hard")
        val oldPlay = action("PLAY")
        val oldDiffBack = action("Back to Home")
        click("PLAY"); back()
        val oldResume = action("RESUME")
        val oldRestart = action("RESTART")
        val oldHome = action("HOME")
        click("HOME"); click("SETTINGS")
        rule.runOnIdle { oldHard(); oldPlay(); oldDiffBack(); oldClassic(); oldMdas(); oldSettings(); oldResume(); oldRestart(); oldHome() }
        rule.runOnIdle { assertTrue(controller.currentDestination!!.hasRoute<Settings>()) }
    }

    @Test fun oldDifficultyCallbacksCannotChangeRestoredVisit() {
        val controller = host()
        click("mode_card_mdas")
        val staleHard = action("Hard")
        val stalePlay = action("PLAY")
        val staleBack = action("Back to Home")
        click("Back to Home"); click("mode_card_mdas"); click("Medium")
        rule.runOnIdle { staleHard(); stalePlay(); staleBack() }
        rule.onNodeWithText("Medium").assertIsSelected()
        rule.runOnIdle { assertTrue(controller.currentDestination!!.hasRoute<Difficulty>()) }
    }

    @Test fun invalidTypedRoutesReturnToOneHomeEntry() {
        val controller = host()
        for (route in listOf(Game("UNKNOWN"), Game("CLASSIC", "EASY"), Game("MDAS"), Game("MDAS", "UNKNOWN"))) {
            click("mode_card_mdas")
            rule.runOnIdle { controller.navigate(route) }
            rule.waitForIdle()
            rule.runOnIdle {
                assertTrue(controller.currentDestination!!.hasRoute<Home>())
                assertEquals(1, controller.currentBackStack.value.count { it.destination.hasRoute<Home>() })
                assertEquals(0, controller.currentBackStack.value.count {
                    it.destination.hasRoute<Difficulty>() || it.destination.hasRoute<Game>()
                })
            }
        }
    }

    @Test fun orphanDifficultyRecoversHome() {
        val controller = host()
        rule.runOnIdle { controller.navigate(Difficulty) { popUpTo<Home> { inclusive = true } } }
        rule.waitForIdle()
        rule.runOnIdle {
            assertTrue(controller.currentDestination!!.hasRoute<Home>())
            assertEquals(1, controller.currentBackStack.value.count { it.destination.hasRoute<Home>() })
            assertEquals(0, controller.currentBackStack.value.count { it.destination.hasRoute<Difficulty>() })
        }
        click("mode_card_mdas"); rule.onNodeWithText("Easy").assertIsSelected()
    }

    @Test fun injectedValidGameWithoutDifficultyUsesActualHistory() {
        val controller = host()
        rule.runOnIdle { controller.navigate(Game("MDAS", "HARD")) }
        back()
        rule.onNodeWithText("PAUSED").assertIsDisplayed()
        click("HOME")
        rule.runOnIdle {
            assertTrue(controller.currentDestination!!.hasRoute<Home>())
            assertEquals(0, controller.currentBackStack.value.count { it.destination.hasRoute<Game>() })
        }
        rule.runOnIdle { controller.navigate(Game("CLASSIC")) }
        back(); click("HOME")
        rule.runOnIdle {
            assertTrue(controller.currentDestination!!.hasRoute<Home>())
            assertEquals(1, controller.currentBackStack.value.count { it.destination.hasRoute<Home>() })
        }
    }

    @Test fun systemBackTraversesBothFlowsAndRetainsLevel() {
        host(); click("mode_card_classic"); back()
        rule.onNodeWithText("PAUSED").assertIsDisplayed()
        back(); rule.onNodeWithText("PAUSED").assertIsDisplayed()
        click("RESTART"); rule.onNodeWithText("SWIPE TO MOVE").assertIsDisplayed()
        back(); click("HOME")
        click("mode_card_mdas"); click("Hard"); click("PLAY"); back()
        rule.onNodeWithText("PAUSED").assertIsDisplayed()
        back(); rule.onNodeWithText("PAUSED").assertIsDisplayed()
        click("HOME")
        click("mode_card_mdas"); click("Hard"); back(); click("mode_card_mdas")
        rule.onNodeWithText("Hard").assertIsSelected()
        back(); rule.onNodeWithTag("mode_card_mdas").assertIsDisplayed()
    }

    @Test fun repeatedMixedReturnsKeepFirstTargetAndOriginalHome() {
        val controller = host()
        click("mode_card_mdas")
        val staleHard = action("Hard")
        click("Back to Home")
        val start = action("mode_card_classic")
        rule.runOnIdle { start(); staleHard() }
        back()
        val restart = action("RESTART")
        val oldHome = action("HOME")
        rule.runOnIdle { restart(); oldHome() }
        rule.onNodeWithText("SWIPE TO MOVE").assertIsDisplayed()
        back(); val home = action("HOME")
        rule.runOnIdle { oldHome(); home(); home() }
        rule.onNodeWithTag("mode_card_classic").assertIsDisplayed()
        click("mode_card_mdas"); rule.onNodeWithText("Easy").assertIsSelected(); click("PLAY")
        back()
        val restartAgain = action("RESTART")
        val homeAgain = action("HOME")
        rule.runOnIdle { homeAgain(); restartAgain(); homeAgain() }
        rule.runOnIdle {
            assertTrue(controller.currentDestination!!.hasRoute<Home>())
            assertEquals(1, controller.currentBackStack.value.count { it.destination.hasRoute<Home>() })
            assertEquals(0, controller.currentBackStack.value.count { it.destination.hasRoute<Difficulty>() || it.destination.hasRoute<Game>() })
        }
    }
}
