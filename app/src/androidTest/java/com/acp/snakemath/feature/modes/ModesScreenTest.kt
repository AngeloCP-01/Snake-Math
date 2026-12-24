package com.acp.snakemath.feature.modes

import androidx.activity.compose.setContent
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import com.acp.snakemath.app.MainActivity
import com.acp.snakemath.core.model.MdasDifficulty
import com.acp.snakemath.core.ui.drawing.LocalStillBoardObserver
import com.acp.snakemath.core.ui.theme.SnakeMathTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class ModesScreenTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    @Test fun displaysIndependentScoresAndModeActions() {
        rule.activity.setContent { SnakeMathTheme { ModesScreen(ModesUiState(120, 340), {}, {}, {}) } }
        rule.onNodeWithText("CLASSIC APPLE").assertExists()
        rule.onNodeWithText("MATH FRUITS").assertExists()
        rule.onNodeWithContentDescription("Classic best, 120").assertExists()
        rule.onNodeWithContentDescription("Math best, 340").assertExists()
        for (name in listOf("Play Classic Apple", "Play Math Fruits")) {
            rule.onNodeWithContentDescription(name).assertHasClickAction().assertTextEquals("PLAY")
        }
        for (text in listOf("CHOOSE A MODE", "Eat apples. Avoid your own body.", "Solve it. Eat the right fruit.",
            "120", "340")) rule.onNodeWithText(text).assertIsDisplayed()
    }

    @Test fun unavailableScoresAndIndependentActions() {
        var classic = 0
        var mdas = 0
        var backs = 0
        rule.activity.setContent { SnakeMathTheme {
            ModesScreen(ModesUiState(), { classic++ }, { mdas++ }, { backs++ })
        } }
        rule.onNodeWithContentDescription("Classic best, unavailable").assertExists()
        rule.onNodeWithContentDescription("Math best, unavailable").assertExists()
        rule.onAllNodesWithText("—").assertCountEquals(2)
        listOf("Easy", "Medium", "Hard").forEach { rule.onNodeWithText(it).assertDoesNotExist() }
        rule.onNodeWithContentDescription("Play Classic Apple").performClick()
        rule.onNodeWithContentDescription("Play Math Fruits").performClick()
        rule.onNodeWithContentDescription("Back to Home").performClick()
        rule.runOnIdle { assertEquals(1, classic); assertEquals(1, mdas); assertEquals(1, backs) }
    }

    @Test fun touchInformationKeepsFullCopyWithoutStarting() {
        var starts = 0
        rule.activity.setContent { SnakeMathTheme {
            ModesScreen(ModesUiState(), { starts++ }, { starts++ }, {})
        } }
        for ((name, copy) in listOf(
            "About Classic Apple" to "Wrap around the edges. Avoid your own body.",
            "About Math Fruits" to "Solve the question. Find its fruit. Five lives to keep learning. " +
                "Practises the order of operations.")) {
            rule.onNodeWithText(copy).assertDoesNotExist()
            rule.onNodeWithContentDescription(name).performClick()
            rule.onNodeWithText(copy).assertIsDisplayed()
            rule.onNodeWithText("CLOSE").performClick()
            rule.onNodeWithText(copy).assertDoesNotExist()
            rule.onNodeWithContentDescription(name).performClick()
            rule.waitUntil(5_000) { !rule.activity.hasWindowFocus() }
            androidx.test.platform.app.InstrumentationRegistry.getInstrumentation()
                .sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
            rule.onNodeWithText(copy).assertDoesNotExist()
            rule.onNodeWithText("CHOOSE A MODE").assertExists()
        }
        rule.runOnIdle { assertEquals(0, starts) }
    }

    /** The pictures are still: one draw each, then nothing until their size changes. */
    @Test fun picturesDrawOnceAndThenRest() {
        var draws = 0
        var state by mutableStateOf(ModesUiState(120, 340))
        rule.activity.setContent {
            CompositionLocalProvider(LocalStillBoardObserver provides { draws++ }) {
                SnakeMathTheme { ModesScreen(state, {}, {}, {}) }
            }
        }
        rule.onRoot().captureToImage()
        rule.runOnIdle { assertEquals("One draw for each picture", 2, draws) }
        rule.mainClock.advanceTimeBy(3_000)
        // Changes elsewhere on the screen: a new score and a pressed button.
        rule.runOnIdle { state = ModesUiState(990, 3170) }
        rule.onNodeWithText("3170").assertIsDisplayed()
        val play = rule.onNodeWithContentDescription("Play Classic Apple")
        play.performTouchInput { down(center) }
        rule.mainClock.advanceTimeBy(500)
        rule.onRoot().captureToImage()
        play.performTouchInput { up() }
        rule.onRoot().captureToImage()
        rule.runOnIdle { assertEquals("The pictures were drawn again", 2, draws) }
    }

    @OptIn(ExperimentalTestApi::class)
    @Test fun keyboardInformationReturnsInputFocusAfterBothDismissals() {
        lateinit var inputMode: InputModeManager
        rule.activity.setContent {
            val current = LocalInputModeManager.current
            SideEffect { inputMode = current }
            SnakeMathTheme { ModesScreen(ModesUiState(), {}, {}, {}) }
        }
        rule.runOnIdle { org.junit.Assert.assertTrue(inputMode.requestInputMode(InputMode.Keyboard)) }
        for (name in listOf("About Classic Apple", "About Math Fruits")) {
            val origin = rule.onNodeWithContentDescription(name)
            origin.performSemanticsAction(SemanticsActions.RequestFocus) { it() }
            origin.assertIsFocused().performKeyInput { pressKey(Key.Enter) }
            rule.onNodeWithText("CLOSE").performSemanticsAction(SemanticsActions.RequestFocus) { it() }
            rule.onNodeWithText("CLOSE").assertIsFocused().performKeyInput { pressKey(Key.Enter) }
            rule.waitUntil(5_000) { rule.activity.hasWindowFocus() }
            origin.assertIsFocused().performKeyInput { pressKey(Key.Enter) }
            rule.waitUntil(5_000) { !rule.activity.hasWindowFocus() }
            androidx.test.platform.app.InstrumentationRegistry.getInstrumentation()
                .sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
            rule.waitUntil(5_000) { rule.activity.hasWindowFocus() }
            origin.assertIsFocused()
        }
    }
}
