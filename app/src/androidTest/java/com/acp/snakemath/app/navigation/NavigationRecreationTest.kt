package com.acp.snakemath.app.navigation

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.acp.snakemath.app.MainActivity
import org.junit.Rule
import org.junit.Test

class NavigationRecreationTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private fun node(label: String) = rule.onNode(hasText(label) or hasContentDescription(label))
    private fun click(label: String) { val n = node(label); if (!n.isDisplayed()) n.performScrollTo(); n.performClick() }
    private fun action(label: String) = node(label).fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
    private fun back() {
        rule.waitForIdle()
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.waitForIdle()
    }

    private fun recreateFrom(destination: String) {
        click("PLAY")
        val staleModesBack = action("Back to Home")
        click("MDAS"); click("Hard")
        val staleHard = action("Easy")
        val stalePlay = action("PLAY")
        val staleDiffBack = action("Back to modes")
        when (destination) {
            "Modes" -> click("Back to modes")
            "Classic" -> { click("Back to modes"); click("CLASSIC") }
            "MDAS" -> click("PLAY")
        }
        // Establish the rendered destination/owner before recreating its Activity.
        rule.waitForIdle()
        if (destination == "Classic") rule.onNodeWithText("SWIPE TO MOVE").assertIsDisplayed()
        rule.activityRule.scenario.recreate()
        rule.waitForIdle()
        rule.runOnIdle { staleModesBack(); staleHard(); stalePlay(); staleDiffBack() }
        when (destination) {
            "Classic" -> {
                // Paused content is intentionally hidden from accessibility behind the overlay.
                rule.onNodeWithText("CLASSIC APPLE",useUnmergedTree = true).assertExists()
                rule.onNodeWithText("PAUSED").assertIsDisplayed()
                click("HOME"); click("PLAY"); click("MDAS")
                rule.onNodeWithText("Easy").assertIsSelected()
                return
            }
            "MDAS" -> {
                rule.onNodeWithText("Gameplay is not available yet.").assertIsDisplayed()
                rule.onNodeWithText("Hard").assertExists()
                back()
            }
            "Modes" -> { rule.onNodeWithText("Modes").assertIsDisplayed(); click("MDAS") }
        }
        rule.onNodeWithText("Hard").assertIsSelected()
    }
    @Test fun modesHardSurvivesRecreation() = recreateFrom("Modes")
    @Test fun difficultyHardSurvivesRecreation() = recreateFrom("Difficulty")
    @Test fun classicAndUnderlyingHardSurviveRecreation() = recreateFrom("Classic")
    @Test fun mdasHardAndUnderlyingSelectionSurviveRecreation() = recreateFrom("MDAS")
    @Test fun settingsSurvivesRecreation() {
        rule.onNodeWithText("Settings").performClick()
        rule.activityRule.scenario.recreate()
        rule.onNodeWithText("Settings will be available in a later update.").assertIsDisplayed()
        click("Back to Home")
        rule.onNodeWithText("PLAY").assertIsDisplayed()
    }
}
