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
import com.acp.snakemath.core.model.GameSettings
import com.acp.snakemath.core.ui.theme.SnakeMathTheme
import com.acp.snakemath.feature.game.GameDevices
import com.acp.snakemath.feature.game.GameFeedback
import com.acp.snakemath.testutil.FakeBestScoreRepository
import com.acp.snakemath.testutil.FakeMusic
import com.acp.snakemath.testutil.FakeSettingsRepository
import com.acp.snakemath.testutil.FakeSounds
import com.acp.snakemath.testutil.FakeVibration
import com.acp.snakemath.testutil.recreateWith
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import com.acp.snakemath.testutil.FakeCoinRepository

/** The Settings screen through the app's navigation. Settings, scores and devices are fakes. */
class SettingsNavigationTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private val settings = FakeSettingsRepository()
    private val vibration = FakeVibration()
    private val devices = GameDevices(vibration, { FakeSounds() }, { FakeMusic() })

    private lateinit var controller: NavHostController

    private val content: ComponentActivity.() -> Unit = {
        setContent {
            SnakeMathTheme {
                val navigation = rememberNavController()
                controller = navigation
                SnakeMathNavHost(navigation, coins = FakeCoinRepository(), bestScores = FakeBestScoreRepository(), settings = settings,
                    devices = devices)
            }
        }
    }

    private fun openCredits() {
        rule.runOnUiThread { rule.activity.content() }
        click("SETTINGS")
        click("CREDITS")
        assertOnCredits()
    }

    private fun assertOnCredits() {
        rule.onNodeWithText("Sound effects: Kenney (kenney.nl)").assertExists()
        rule.runOnIdle { assertTrue(controller.currentDestination!!.hasRoute<Credits>()) }
    }

    private fun assertOnSettings() {
        rule.onNodeWithContentDescription("Sound, Bites, wins and taps").assertExists()
        rule.runOnIdle { assertTrue(controller.currentDestination!!.hasRoute<Settings>()) }
    }

    private fun systemBack() = rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }

    @Test fun bothBacksLeaveTheCreditsForSettingsAndThenHome() {
        openCredits()
        click("Back to Settings")
        assertOnSettings()
        click("CREDITS")
        assertOnCredits()
        systemBack()
        assertOnSettings()
        systemBack()
        rule.onNodeWithTag("mode_card_classic").assertIsDisplayed()
    }

    @Test fun creditsSurviveRecreation() {
        openCredits()
        rule.activityRule.scenario.recreateWith(content)
        rule.waitForIdle()
        assertOnCredits()
        click("Back to Settings")
        assertOnSettings()
    }

    @Test fun repeatedTapsOpenTheCreditsOnce() {
        rule.runOnUiThread { rule.activity.content() }
        click("SETTINGS")
        val button = rule.onNodeWithText("CREDITS")
        button.performScrollTo()
        val tap = button.fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
        rule.runOnIdle { repeat(3) { tap() } }
        assertOnCredits()
        rule.runOnIdle {
            assertEquals(1, controller.currentBackStack.value.count { it.destination.hasRoute<Credits>() })
        }
        click("Back to Settings")
        assertOnSettings()
    }

    private fun click(label: String) {
        val node = rule.onNode(hasText(label) or hasContentDescription(label) or hasTestTag(label))
        if (!node.isDisplayed()) node.performScrollTo()
        node.performClick()
    }

    private fun assertBuzzes() {
        rule.waitForIdle()
        rule.waitUntil(5_000) { vibration.played.isNotEmpty() }
        Thread.sleep(300)
        assertEquals(listOf(GameFeedback.EAT), vibration.played.toList())
    }

    @Test fun switchesChangeTheChoices() {
        rule.activity.setContent {
            SnakeMathTheme {
                SnakeMathNavHost(rememberNavController(), coins = FakeCoinRepository(), bestScores = FakeBestScoreRepository(),
                    settings = settings, devices = devices)
            }
        }
        click("SETTINGS")
        click("Sound, Bites, wins and taps")
        click("Vibration, A short buzz as you eat")
        rule.runOnIdle {
            assertEquals(GameSettings(sound = false, music = true, vibration = true), settings.state.value.settings)
        }
        assertBuzzes()
        click("Back to Home")
        click("SETTINGS")
        rule.onNodeWithContentDescription("Sound, Bites, wins and taps").assertIsOff()
        rule.onNodeWithContentDescription("Music, A tune while you play").assertIsOn()
        rule.onNodeWithContentDescription("Vibration, A short buzz as you eat").assertIsOn()
        assertBuzzes()
    }
}
