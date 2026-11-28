package com.acp.snakemath.feature.difficulty

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.acp.snakemath.app.MainActivity
import com.acp.snakemath.core.model.MdasDifficulty
import com.acp.snakemath.core.ui.theme.SnakeMathTheme
import com.acp.snakemath.feature.home.assertFullyContained
import com.acp.snakemath.feature.home.assertTextFits
import com.acp.snakemath.feature.home.assertSeparatedAbove
import org.junit.Rule
import org.junit.Test

class DifficultyLayoutTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    @Test fun allLevelsFitAllNineProfilesWithoutScrolling() {
        val failures = mutableListOf<String>()
        for ((width, height) in listOf(320 to 568, 390 to 844, 1024 to 768)) {
            for (scale in listOf(1f, 1.5f, 2f)) for (level in MdasDifficulty.entries) {
                rule.activity.setContent {
                    CompositionLocalProvider(LocalDensity provides Density(1f, scale)) {
                        Box(Modifier.requiredSize(width.dp, (height - 64).dp).testTag("viewport")
                            .consumeWindowInsets(WindowInsets.safeDrawing)) {
                            SnakeMathTheme { DifficultyScreen(DifficultyUiState(level), {}, {}, {}) }
                        }
                    }
                }
                val viewport = rule.onNodeWithTag("viewport").getUnclippedBoundsInRoot()
                rule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollBy)).assertCountEquals(0)
                for (label in listOf("Easy", "Medium", "Hard")) {
                    val node = rule.onNodeWithText(label)
                    node.assertWidthIsEqualTo(224.dp).assertHeightIsEqualTo(48.dp)
                    assertFullyContained(node, viewport)
                }
                val play = rule.onNodeWithText("PLAY")
                play.assertWidthIsEqualTo(224.dp).assertHeightIsEqualTo(56.dp)
                assertFullyContained(play, viewport)
                val back = rule.onNodeWithContentDescription("Back to modes")
                back.assertWidthIsEqualTo(48.dp).assertHeightIsEqualTo(48.dp)
                assertFullyContained(back, viewport)
                assertSeparatedAbove(back.getUnclippedBoundsInRoot(), rule.onNodeWithText("Easy").getUnclippedBoundsInRoot())
                for ((first, second) in listOf("Easy" to "Medium", "Medium" to "Hard", "Hard" to "PLAY")) {
                    assertSeparatedAbove(rule.onNodeWithText(first).getUnclippedBoundsInRoot(), rule.onNodeWithText(second).getUnclippedBoundsInRoot())
                }
                val guidance = when (level) {
                    MdasDifficulty.EASY -> "Ages 6–7 · Addition and subtraction"
                    MdasDifficulty.MEDIUM -> "Ages 8–9 · Addition, subtraction, multiplication and exact division"
                    MdasDifficulty.HARD -> "Ages 10–12 · Mixed operations and order of operations"
                }
                val detail = rule.onNodeWithText(guidance)
                assertSeparatedAbove(rule.onNodeWithText("Hard").getUnclippedBoundsInRoot(), detail.getUnclippedBoundsInRoot())
                assertSeparatedAbove(detail.getUnclippedBoundsInRoot(), play.getUnclippedBoundsInRoot())
                val texts = rule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true)
                repeat(texts.fetchSemanticsNodes().size) {
                    try { assertFullyContained(texts[it], viewport); assertTextFits(texts[it]) }
                    catch (failure: AssertionError) {
                        val layouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
                        texts[it].performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
                        failures += "Difficulty ${width}x$height font=$scale level=$level: ${failure.message}; " +
                            layouts.joinToString { "allocated=${it.size}, paragraphHeight=${it.multiParagraph.height}, text=${it.layoutInput.text}" }
                    }
                }
            }
        }
        org.junit.Assert.assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }
}
