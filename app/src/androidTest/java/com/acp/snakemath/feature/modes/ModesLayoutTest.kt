package com.acp.snakemath.feature.modes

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
import androidx.compose.ui.unit.dp
import com.acp.snakemath.app.MainActivity
import com.acp.snakemath.core.ui.theme.SnakeMathTheme
import com.acp.snakemath.core.model.GameEntryConfig
import com.acp.snakemath.core.model.GameMode
import com.acp.snakemath.core.model.MdasDifficulty
import com.acp.snakemath.feature.game.GameEntryScreen
import com.acp.snakemath.feature.home.assertFullyContained
import com.acp.snakemath.feature.home.assertTextFits
import com.acp.snakemath.feature.home.assertSeparatedAbove
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test

class ModesLayoutTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    @Test fun boundedModesFitAllNineProfiles() {
        val failures = mutableListOf<String>()
        for ((width, height) in listOf(320 to 568, 390 to 844, 1024 to 768)) {
            for (scale in listOf(1f, 1.5f, 2f)) for (scores in listOf(ModesUiState(), ModesUiState(120, 340), ModesUiState(3170, 3170))) {
                rule.activity.setContent {
                    CompositionLocalProvider(LocalDensity provides Density(1f, scale)) {
                        Box(Modifier.requiredSize(width.dp, (height - 64).dp).testTag("bounded_viewport")
                            .consumeWindowInsets(WindowInsets.safeDrawing)) {
                            SnakeMathTheme { ModesScreen(scores, {}, {}, {}) }
                        }
                    }
                }
                val viewport = rule.onNodeWithTag("bounded_viewport").getUnclippedBoundsInRoot()
                rule.onAllNodes(SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsActions.ScrollBy)).assertCountEquals(0)
                for (label in listOf("CLASSIC", "MDAS")) {
                    val node = rule.onNodeWithText(label)
                    node.assertWidthIsEqualTo(224.dp).assertHeightIsEqualTo(56.dp)
                    assertFullyContained(node, viewport)
                }
                for (name in listOf("Back to Home", "About Classic Apple", "About MDAS Learning")) {
                    val icon = rule.onNodeWithContentDescription(name)
                    icon.assertWidthIsEqualTo(48.dp).assertHeightIsEqualTo(48.dp)
                    assertFullyContained(icon, viewport)
                }
                if (width < 840) assertSeparatedAbove(rule.onNodeWithText("CLASSIC").getUnclippedBoundsInRoot(),
                    rule.onNodeWithText("MDAS LEARNING").getUnclippedBoundsInRoot())
                val classic = rule.onNodeWithText("CLASSIC").getUnclippedBoundsInRoot()
                val mdas = rule.onNodeWithText("MDAS").getUnclippedBoundsInRoot()
                assertDisjoint(classic, mdas)
                for ((title, label, action, info, score) in listOf(
                    CardFixture("CLASSIC APPLE", "Classic best", "CLASSIC", "About Classic Apple", scores.classicBest),
                    CardFixture("MDAS LEARNING", "MDAS best", "MDAS", "About MDAS Learning", scores.mdasBest))) {
                    val scoreNode = rule.onNodeWithContentDescription("$label, ${score ?: "unavailable"}")
                    // assertTextFits measures at the unshrunk size, so check the shrunk paragraph itself.
                    val layouts = mutableListOf<TextLayoutResult>()
                    scoreNode.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
                    assertEquals("$label lines", 1, layouts.single().lineCount)
                    assertFalse("$label is cut", layouts.single().hasVisualOverflow)
                    val scoreBounds = scoreNode.getUnclippedBoundsInRoot()
                    val infoBounds = rule.onNodeWithContentDescription(info).getUnclippedBoundsInRoot()
                    val titleBounds = rule.onNodeWithText(title).getUnclippedBoundsInRoot()
                    val actionBounds = rule.onNodeWithText(action).getUnclippedBoundsInRoot()
                    assertDisjoint(scoreBounds, infoBounds)
                    assertSeparatedAbove(titleBounds, scoreBounds)
                    assertSeparatedAbove(titleBounds, infoBounds)
                    assertSeparatedAbove(scoreBounds, actionBounds)
                    assertSeparatedAbove(infoBounds, actionBounds)
                }
                val texts = rule.onAllNodes(SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult), useUnmergedTree = true)
                repeat(texts.fetchSemanticsNodes().size) {
                    val isScore = texts[it].fetchSemanticsNode().config[SemanticsProperties.Text].single().text.contains(" best: ")
                    try { assertFullyContained(texts[it], viewport); if (!isScore) assertTextFits(texts[it]) }
                    catch (failure: AssertionError) {
                        val layouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
                        texts[it].performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult) { it(layouts) }
                        failures += "Modes ${width}x$height font=$scale scores=$scores: ${failure.message}; " +
                            layouts.joinToString { "allocated=${it.size}, paragraphHeight=${it.multiParagraph.height}, text=${it.layoutInput.text}" }
                    }
                }
            }
        }
        org.junit.Assert.assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    private fun assertDisjoint(a: androidx.compose.ui.unit.DpRect, b: androidx.compose.ui.unit.DpRect) {
        org.junit.Assert.assertTrue("Sibling bounds overlap: $a / $b",
            a.right <= b.left + .5.dp || b.right <= a.left + .5.dp ||
                a.bottom <= b.top + .5.dp || b.bottom <= a.top + .5.dp)
    }

    private data class CardFixture(val title: String, val label: String, val action: String,
        val info: String, val score: Int?)
    @Test fun informationContentFitsEveryProfileWithoutScrolling() {
        for ((width, height) in listOf(320 to 568, 390 to 844, 1024 to 768)) {
            for (scale in listOf(1f, 1.5f, 2f)) for (mdas in listOf(false, true)) {
                rule.activity.setContent {
                    CompositionLocalProvider(LocalDensity provides Density(1f, scale)) {
                        Box(Modifier.requiredSize(width.dp, (height - 64).dp).testTag("dialog_viewport")
                            .consumeWindowInsets(WindowInsets.safeDrawing).padding(16.dp)) {
                            SnakeMathTheme { ModeInformationContent(mdas, {}, Modifier.widthIn(max = 480.dp).fillMaxWidth()) }
                        }
                    }
                }
                val viewport = rule.onNodeWithTag("dialog_viewport").getUnclippedBoundsInRoot()
                rule.onAllNodes(SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsActions.ScrollBy)).assertCountEquals(0)
                rule.onNodeWithText("CLOSE").assertWidthIsEqualTo(224.dp).assertHeightIsEqualTo(56.dp)
                val texts = rule.onAllNodes(SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult), useUnmergedTree = true)
                repeat(texts.fetchSemanticsNodes().size) {
                    assertFullyContained(texts[it], viewport); assertTextFits(texts[it])
                }
            }
        }
    }

    @Test fun placeholdersFitAllSizeAndFontProfiles() {
        for ((width, height) in listOf(320 to 568, 390 to 844, 1024 to 768)) {
            for (scale in listOf(1f, 1.5f)) {
                for (config in listOf(GameEntryConfig(GameMode.CLASSIC, null), GameEntryConfig(GameMode.MDAS, MdasDifficulty.HARD))) {
                    rule.activity.setContent {
                        CompositionLocalProvider(LocalDensity provides Density(1f, scale)) {
                            Box(Modifier.requiredSize(width.dp, (height - 64).dp).testTag("game_viewport")
                                .consumeWindowInsets(WindowInsets.safeDrawing)) {
                                SnakeMathTheme { GameEntryScreen(config, {}, {}) }
                            }
                        }
                    }
                    val viewport = rule.onNodeWithTag("game_viewport").getUnclippedBoundsInRoot()
                    for (label in listOf("Gameplay is not available yet.", "Back to modes", "Home")) {
                        val node = rule.onNodeWithText(label).performScrollTo()
                        assertFullyContained(node, viewport)
                        if (label != "Gameplay is not available yet.") {
                            node.assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
                        }
                        assertTextFits(rule.onNodeWithText(label, useUnmergedTree = true))
                    }
                }
            }
        }
    }

}
