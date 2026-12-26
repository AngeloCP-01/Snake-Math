package com.acp.snakemath.app.navigation

import androidx.activity.compose.setContent
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import com.acp.snakemath.app.MainActivity
import com.acp.snakemath.core.model.GameSettings
import com.acp.snakemath.core.ui.theme.SnakeMathTheme
import com.acp.snakemath.feature.game.GameDevices
import com.acp.snakemath.feature.game.GamePhase
import com.acp.snakemath.feature.game.GameUiState
import com.acp.snakemath.feature.game.GameViewModel
import com.acp.snakemath.testutil.FakeBestScoreRepository
import com.acp.snakemath.testutil.FakeMusic
import com.acp.snakemath.testutil.FakeSettingsRepository
import com.acp.snakemath.testutil.FakeSounds
import com.acp.snakemath.testutil.FakeVibration
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import com.acp.snakemath.testutil.FakeCoinRepository

/** The pause card's switches through the app's navigation. Settings, scores and devices are fakes. */
class PauseSoundNavigationTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private val settings = FakeSettingsRepository()
    private val music = FakeMusic()
    private val devices = GameDevices(FakeVibration(), { FakeSounds() }, { music })
    private lateinit var controller: NavHostController

    private val isSwitch = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch)

    private fun host() {
        rule.runOnUiThread {
            rule.activity.setContent {
                SnakeMathTheme {
                    val navigation = rememberNavController()
                    controller = navigation
                    SnakeMathNavHost(navigation, coins = FakeCoinRepository(), bestScores = FakeBestScoreRepository(), settings = settings,
                        devices = devices)
                }
            }
        }
    }

    private fun click(label: String) {
        val node = rule.onNode(hasText(label) or hasContentDescription(label) or hasTestTag(label))
        if (!node.isDisplayed()) node.performScrollTo()
        node.performClick()
    }

    private fun cardSwitch(name: String) = rule.onNode(isSwitch and hasContentDescription(name))

    private fun toggle(name: String) {
        cardSwitch(name).performScrollTo().performClick()
        rule.waitForIdle()
    }

    private fun saved() = settings.state.value.settings

    private fun round(): GameUiState = rule.runOnIdle {
        ViewModelProvider(controller.currentBackStackEntry!!)[GameViewModel::class.java].uiState.value
    }

    /** The calls so far, after giving a late or unwanted one time to arrive. */
    private fun assertMusic(vararg calls: String) {
        rule.waitForIdle()
        rule.waitUntil(5_000) { music.calls.size >= calls.size }
        Thread.sleep(300)
        assertEquals(calls.toList(), music.calls.toList())
    }

    /** A running round asks for a frame all the time, so the test clock stops waiting for it. */
    private fun startAndPause(board: String) {
        rule.onNodeWithText("SWIPE TO MOVE").assertExists()
        rule.mainClock.autoAdvance = false
        rule.onNodeWithTag(board).performTouchInput { swipeUp() }
        rule.mainClock.advanceTimeBy(100)
        click("Pause")
        rule.mainClock.autoAdvance = true
        rule.onNodeWithText("PAUSED").assertIsDisplayed()
    }

    private fun resume() {
        rule.mainClock.autoAdvance = false
        click("RESUME")
        rule.mainClock.advanceTimeBy(100)
    }

    private fun pauseAgain() {
        click("Pause")
        rule.mainClock.autoAdvance = true
        rule.onNodeWithText("PAUSED").assertIsDisplayed()
    }

    @Test fun theCardAndSettingsShowTheSameChoices() {
        host()
        click("SETTINGS")
        click("Music, A tune while you play")
        click("Back to Home")
        click("mode_card_classic")
        startAndPause("classic_board")
        cardSwitch("Sound").assertIsOn()
        cardSwitch("Music").assertIsOff()

        toggle("Sound")
        toggle("Music")
        assertEquals(GameSettings(sound = false, music = true), saved())
        cardSwitch("Sound").assertIsOff()
        cardSwitch("Music").assertIsOn()
        click("HOME")

        click("SETTINGS")
        rule.onNode(isSwitch and hasContentDescription("Sound, Bites, wins and taps")).assertIsOff()
        rule.onNode(isSwitch and hasContentDescription("Music, A tune while you play")).assertIsOn()
        click("Sound, Bites, wins and taps")
        click("Back to Home")
        click("mode_card_classic")
        startAndPause("classic_board")
        cardSwitch("Sound").assertIsOn()
        cardSwitch("Music").assertIsOn()
    }

    @Test fun musicStaysSilentWhilePausedAndFollowsTheChoiceAfterResume() {
        host()
        click("mode_card_classic")
        startAndPause("classic_board")
        assertMusic("play", "pause")
        for (change in 1..3) toggle("Music")
        assertEquals(false, saved().music)
        assertMusic("play", "pause")

        // Off: resuming stays silent.
        resume()
        assertMusic("play", "pause")
        pauseAgain()

        // On again: still silent until RESUME.
        toggle("Music")
        assertMusic("play", "pause")
        resume()
        assertMusic("play", "pause", "play")
        pauseAgain()
        assertMusic("play", "pause", "play", "pause")
    }

    @Test fun switchingLeavesTheRoundAlone() {
        for (math in listOf(false, true)) {
            host()
            if (math) { click("mode_card_mdas"); click("PLAY") } else click("mode_card_classic")
            startAndPause(if (math) "mdas_board" else "classic_board")
            val before = round()
            assertEquals(GamePhase.PAUSED, before.phase)
            toggle("Sound"); toggle("Music"); toggle("Music"); toggle("Sound")
            // The whole state: score, lives, snake, question and session.
            assertEquals(before, round())
            toggle("Sound"); toggle("Music")
            assertEquals(before, round())
            click("HOME")
            rule.waitForIdle()
            settings.change { GameSettings() }
        }
    }
}
