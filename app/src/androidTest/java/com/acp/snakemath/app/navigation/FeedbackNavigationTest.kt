package com.acp.snakemath.app.navigation

import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.navigation.compose.rememberNavController
import com.acp.snakemath.app.MainActivity
import com.acp.snakemath.core.ui.drawing.RENDERER_RUN_EXTRA
import com.acp.snakemath.core.ui.drawing.WithClassicRendererExperiment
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
import org.junit.Rule
import org.junit.Test
import com.acp.snakemath.testutil.FakeCoinRepository

/** Sounds through the app's navigation. Settings, scores and devices are fakes. */
class FeedbackNavigationTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private val settings = FakeSettingsRepository()
    private val sounds = FakeSounds()
    private val vibration = FakeVibration()
    private val devices = GameDevices(vibration, { sounds }, { FakeMusic() })
    private val scores = FakeBestScoreRepository()

    private fun host(intent: Intent = Intent()): ComponentActivity.() -> Unit {
        val content: ComponentActivity.() -> Unit = {
            setContent {
                WithClassicRendererExperiment(intent) {
                    SnakeMathTheme {
                        SnakeMathNavHost(rememberNavController(), coins = FakeCoinRepository(), bestScores = scores, settings = settings,
                            devices = devices)
                    }
                }
            }
        }
        rule.runOnUiThread { rule.activity.content() }
        rule.waitForIdle()
        return content
    }

    private fun click(label: String) {
        val node = rule.onNode(hasText(label) or hasContentDescription(label))
        if (!node.isDisplayed()) node.performScrollTo()
        node.performClick()
    }

    /** Sounds play off the main thread, so give a late or unwanted one time to arrive. */
    private fun assertTaps(count: Int) {
        rule.waitForIdle()
        rule.waitUntil(5_000) { sounds.played.size >= count }
        Thread.sleep(300)
        assertEquals(List(count) { GameFeedback.TAP }, sounds.played.toList())
    }

    @Test fun buttonsTick() {
        host()
        var taps = 0
        for (label in listOf("Settings", "Back to Home", "PLAY", "Play Classic Apple", "Pause", "RESUME")) {
            click(label)
            assertTaps(++taps)
        }
        settings.change { it.copy(sound = false) }
        for (label in listOf("Pause", "HOME", "Settings", "Back to Home")) click(label)
        assertTaps(taps)
    }

    @Test fun recreationKeepsOneOwner() {
        val content = host()
        click("PLAY"); click("Play Classic Apple")
        rule.onNodeWithText("SWIPE TO MOVE").assertIsDisplayed()
        rule.waitUntil(5_000) { sounds.loads == 1 }
        assertTaps(2)
        rule.activityRule.scenario.recreateWith(content)
        rule.waitForIdle()
        rule.onNodeWithText("PAUSED").assertIsDisplayed()
        assertTaps(2)
        assertEquals(1, sounds.loads)
        assertEquals(0, sounds.releases)
    }

    @Test fun experimentLaunchIsSilent() {
        host(Intent().putExtra(RENDERER_RUN_EXTRA, "T029-feedback"))
        click("PLAY"); click("Play Classic Apple"); click("Pause")
        rule.waitForIdle()
        Thread.sleep(300)
        assertEquals(0, sounds.loads)
        assertEquals(emptyList<GameFeedback>(), sounds.played.toList())
        assertEquals(emptyList<GameFeedback>(), vibration.played.toList())
    }
}
