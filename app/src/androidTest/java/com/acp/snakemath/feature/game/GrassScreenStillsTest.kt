package com.acp.snakemath.feature.game

import android.graphics.Bitmap
import android.util.Log
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.platform.app.InstrumentationRegistry
import com.acp.snakemath.app.MainActivity
import com.acp.snakemath.core.model.ClassicState
import com.acp.snakemath.core.ui.drawing.BoardEffects
import com.acp.snakemath.core.ui.drawing.LocalBoardEffects
import com.acp.snakemath.core.ui.drawing.WithClassicRendererExperiment
import com.acp.snakemath.core.ui.theme.SnakeMathTheme
import com.acp.snakemath.feature.classic.ClassicGameScreen
import com.acp.snakemath.feature.classic.classicFixture
import com.acp.snakemath.feature.mdas.MdasGameScreen
import com.acp.snakemath.feature.mdas.mdasFixture
import com.acp.snakemath.testutil.captureWindow
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

/**
 * Pictures of the GRASS game screens with everything standing still, and how long the pause card takes to
 * open. It uses nothing that builds before T-044 lack, so that the same test runs against both apps and the
 * pictures can be compared. Opt in with `-e t044Stills <folder>`.
 */
class GrassScreenStillsTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private val shown = mutableStateOf<GameUiState?>(null)
    private var hosted = 0

    private fun host() {
        val number = ++hosted
        rule.activity.setContent {
            key(number) {
                WithClassicRendererExperiment(rule.activity.intent) {
                    CompositionLocalProvider(LocalBoardEffects provides BoardEffects(animate = false)) {
                        SnakeMathTheme {
                            val state = shown.value ?: return@SnakeMathTheme
                            if (state.round is ClassicState) ClassicGameScreen(state, { 0f }, {}, {}, {}, {}, {})
                            else MdasGameScreen(state, { 0f }, {}, {}, {}, {}, {})
                        }
                    }
                }
            }
        }
    }

    @Test fun saveGrassScreens() {
        val folder = InstrumentationRegistry.getArguments().getString("t044Stills")
        assumeTrue("Opt-in capture", folder != null)
        val output = File(rule.activity.filesDir, "t044/$folder").apply { mkdirs() }
        val states = listOf("classic-ready" to classicFixture(), "classic-paused" to classicFixture(GamePhase.PAUSED),
            "classic-over" to classicFixture(GamePhase.GAME_OVER), "mdas-ready" to mdasFixture(),
            "mdas-paused" to mdasFixture(GamePhase.PAUSED, best = 340),
            "mdas-over" to mdasFixture(GamePhase.GAME_OVER, best = 340))
        for ((name, state) in states) {
            rule.runOnIdle { shown.value = null }
            host()
            rule.runOnIdle { shown.value = state }
            rule.waitForIdle()
            // Time for pictures that are made off the main thread.
            Thread.sleep(2000)
            rule.waitForIdle()
            File(output, "$name.png").outputStream().use {
                assertTrue(rule.captureWindow(rule.onRoot()).compress(Bitmap.CompressFormat.PNG, 100, it))
            }
        }
    }

    @Test fun timeOpeningThePauseCard() {
        assumeTrue("Opt-in timing", InstrumentationRegistry.getArguments().getString("t044Stills") != null)
        for ((name, running, paused) in listOf(
            Triple("classic", classicFixture(GamePhase.RUNNING), classicFixture(GamePhase.PAUSED)),
            Triple("mdas", mdasFixture(GamePhase.RUNNING), mdasFixture(GamePhase.PAUSED)))) {
            rule.runOnIdle { shown.value = running }
            host()
            rule.waitForIdle()
            val times = (0 until 24).map {
                rule.runOnIdle { shown.value = running }
                rule.waitForIdle()
                Thread.sleep(300)
                val start = System.nanoTime()
                rule.runOnIdle { shown.value = paused }
                rule.waitForIdle()
                (System.nanoTime() - start) / 1e6
            }.drop(4).sorted()
            Log.i("T044", "pause card $name: median ${times[times.size / 2]} ms, " +
                "quartiles ${times[times.size / 4]} and ${times[times.size * 3 / 4]}")
        }
    }
}
