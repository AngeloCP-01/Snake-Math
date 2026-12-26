package com.acp.snakemath.feature.difficulty

import androidx.activity.compose.setContent
import androidx.compose.runtime.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.acp.snakemath.app.MainActivity
import com.acp.snakemath.core.model.MdasDifficulty
import com.acp.snakemath.core.ui.drawing.LocalStillBoardObserver
import com.acp.snakemath.core.ui.theme.SnakeMathTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

private val GUIDANCE = listOf(
    "Easy" to "Ages 6–7 · Addition and subtraction",
    "Medium" to "Ages 8–9 · Addition, subtraction, multiplication and exact division",
    "Hard" to "Ages 10–12 · Mixed operations and order of operations",
)

class DifficultyScreenTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private fun selectable(onSelect: (MdasDifficulty) -> Unit = {}, onPlay: () -> Unit = {}, onBack: () -> Unit = {}) {
        rule.runOnUiThread {
            rule.activity.setContent {
                var level by remember { mutableStateOf(MdasDifficulty.EASY) }
                SnakeMathTheme { DifficultyScreen(DifficultyUiState(level), { level = it; onSelect(it) }, onPlay, onBack) }
            }
        }
    }

    private fun assertOnlySelected(name: String) {
        for ((other, _) in GUIDANCE) {
            val card = rule.onNodeWithText(other)
            if (other == name) card.assertIsSelected() else card.assertIsNotSelected()
        }
    }

    @Test fun selectionIsExclusiveAndDoesNotStart() {
        val levels = mutableListOf<MdasDifficulty>()
        var starts = 0
        var backs = 0
        selectable({ levels += it }, { starts++ }, { backs++ })
        assertOnlySelected("Easy")
        rule.onNodeWithText("Hard").performClick()
        assertOnlySelected("Hard")
        rule.runOnIdle { assertEquals(listOf(MdasDifficulty.HARD), levels); assertEquals(0, starts) }
        rule.onNodeWithText("PLAY").performClick()
        rule.onNodeWithContentDescription("Back to Home").performClick()
        rule.runOnIdle { assertEquals(1, starts); assertEquals(1, backs) }
    }

    @Test fun tappingAnywhereOnACardSelectsItAndEasyIsFirst() {
        selectable()
        val tops = GUIDANCE.map { rule.onNodeWithText(it.first).getUnclippedBoundsInRoot().top }
        assertTrue("Easy, Medium, Hard from the top: $tops", tops[0] < tops[1] && tops[1] < tops[2])
        for (name in listOf("Medium", "Hard", "Easy")) {
            val points: List<TouchInjectionScope.() -> Offset> = listOf(
                { Offset(width * .05f, height * .1f) }, { center }, { Offset(width * .95f, height * .9f) })
            for (point in points) {
                rule.onNodeWithText(if (name == "Easy") "Hard" else "Easy").performClick()
                rule.onNodeWithTag("level_card_${name.lowercase()}").performTouchInput { click(point()) }
                assertOnlySelected(name)
            }
        }
    }

    @Test fun talkBackReadsEachCardAsOneRadioButtonAndNothingElseInIt() {
        selectable()
        for ((name, guidance) in GUIDANCE) {
            val card = rule.onNodeWithText(name)
            card.assertTextEquals(name, guidance)
            assertEquals(Role.RadioButton, card.fetchSemanticsNode().config[SemanticsProperties.Role])
        }
        val spoken = rule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text), useUnmergedTree = true)
            .fetchSemanticsNodes().filterNot { it.config.contains(SemanticsProperties.HideFromAccessibility) }
            .map { it.config[SemanticsProperties.Text].joinToString { text -> text.text } }
        assertEquals(listOf("CHOOSE A LEVEL") + GUIDANCE.map { "${it.first}, ${it.second}" } + "PLAY", spoken)
    }

    @Test fun eachCardShowsItsExampleAndShortText() {
        selectable()
        for (text in listOf("EASY", "AGES 6–7", "7 + 5 = ?", "Add and subtract",
            "MEDIUM", "AGES 8–9", "6 × 7 = ?", "All four signs",
            "HARD", "AGES 10–12", "5 + 3 × 2 = ?", "Mixed questions")) {
            rule.onNodeWithText(text, useUnmergedTree = true).assertIsDisplayed()
        }
    }

    /** The snakes are still: one draw each, whatever is selected afterwards. */
    @Test fun snakesDrawOnceAndThenRest() {
        var draws = 0
        var level by mutableStateOf(MdasDifficulty.EASY)
        rule.runOnUiThread {
            rule.activity.setContent {
                CompositionLocalProvider(LocalStillBoardObserver provides { draws++ }) {
                    SnakeMathTheme { DifficultyScreen(DifficultyUiState(level), { level = it }, {}, {}) }
                }
            }
        }
        rule.onRoot().captureToImage()
        rule.runOnIdle { assertEquals("One draw for each snake", 3, draws) }
        rule.mainClock.advanceTimeBy(3_000)
        for (name in listOf("Medium", "Hard")) {
            rule.onNodeWithText(name).performClick()
            rule.onRoot().captureToImage()
        }
        rule.runOnIdle { assertEquals("The snakes were drawn again", 3, draws) }
    }
}
