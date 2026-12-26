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
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import com.acp.snakemath.app.MainActivity
import com.acp.snakemath.core.ui.theme.SnakeMathTheme
import com.acp.snakemath.feature.home.assertFullyContained
import com.acp.snakemath.feature.home.assertTextFits
import com.acp.snakemath.feature.home.assertSeparatedAbove
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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
                val where = "${width}x$height font=$scale scores=$scores"
                for (name in listOf("Play Classic Apple", "Play Math Fruits")) {
                    val node = rule.onNodeWithContentDescription(name)
                    node.assertHeightIsEqualTo(56.dp)
                    val button = assertFullyContained(node, viewport)
                    val wide = button.right - button.left
                    // The designed widths: tablet, phone, and a small phone, where large text may take more.
                    when (width) {
                        1024 -> node.assertWidthIsEqualTo(224.dp)
                        390 -> if (scale == 1f) node.assertWidthIsEqualTo(168.dp)
                            else assertTrue("$where: PLAY is $wide", wide >= 128.dp && wide <= 168.5.dp)
                        else -> if (scale == 1f) node.assertWidthIsEqualTo(148.dp)
                            else assertTrue("$where: PLAY is $wide", wide >= 128.dp && wide <= 148.5.dp)
                    }
                }
                assertCards(width, scale, viewport, where)
                for (name in listOf("Back to Home", "About Classic Apple", "About Math Fruits")) {
                    val icon = rule.onNodeWithContentDescription(name)
                    icon.assertWidthIsEqualTo(48.dp).assertHeightIsEqualTo(48.dp)
                    assertFullyContained(icon, viewport)
                }
                if (width < 840) assertSeparatedAbove(
                    rule.onNodeWithContentDescription("Play Classic Apple").getUnclippedBoundsInRoot(),
                    rule.onNodeWithText("MATH FRUITS").getUnclippedBoundsInRoot())
                val classic = rule.onNodeWithContentDescription("Play Classic Apple").getUnclippedBoundsInRoot()
                val mdas = rule.onNodeWithContentDescription("Play Math Fruits").getUnclippedBoundsInRoot()
                assertDisjoint(classic, mdas)
                for ((title, label, action, info, score) in listOf(
                    CardFixture("CLASSIC APPLE", "Classic best", "Play Classic Apple", "About Classic Apple",
                        scores.classicBest),
                    CardFixture("MATH FRUITS", "Math best", "Play Math Fruits", "About Math Fruits",
                        scores.mdasBest))) {
                    val scoreNode = rule.onNodeWithContentDescription("$label, ${score ?: "unavailable"}")
                    // assertTextFits measures at the unshrunk size, so check the shrunk paragraph itself.
                    val layouts = mutableListOf<TextLayoutResult>()
                    scoreNode.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
                    assertEquals("$label lines", 1, layouts.single().lineCount)
                    assertFalse("$label is cut", layouts.single().hasVisualOverflow)
                    val scoreBounds = scoreNode.getUnclippedBoundsInRoot()
                    val infoBounds = rule.onNodeWithContentDescription(info).getUnclippedBoundsInRoot()
                    val titleBounds = rule.onNodeWithText(title).getUnclippedBoundsInRoot()
                    val actionBounds = rule.onNodeWithContentDescription(action).getUnclippedBoundsInRoot()
                    assertDisjoint(scoreBounds, infoBounds)
                    assertSeparatedAbove(titleBounds, scoreBounds)
                    // Info now stands beside the name, and the score beside PLAY.
                    assertDisjoint(titleBounds, infoBounds)
                    assertTrue("$where: $title $titleBounds runs under info $infoBounds",
                        titleBounds.right <= infoBounds.left + .5.dp)
                    assertDisjoint(scoreBounds, actionBounds)
                    assertTrue("$where: score $scoreBounds must stand left of PLAY $actionBounds",
                        scoreBounds.right <= actionBounds.left + .5.dp)
                    assertSeparatedAbove(infoBounds, actionBounds)
                }
                val texts = rule.onAllNodes(SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult), useUnmergedTree = true)
                repeat(texts.fetchSemanticsNodes().size) {
                    val text = texts[it].fetchSemanticsNode().config[SemanticsProperties.Text].single().text
                    // These shrink to their space, which assertTextFits cannot measure.
                    val shrinks = text in setOf("CHOOSE A MODE", "CLASSIC APPLE", "MATH FRUITS", "PLAY", "BEST",
                        "—", "${scores.classicBest}", "${scores.mdasBest}")
                    try {
                        assertFullyContained(texts[it], viewport)
                        if (shrinks) assertShrunkTextFits(texts[it], text) else assertTextFits(texts[it])
                    }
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

    private fun assertShrunkTextFits(node: SemanticsNodeInteraction, what: String) {
        val layouts = mutableListOf<TextLayoutResult>()
        node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        assertEquals("$what lines", 1, layouts.single().lineCount)
        assertFalse("$what is cut", layouts.single().hasVisualOverflow)
    }

    private fun exists(tag: String) = rule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()

    /**
     * Everything lies inside its card, and the picture overlaps nothing. When space is short the
     * description goes first, then the answers in the picture, then the picture.
     */
    private fun assertCards(width: Int, scale: Float, viewport: DpRect, where: String) {
        for (mode in listOf("classic", "mdas")) {
            val mdas = mode == "mdas"
            val card = assertFullyContained(rule.onNodeWithTag("mode_card_$mode"), viewport)
            val name = if (mdas) "MATH FRUITS" else "CLASSIC APPLE"
            val copy = if (mdas) "Solve it. Eat the right fruit." else "Eat food. Avoid your own body."
            val pictureTag = if (mdas && exists("mode_picture_mdas_answers")) "mode_picture_mdas_answers"
                else "mode_picture_$mode"
            val about = rule.onAllNodesWithText(copy).fetchSemanticsNodes().isNotEmpty()
            val picture = exists(pictureTag)
            val answers = pictureTag == "mode_picture_mdas_answers"
            if (about) assertTrue("$where: $mode keeps its description but drops the picture or answers",
                picture && (!mdas || answers))
            val play = rule.onNodeWithContentDescription(if (mdas) "Play Math Fruits" else "Play Classic Apple")
            val info = rule.onNodeWithContentDescription(if (mdas) "About Math Fruits" else "About Classic Apple")
            val pieces = buildList {
                add(rule.onNodeWithText(name)); add(play); add(info)
                if (about) add(rule.onNodeWithText(copy))
                if (picture) add(rule.onNodeWithTag(pictureTag))
            }
            for (piece in pieces) assertFullyContained(piece, card)
            if (picture) {
                val scene = rule.onNodeWithTag(pictureTag).getUnclippedBoundsInRoot()
                assertTrue("$where: the $mode picture is only ${scene.bottom - scene.top}",
                    scene.bottom - scene.top >= 63.5.dp)
                for (below in listOf(rule.onNodeWithText(name), play, info)) {
                    assertSeparatedAbove(scene, below.getUnclippedBoundsInRoot())
                }
            }
            // The three designs, at the ordinary text size.
            if (scale == 1f) {
                assertTrue("$where: $mode has no picture", picture)
                if (width > 320) assertTrue("$where: $mode has no description", about)
                if (width > 320 && mdas) assertTrue("$where: no answers in the picture", answers)
                if (width == 320) assertFalse("$where: no room for a $mode description", about)
            }
        }
    }

    private fun assertDisjoint(a: androidx.compose.ui.unit.DpRect, b: androidx.compose.ui.unit.DpRect) {
        org.junit.Assert.assertTrue("Sibling bounds overlap: $a / $b",
            a.right <= b.left + .5.dp || b.right <= a.left + .5.dp ||
                a.bottom <= b.top + .5.dp || b.bottom <= a.top + .5.dp)
    }

    private data class CardFixture(val title: String, val label: String, val action: String,
        val info: String, val score: Int?)

    private fun showInformation(width: Int, height: Int, scale: Float, mdas: Boolean, onClose: () -> Unit = {}) {
        rule.activity.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, scale)) {
                Box(Modifier.requiredSize(width.dp, height.dp).testTag("dialog_viewport")
                    .consumeWindowInsets(WindowInsets.safeDrawing).padding(16.dp)) {
                    SnakeMathTheme { ModeInformationContent(mdas, onClose, Modifier.widthIn(max = 480.dp).fillMaxWidth()) }
                }
            }
        }
    }

    private fun informationScroll() = rule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))

    @Test fun informationContentFitsEveryProfileWithoutScrolling() {
        for ((width, height) in listOf(320 to 504, 390 to 780, 1024 to 704)) {
            for (scale in listOf(1f, 1.5f, 2f)) for (mdas in listOf(false, true)) {
                showInformation(width, height, scale, mdas)
                val viewport = rule.onNodeWithTag("dialog_viewport").getUnclippedBoundsInRoot()
                val range = informationScroll().fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange]
                assertEquals(0f, range.maxValue(), 0f)
                rule.onNodeWithText("CLOSE").assertWidthIsEqualTo(224.dp).assertHeightIsEqualTo(56.dp)
                val texts = rule.onAllNodes(SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult), useUnmergedTree = true)
                repeat(texts.fetchSemanticsNodes().size) {
                    assertFullyContained(texts[it], viewport); assertTextFits(texts[it])
                }
            }
        }
    }

    @Test fun shortInformationKeepsTitleAndCloseVisibleWhileCopyScrolls() {
        for (height in listOf(400, 280)) {
            var closed = false
            showInformation(320, height, 2f, mdas = true) { closed = true }
            val viewport = rule.onNodeWithTag("dialog_viewport").getUnclippedBoundsInRoot()
            val title = rule.onNodeWithText("MATH FRUITS")
            val close = rule.onNodeWithText("CLOSE")
            val scroll = informationScroll()
            val titleBounds = assertFullyContained(title.assertIsDisplayed(), viewport)
            val closeBounds = assertFullyContained(close.assertIsDisplayed().assertHeightIsAtLeast(48.dp), viewport)
            val copyBounds = assertFullyContained(scroll, viewport)
            assertSeparatedAbove(titleBounds, copyBounds)
            assertSeparatedAbove(copyBounds, closeBounds)
            assertTextFits(title)
            assertTextFits(rule.onNodeWithText("CLOSE", useUnmergedTree = true))

            val range = scroll.fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange]
            if (height == 280) assertTrue("Expected copy to overflow at 280 dp", range.maxValue() > 0f)
            if (range.maxValue() > 0f) {
                scroll.performTouchInput { swipeUp() }
                rule.runOnIdle { assertTrue("Copy did not scroll", range.value() > 0f) }
                assertEquals(titleBounds, assertFullyContained(title.assertIsDisplayed(), viewport))
                assertEquals(closeBounds, assertFullyContained(close.assertIsDisplayed(), viewport))
            }
            close.performClick()
            rule.runOnIdle { assertTrue(closed) }
        }
    }
}
