package com.acp.snakemath.feature.difficulty

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import com.acp.snakemath.app.MainActivity
import com.acp.snakemath.core.model.MdasDifficulty
import com.acp.snakemath.core.ui.theme.SnakeMathTheme
import com.acp.snakemath.feature.home.assertFullyContained
import com.acp.snakemath.feature.home.assertSeparatedAbove
import com.acp.snakemath.feature.home.assertTextFits
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

private data class Card(val name: String, val ages: String, val example: String, val summary: String) {
    val tag = name.lowercase()
}

private val CARDS = listOf(
    Card("Easy", "AGES 6–7", "7 + 5 = ?", "Add and subtract"),
    Card("Medium", "AGES 8–9", "6 × 7 = ?", "All four signs"),
    Card("Hard", "AGES 10–12", "5 + 3 × 2 = ?", "Mixed questions"),
)

class DifficultyLayoutTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    @Test fun allLevelsFitAllNineProfilesWithoutScrolling() {
        val failures = mutableListOf<String>()
        for ((width, height) in listOf(320 to 568, 390 to 844, 1024 to 768)) {
            for (scale in listOf(1f, 1.5f, 2f)) for (level in MdasDifficulty.entries) {
                rule.runOnUiThread {
                    rule.activity.setContent {
                        CompositionLocalProvider(LocalDensity provides Density(1f, scale)) {
                            Box(Modifier.requiredSize(width.dp, (height - 64).dp).testTag("viewport")
                                .consumeWindowInsets(WindowInsets.safeDrawing)) {
                                SnakeMathTheme { DifficultyScreen(DifficultyUiState(level), {}, {}, {}) }
                            }
                        }
                    }
                }
                val where = "Levels ${width}x$height font=$scale level=$level"
                val viewport = rule.onNodeWithTag("viewport").getUnclippedBoundsInRoot()
                rule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollBy)).assertCountEquals(0)

                val cards = CARDS.map { assertCard(it, width, scale, viewport, where) }
                val back = rule.onNodeWithContentDescription("Back to Home")
                back.assertWidthIsEqualTo(48.dp).assertHeightIsEqualTo(48.dp)
                val backBounds = assertFullyContained(back, viewport)
                val play = rule.onNodeWithText("PLAY")
                play.assertHeightIsEqualTo(if (height - 64 < 640) 56.dp else 64.dp)
                play.assertWidthIsEqualTo(if (width >= 840) 320.dp else (width - 32).dp)
                val playBounds = assertFullyContained(play, viewport)
                for (card in cards) {
                    assertSeparatedAbove(backBounds, card)
                    assertSeparatedAbove(card, playBounds)
                }
                if (width >= 840) {
                    for ((first, second) in cards.zipWithNext()) {
                        assertEquals("$where: cards side by side", first.top, second.top)
                        assertTrue("$where: $first overlaps $second", first.right <= second.left)
                    }
                    val middle = (viewport.left + viewport.right) / 2
                    val playMiddle = (playBounds.left + playBounds.right) / 2
                    assertTrue("$where: PLAY is not centred", playMiddle - middle in (-1).dp..1.dp)
                } else {
                    for ((first, second) in cards.zipWithNext()) assertSeparatedAbove(first, second)
                }

                val texts = rule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),
                    useUnmergedTree = true)
                repeat(texts.fetchSemanticsNodes().size) {
                    val text = texts[it].fetchSemanticsNode().config[SemanticsProperties.Text].single().text
                    // These shrink to their space, which assertTextFits cannot measure.
                    val oneLine = text in CARDS.flatMap { card -> listOf(card.name.uppercase(), card.ages) } +
                        listOf("CHOOSE A LEVEL", "PLAY")
                    val shrinks = oneLine || CARDS.any { card -> card.summary == text }
                    try {
                        assertFullyContained(texts[it], viewport)
                        if (shrinks) {
                            val layouts = mutableListOf<TextLayoutResult>()
                            texts[it].performSemanticsAction(SemanticsActions.GetTextLayoutResult) { get -> get(layouts) }
                            if (oneLine) assertEquals("$text lines", 1, layouts.single().lineCount)
                            assertFalse("$text is cut", layouts.single().hasVisualOverflow)
                        } else assertTextFits(texts[it])
                    } catch (failure: AssertionError) {
                        failures += "$where: $text: ${failure.message}"
                    }
                }
            }
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    private fun exists(tag: String) =
        rule.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    /**
     * Everything lies inside its card and nothing overlaps. When space is short the snake goes first,
     * then the example question.
     */
    private fun assertCard(card: Card, width: Int, scale: Float, viewport: DpRect, where: String): DpRect {
        val bounds = assertFullyContained(rule.onNodeWithTag("level_card_${card.tag}"), viewport)
        val button = rule.onNodeWithText(card.name).getUnclippedBoundsInRoot()
        assertEquals("$where: the whole ${card.name} card is the radio button", bounds, button)
        assertTrue("$where: ${card.name} card is too low", bounds.bottom - bounds.top >= 48.dp)

        fun text(value: String) = rule.onNodeWithText(value, useUnmergedTree = true)
        val name = assertFullyContained(text(card.name.uppercase()), bounds)
        val ages = assertFullyContained(text(card.ages), bounds)
        val summary = assertFullyContained(text(card.summary), bounds)
        assertTrue("$where: ${card.name} $name runs into the ages $ages", name.right <= ages.left + .5.dp)
        val signs = rule.onAllNodes((hasText("+") or hasText("−") or hasText("×") or hasText("÷")) and
            hasAnyAncestor(hasTestTag("level_card_${card.tag}")), useUnmergedTree = true)
        signs.assertCountEquals(4)
        val signBounds = (0 until 4).map { assertFullyContained(signs[it], bounds) }
        for (sign in signBounds) {
            // Side by side with the short text, or below it.
            assertTrue("$where: ${card.name} sign $sign overlaps $summary",
                summary.right <= sign.left + .5.dp || summary.bottom <= sign.top + .5.dp)
            assertSeparatedAbove(name, sign)
        }

        val example = exists("level_example_${card.tag}")
        val snake = exists("level_snake_${card.tag}")
        if (snake) assertTrue("$where: ${card.name} keeps the snake but drops the question", example)
        if (scale == 1f) {
            assertTrue("$where: ${card.name} has no example", example)
            assertEquals("$where: ${card.name} snake", width > 320, snake)
        }
        if (example) {
            val box = assertFullyContained(
                rule.onNodeWithTag("level_example_${card.tag}", useUnmergedTree = true), bounds)
            assertFullyContained(text(card.example), box)
            assertSeparatedAbove(name, box)
            assertSeparatedAbove(ages, box)
            assertSeparatedAbove(box, summary)
            for (sign in signBounds) assertSeparatedAbove(box, sign)
        } else {
            text(card.example).assertDoesNotExist()
            assertSeparatedAbove(name, summary)
        }
        return bounds
    }
}
