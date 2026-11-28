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
import com.acp.snakemath.core.ui.theme.SnakeMathTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class ModesScreenTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    @Test fun displaysIndependentScoresAndModeActions() {
        rule.activity.setContent { SnakeMathTheme { ModesScreen(ModesUiState(120, 340), {}, {}, {}) } }
        rule.onNodeWithText("CLASSIC APPLE").assertExists()
        rule.onNodeWithText("MDAS LEARNING").assertExists()
        rule.onNodeWithContentDescription("Classic best, 120").assertExists()
        rule.onNodeWithContentDescription("MDAS best, 340").assertExists()
        rule.onNodeWithText("CLASSIC").assertHasClickAction()
        rule.onNodeWithText("MDAS").assertHasClickAction()
    }

    @Test fun unavailableScoresAndIndependentActions() {
        var classic = 0
        var mdas = 0
        var backs = 0
        rule.activity.setContent { SnakeMathTheme {
            ModesScreen(ModesUiState(), { classic++ }, { mdas++ }, { backs++ })
        } }
        rule.onNodeWithContentDescription("Classic best, unavailable").assertExists()
        rule.onNodeWithContentDescription("MDAS best, unavailable").assertExists()
        listOf("Easy", "Medium", "Hard").forEach { rule.onNodeWithText(it).assertDoesNotExist() }
        rule.onNodeWithText("CLASSIC").performClick()
        rule.onNodeWithText("MDAS").performClick()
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
            "About MDAS Learning" to "Solve the question. Find its apple. Five lives to keep learning.")) {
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
            rule.onNodeWithText("Modes").assertExists()
        }
        rule.runOnIdle { assertEquals(0, starts) }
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
        for (name in listOf("About Classic Apple", "About MDAS Learning")) {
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
