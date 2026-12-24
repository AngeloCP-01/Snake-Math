package com.acp.snakemath.feature.settings

import android.graphics.Bitmap
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.acp.snakemath.app.MainActivity
import com.acp.snakemath.core.model.GameSettings
import com.acp.snakemath.core.ui.components.LocalTapSound
import com.acp.snakemath.core.ui.theme.SnakeMathTheme
import com.acp.snakemath.feature.home.assertFullyContained
import com.acp.snakemath.feature.home.assertTextFits
import com.acp.snakemath.testutil.captureWindow
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class SettingsScreenTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private val events = mutableListOf<String>()
    private var shown = 0

    private val isSwitch = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch)
    private val saveFailedText = "Could not save. Your choices last until you close the app."

    private fun show(state: SettingsUiState, width: Int? = null, height: Int = 0, scale: Float = 1f) {
        val case = ++shown
        rule.activity.setContent {
            val screen = @androidx.compose.runtime.Composable {
                CompositionLocalProvider(LocalTapSound provides { events += "tick"; Unit }) {
                    SnakeMathTheme {
                        SettingsScreen(state, { events += "sound $it" }, { events += "music $it" },
                            { events += "vibration $it" }, { events += "credits" }, { events += "home" })
                    }
                }
            }
            // Each case starts fresh: without the key a case would keep the last one's scroll position.
            key(case) {
                if (width == null) screen() else CompositionLocalProvider(LocalDensity provides Density(1f, scale)) {
                    Box(Modifier.requiredSize(width.dp, height.dp).testTag("settings_viewport")
                        .consumeWindowInsets(WindowInsets.safeDrawing)) { screen() }
                }
            }
        }
        rule.waitForIdle()
    }

    @Test fun eachRowIsOneSwitch() {
        show(SettingsUiState(GameSettings(sound = true, music = false, vibration = false)))
        rule.onAllNodes(isSwitch).assertCountEquals(3)
        for ((label, help, value, call) in listOf(
            Row("Sound effects", "Apples, answers and little wins.", true, "sound false"),
            Row("Music", "A tune while you play.", false, "music true"),
            Row("Vibration", "A short buzz for apples, answers and mistakes.", false, "vibration true"))) {
            val row = rule.onNode(isSwitch and hasText(label))
            row.assert(hasText(help)).assertHeightIsAtLeast(48.dp)
            if (value) row.assertIsOn() else row.assertIsOff()
            events.clear()
            rule.onNodeWithText(label).performClick()
            rule.runOnIdle { assertEquals(listOf(call, "tick"), events) }
        }
    }

    @Test fun turningSoundOnTicks() {
        show(SettingsUiState(GameSettings(sound = false)))
        rule.onNodeWithText("Sound effects").performClick()
        rule.runOnIdle { assertEquals(listOf("sound true", "tick"), events) }
    }

    @Test fun missingVibratorShowsNoSwitch() {
        show(SettingsUiState(vibrationAvailable = false))
        rule.onAllNodes(isSwitch).assertCountEquals(2)
        rule.onNodeWithText("Vibration").assertIsDisplayed()
        rule.onNodeWithText("This device cannot vibrate.").assertIsDisplayed()
        rule.onNodeWithText("A short buzz for apples, answers and mistakes.").assertDoesNotExist()
    }

    @Test fun failedSaveIsAnnounced() {
        show(SettingsUiState(saveFailed = true))
        rule.onNodeWithText(saveFailedText)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
        show(SettingsUiState())
        rule.onNodeWithText(saveFailedText).assertDoesNotExist()
    }

    @Test fun titleIsAHeadingAndBackWorks() {
        show(SettingsUiState())
        rule.onNodeWithText("Settings").assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
        rule.onAllNodesWithContentDescription("Back to Home").assertCountEquals(1)
        rule.onNodeWithContentDescription("Back to Home").performClick()
        rule.runOnIdle { assertEquals(listOf("tick", "home"), events) }
    }

    @Test fun creditsButtonOpensTheCredits() {
        show(SettingsUiState())
        val button = rule.onNode(hasText("Credits") and hasClickAction())
        button.assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .assertHeightIsAtLeast(48.dp)
        button.performScrollTo().performClick()
        rule.runOnIdle { assertEquals(listOf("tick", "credits"), events) }
    }

    @Test fun everythingFits() {
        val states = mapOf(
            "all on" to SettingsUiState(GameSettings(vibration = true)),
            "no vibrator" to SettingsUiState(vibrationAvailable = false),
            "failed save" to SettingsUiState(saveFailed = true))
        val failures = mutableListOf<String>()
        for ((width, height) in listOf(320 to 504, 390 to 780, 1024 to 704)) {
            for (scale in listOf(1f, 1.5f, 2f)) for ((name, state) in states) {
                show(state, width, height, scale)
                val case = "${width}x$height at $scale, $name"
                if (name == "all on" && (width == 390 && scale == 2f || width == 1024 && scale == 1f)) {
                    saveShot("settings-${width}x$height-${scale.toInt()}x.png")
                }
                try {
                    checkFits(state, needsNoScroll = scale == 1f && !(width == 320 && state.saveFailed))
                } catch (failure: AssertionError) {
                    failures += "$case: ${failure.message}"
                }
            }
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    /** Only with -e smSettingsShots true: keeps the case on screen for the task's evidence. */
    private fun saveShot(name: String) {
        if (InstrumentationRegistry.getArguments().getString("smSettingsShots") != "true") return
        val shot = rule.captureWindow(rule.onNodeWithTag("settings_viewport"))
        File(rule.activity.cacheDir, name).outputStream().use {
            assertTrue(shot.compress(Bitmap.CompressFormat.PNG, 100, it))
        }
    }

    private fun checkFits(state: SettingsUiState, needsNoScroll: Boolean) {
        val viewport = rule.onNodeWithTag("settings_viewport").getUnclippedBoundsInRoot()
        val texts = rule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),
            useUnmergedTree = true)
        val switches = rule.onAllNodes(isSwitch)
        val textCount = texts.fetchSemanticsNodes().size
        val switchCount = switches.fetchSemanticsNodes().size
        assertEquals(if (state.vibrationAvailable) 3 else 2, switchCount)
        // Title, three rows of two, the note, the Credits button, any save message and, when shown, the heading.
        assertTrue("Only $textCount texts", textCount >= 9 + if (state.saveFailed) 1 else 0)

        // Positions are compared at one scroll position, before anything scrolls.
        val textBounds = List(textCount) { texts[it].getUnclippedBoundsInRoot() }
        val switchBounds = List(switchCount) { switches[it].getUnclippedBoundsInRoot() }
        val back = rule.onNodeWithContentDescription("Back to Home").getUnclippedBoundsInRoot()
        val credits = rule.onNode(hasText("Credits") and hasClickAction())
        val creditsBounds = credits.getUnclippedBoundsInRoot()
        val creditsText = rule.onNodeWithText("Credits", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertDisjoint(textBounds + back)
        assertDisjoint(switchBounds + back + creditsBounds)
        for (text in textBounds) {
            val row = switchBounds.singleOrNull { overlaps(it, text) } ?: continue
            assertTrue("Text $text leaves its row $row", text.top >= row.top - .5.dp &&
                text.bottom <= row.bottom + .5.dp && text.left >= row.left - .5.dp)
            assertTrue("Text $text runs into the switch of $row", text.right <= row.right - 60.dp + .5.dp)
        }
        // The Credits button may be scrolled to; the rest of the screen must not need it.
        if (needsNoScroll) (textBounds + switchBounds - creditsText).forEach {
            assertTrue("Needs scrolling: $it in $viewport", it.bottom <= viewport.bottom + .5.dp)
        }

        for (index in 0 until textCount) {
            scrollTo(texts[index])
            assertFullyContained(texts[index], viewport)
            assertTextFits(texts[index])
        }
        for (index in 0 until switchCount) {
            scrollTo(switches[index])
            assertFullyContained(switches[index], viewport)
        }
        scrollTo(credits)
        assertFullyContained(credits, viewport)
    }

    private fun scrollTo(node: SemanticsNodeInteraction) {
        var parent: SemanticsNode? = node.fetchSemanticsNode().parent
        while (parent != null && SemanticsActions.ScrollBy !in parent.config) parent = parent.parent
        if (parent != null) node.performScrollTo()
    }

    private fun overlaps(a: DpRect, b: DpRect) = a.right > b.left + .5.dp && b.right > a.left + .5.dp &&
        a.bottom > b.top + .5.dp && b.bottom > a.top + .5.dp

    private fun assertDisjoint(bounds: List<DpRect>) {
        for (i in bounds.indices) for (j in i + 1 until bounds.size) {
            assertTrue("Overlap: ${bounds[i]} / ${bounds[j]}", !overlaps(bounds[i], bounds[j]))
        }
    }

    private data class Row(val label: String, val help: String, val value: Boolean, val call: String)
}
