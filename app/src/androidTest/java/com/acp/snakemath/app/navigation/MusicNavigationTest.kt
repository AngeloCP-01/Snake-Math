package com.acp.snakemath.app.navigation

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.navigation.compose.rememberNavController
import com.acp.snakemath.app.MainActivity
import com.acp.snakemath.core.ui.theme.SnakeMathTheme
import com.acp.snakemath.feature.game.GameDevices
import com.acp.snakemath.testutil.FakeBestScoreRepository
import com.acp.snakemath.testutil.FakeMusic
import com.acp.snakemath.testutil.FakeSettingsRepository
import com.acp.snakemath.testutil.FakeSounds
import com.acp.snakemath.testutil.FakeVibration
import com.acp.snakemath.testutil.recreateWith
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import com.acp.snakemath.testutil.FakeCoinRepository

/** The round's music through the app's navigation. Settings, scores and devices are fakes. */
class MusicNavigationTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private val music = FakeMusic()
    @Volatile private var opened = 0
    private val devices = GameDevices(FakeVibration(), { FakeSounds() }, { opened++; music })
    private val settings = FakeSettingsRepository()
    private val scores = FakeBestScoreRepository()

    private val content: ComponentActivity.() -> Unit = {
        setContent {
            SnakeMathTheme {
                SnakeMathNavHost(rememberNavController(), coins = FakeCoinRepository(), bestScores = scores, settings = settings, devices = devices)
            }
        }
    }

    private fun click(label: String) {
        val node = rule.onNode(hasText(label) or hasContentDescription(label) or hasTestTag(label))
        if (!node.isDisplayed()) node.performScrollTo()
        node.performClick()
    }

    private fun awaitCalls(vararg calls: String) {
        rule.waitUntil(5_000) { music.calls.size >= calls.size }
        assertEquals(calls.toList(), music.calls.toList())
    }

    /** A running round asks for a frame all the time, so the test clock stops waiting for it. */
    private fun startRound() {
        rule.runOnUiThread { rule.activity.content() }
        click("mode_card_classic")
        rule.onNodeWithText("SWIPE TO MOVE").assertIsDisplayed()
        assertEquals(0, opened)
        rule.mainClock.autoAdvance = false
        rule.onNodeWithTag("classic_board").performTouchInput { swipeUp() }
        awaitCalls("play")
    }

    @Test fun recreationKeepsOnePlayer() {
        startRound()
        rule.activityRule.scenario.recreateWith(content)
        rule.mainClock.autoAdvance = true
        rule.onNodeWithText("PAUSED").assertIsDisplayed()
        awaitCalls("play", "pause")
        assertEquals(1, opened)
        rule.mainClock.autoAdvance = false
        click("RESUME")
        awaitCalls("play", "pause", "play")
        assertEquals(1, opened)
    }

    @Test fun leavingTheGameReleases() {
        startRound()
        click("Pause")
        rule.mainClock.autoAdvance = true
        awaitCalls("play", "pause")
        click("HOME")
        awaitCalls("play", "pause", "release")
        assertEquals(1, opened)
    }
}
