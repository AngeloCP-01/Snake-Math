package com.acp.snakemath.feature.difficulty

import androidx.activity.compose.setContent
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.acp.snakemath.app.MainActivity
import com.acp.snakemath.core.model.MdasDifficulty
import com.acp.snakemath.core.ui.theme.SnakeMathTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class DifficultyScreenTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    @Test fun selectionIsExclusiveAndDoesNotStart() {
        val levels = mutableListOf<MdasDifficulty>()
        var starts = 0
        var backs = 0
        rule.activity.setContent {
            var level by remember { mutableStateOf(MdasDifficulty.EASY) }
            SnakeMathTheme { DifficultyScreen(DifficultyUiState(level), { level = it; levels += it }, { starts++ }, { backs++ }) }
        }
        rule.onNodeWithText("Easy").assertIsSelected()
        rule.onNodeWithText("Hard").performClick().assertIsSelected()
        rule.onNodeWithText("Easy").assertIsNotSelected()
        rule.onNodeWithText("Medium").assertIsNotSelected()
        rule.onNodeWithText("Ages 10–12 · Mixed operations and order of operations").assertIsDisplayed()
        rule.runOnIdle { assertEquals(listOf(MdasDifficulty.HARD), levels); assertEquals(0, starts) }
        rule.onNodeWithText("PLAY").performClick()
        rule.onNodeWithContentDescription("Back to modes").performClick()
        rule.runOnIdle { assertEquals(1, starts); assertEquals(1, backs) }
    }
}
