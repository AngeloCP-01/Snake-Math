package com.acp.snakemath.app.navigation

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.acp.snakemath.app.MainActivity
import com.acp.snakemath.core.model.MdasDifficulty
import com.acp.snakemath.feature.game.GamePhase
import com.acp.snakemath.feature.game.GameViewModel
import androidx.lifecycle.ViewModelStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Rule
import org.junit.Test

class NavigationRecreationTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private fun node(label: String) = rule.onNode(hasText(label) or hasContentDescription(label))
    private fun click(label: String) { val n = node(label); if (!n.isDisplayed()) n.performScrollTo(); n.performClick() }
    private fun action(label: String) = node(label).fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
    /**
     * The game entry's view model. MainActivity does not expose its navigation controller, and navigation
     * keeps each entry's view models in a private map, so this reads that map.
     */
    private fun gameOwner(): GameViewModel = rule.runOnIdle {
        val store = rule.activity.viewModelStore
        val navigation = store.keys().mapNotNull { store[it] }
            .single { it.javaClass.simpleName == "NavControllerViewModel" }
        val field = navigation.javaClass.getDeclaredField("viewModelStores").apply { isAccessible = true }
        (field.get(navigation) as Map<*, *>).values.filterIsInstance<ViewModelStore>()
            .flatMap { entry -> entry.keys().mapNotNull { entry[it] as? GameViewModel } }.single()
    }

    private fun recreateFrom(destination: String) {
        click("PLAY")
        val staleModesBack = action("Back to Home")
        click("Play Math Fruits"); click("Hard")
        val staleHard = action("Easy")
        val stalePlay = action("PLAY")
        val staleDiffBack = action("Back to modes")
        when (destination) {
            "Modes" -> click("Back to modes")
            "Classic" -> { click("Back to modes"); click("Play Classic Apple") }
            "MDAS" -> click("PLAY")
        }
        // Establish the rendered destination/owner before recreating its Activity.
        rule.waitForIdle()
        if (destination == "Classic" || destination == "MDAS") rule.onNodeWithText("SWIPE TO MOVE").assertIsDisplayed()
        val round = if (destination == "MDAS") gameOwner() else null
        rule.activityRule.scenario.recreate()
        rule.waitForIdle()
        rule.runOnIdle { staleModesBack(); staleHard(); stalePlay(); staleDiffBack() }
        when (destination) {
            "Classic" -> {
                // Paused content is intentionally hidden from accessibility behind the overlay.
                // Only the pause card names the mode: the screen itself no longer does (T-045).
                rule.onAllNodesWithText("CLASSIC APPLE",useUnmergedTree = true).assertCountEquals(1)
                rule.onNodeWithText("PAUSED").assertIsDisplayed()
                click("HOME"); click("PLAY"); click("Play Math Fruits")
                rule.onNodeWithText("Easy").assertIsSelected()
                return
            }
            "MDAS" -> {
                rule.onNodeWithText("PAUSED").assertIsDisplayed()
                assertSame(round, gameOwner())
                val state = gameOwner().uiState.value
                assertEquals(GamePhase.PAUSED, state.phase)
                assertEquals(MdasDifficulty.HARD, state.mdas.config.difficulty)
                click("HOME"); click("PLAY"); click("Play Math Fruits")
                rule.onNodeWithText("Easy").assertIsSelected()
                return
            }
            "Modes" -> { rule.onNodeWithText("CHOOSE A MODE").assertIsDisplayed(); click("Play Math Fruits") }
        }
        rule.onNodeWithText("Hard").assertIsSelected()
    }
    @Test fun modesHardSurvivesRecreation() = recreateFrom("Modes")
    @Test fun difficultyHardSurvivesRecreation() = recreateFrom("Difficulty")
    @Test fun classicAndUnderlyingHardSurviveRecreation() = recreateFrom("Classic")
    @Test fun mdasHardAndUnderlyingSelectionSurviveRecreation() = recreateFrom("MDAS")
    @Test fun settingsSurvivesRecreation() {
        rule.onNodeWithText("SETTINGS").performClick()
        rule.activityRule.scenario.recreate()
        rule.onNodeWithContentDescription("Sound, Bites, wins and taps").assertIsDisplayed()
        click("Back to Home")
        rule.onNodeWithText("PLAY").assertIsDisplayed()
    }
}
