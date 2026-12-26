package com.acp.snakemath.app

import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MainActivityTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun launcherDisplaysHome() {
        composeRule.onNodeWithTag("mode_card_classic").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Play Classic Apple, Classic best,", substring = true).assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Play Math Fruits, Math best,", substring = true).assertIsDisplayed()
    }
}
