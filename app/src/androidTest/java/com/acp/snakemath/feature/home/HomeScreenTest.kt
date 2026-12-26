package com.acp.snakemath.feature.home

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.SemanticsActions
import org.junit.Assert.assertTrue
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.acp.snakemath.app.MainActivity
import com.acp.snakemath.core.ui.theme.SnakeMathTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class HomeScreenTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    @Test fun homeFitsSmallPhoneWithoutScrolling() = assertFits(320, 504, 1f)
    @Test fun homeFitsReferencePhoneWithoutScrolling() = assertFits(390, 780, 1f)
    @Test fun homeFitsTabletWithoutScrolling() = assertFits(1024, 704, 1f)
    @Test fun homeFitsTabletWithLargeTextWithoutScrolling() = assertFits(1024, 704, 1.5f)
    @Test fun homeFitsSmallPhoneWithLargeTextWithoutScrolling() = assertFits(320, 504, 1.5f)
    @Test fun homeFitsReferencePhoneWithLargeTextWithoutScrolling() = assertFits(390, 780, 1.5f)
    @Test fun homeFitsShortPhonesAtMaximumTextSize() {
        assertFits(320, 480, 2f)
        assertFits(320, 400, 2f)
        assertFits(360, 480, 2f)
    }

    private fun assertFits(width: Int, height: Int, fontScale: Float) {
        assertFits(width, height, fontScale, 120, 340)
        assertFits(width, height, fontScale, 3170, 3170)
    }

    private fun assertFits(width: Int, height: Int, fontScale: Float, classic: Int, mdas: Int) {
        // Test the available content area after system insets at native layout density 1.
        // This lets a phone emulator measure tablet content without display overrides.
        rule.activity.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, fontScale)) {
                Box(Modifier.requiredSize(width.dp, height.dp).testTag("viewport")
                    .consumeWindowInsets(WindowInsets.safeDrawing)) {
                    SnakeMathTheme { HomeScreen(HomeUiState(classic, mdas, coins = 100_000), {}, {}, {}) }
                }
            }
        }
        val viewport = rule.onNodeWithTag("viewport").getUnclippedBoundsInRoot()
        listOf("PLAY", "SHOP", "SETTINGS", "Classic best", "Math best", "$classic", "$mdas").distinct().forEach { text ->
            val nodes = rule.onAllNodesWithText(text, useUnmergedTree = true)
            val count = if (classic == mdas && text == "$classic") 2 else 1
            nodes.assertCountEquals(count)
            repeat(count) {
                nodes[it].assertIsDisplayed()
                assertFullyContained(nodes[it], viewport)
                assertTextFits(nodes[it])
                if (text == "$classic" || text == "$mdas") assertOneLine(nodes[it])
            }
        }
        rule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollBy)).assertCountEquals(0)
        val title = assertFullyContained(rule.onNodeWithContentDescription("Snake & Math"), viewport)
        val subtitleNode = rule.onNodeWithText("A little game of growth")
        val subtitle = if (height == 400 && fontScale == 2f) {
            subtitleNode.assertDoesNotExist()
            null
        } else assertFullyContained(subtitleNode, viewport)
        val mascot = assertFullyContained(rule.onNodeWithTag("home_mascot", useUnmergedTree = true), viewport)
        val play = assertFullyContained(rule.onNodeWithText("PLAY"), viewport)
        val panel = assertFullyContained(rule.onNodeWithTag("best_scores_panel"), viewport)
        val settings = assertFullyContained(rule.onNodeWithText("SETTINGS"), viewport)
        val textNodes = rule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true)
        repeat(textNodes.fetchSemanticsNodes().size) { index ->
            assertFullyContained(textNodes[index], viewport)
            assertTextFits(textNodes[index])
        }
        val coins = assertFullyContained(rule.onNodeWithTag("home_coins"), viewport)
        assertSeparatedAbove(coins, title)
        if (subtitle != null) assertSeparatedAbove(title, subtitle)
        assertSeparatedAbove(subtitle ?: title, mascot)
        assertSeparatedAbove(play, panel)
        assertSeparatedAbove(panel, settings)
        val shop = assertFullyContained(rule.onNodeWithText("SHOP"), viewport)
        assertEquals("SHOP and SETTINGS share a row", settings.top, shop.top)
        assertTrue("SHOP is left of SETTINGS", shop.right < settings.left)
        if (width > height) {
            assertTrue("Tablet columns overlap", maxOf(title.right, subtitle?.right ?: title.right, mascot.right) <=
                minOf(play.left, panel.left, shop.left))
        } else {
            assertSeparatedAbove(mascot, play)
        }
        for (text in listOf("PLAY", "SHOP", "SETTINGS")) {
            rule.onNodeWithText(text).assertHasClickAction().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        }
    }

    @Test fun loadingScoresAreBlankAndKeepThePanelSize() {
        show(HomeUiState(120, 340))
        val filled = rule.onNodeWithTag("best_scores_panel").getUnclippedBoundsInRoot()
        show(HomeUiState(loading = true, coinsLoading = true))
        rule.onNodeWithContentDescription("Classic best, loading").assertExists()
        rule.onNodeWithContentDescription("Math best, loading").assertExists()
        rule.onNodeWithContentDescription("Coins, loading").assertExists()
        rule.onAllNodesWithText("—", useUnmergedTree = true).assertCountEquals(0)
        assertEquals(filled, rule.onNodeWithTag("best_scores_panel").getUnclippedBoundsInRoot())
    }

    private fun show(state: HomeUiState, play: () -> Unit = {}, settings: () -> Unit = {},
        shop: () -> Unit = {}) {
        rule.activity.setContentForTest(state, play, shop, settings)
    }

    @Test fun scoresRetainModeAssociation() {
        show(HomeUiState(120, 340))
        rule.onNodeWithContentDescription("Classic best, 120").assertExists()
        rule.onNodeWithContentDescription("Math best, 340").assertExists()
        rule.onNodeWithText("1280").assertDoesNotExist()
        rule.onNodeWithText("THEMES").assertDoesNotExist()
    }

    @Test fun missingScoresAreUnavailable() {
        show(HomeUiState())
        rule.onNodeWithContentDescription("Classic best, unavailable").assertExists()
        rule.onNodeWithContentDescription("Math best, unavailable").assertExists()
        rule.onNodeWithContentDescription("Coins, unavailable").assertExists()
        rule.onAllNodesWithText("—", useUnmergedTree = true).assertCountEquals(3)
    }

    @Test fun coinsAreShownAndSpoken() {
        for ((coins, spoken) in listOf(240 to "You have 240 coins", 1 to "You have 1 coin",
            0 to "You have 0 coins")) {
            show(HomeUiState(120, 340, coins = coins))
            rule.onNodeWithContentDescription(spoken).assertIsDisplayed()
            rule.onNodeWithText("$coins", useUnmergedTree = true).assertIsDisplayed()
        }
    }

    @Test fun actionsDispatchSeparateCallbacks() {
        var plays = 0
        var shops = 0
        var settings = 0
        show(HomeUiState(), { plays++ }, { settings++ }, { shops++ })
        rule.onNodeWithText("PLAY").performClick()
        rule.runOnIdle { assertEquals(listOf(1, 0, 0), listOf(plays, shops, settings)) }
        rule.onNodeWithText("SHOP").performClick()
        rule.runOnIdle { assertEquals(listOf(1, 1, 0), listOf(plays, shops, settings)) }
        rule.onNodeWithText("SETTINGS").performClick()
        rule.runOnIdle { assertEquals(listOf(1, 1, 1), listOf(plays, shops, settings)) }
    }
}

private fun MainActivity.setContentForTest(state: HomeUiState, play: () -> Unit, shop: () -> Unit,
    settings: () -> Unit) {
    setContent { SnakeMathTheme { HomeScreen(state, play, shop, settings) } }
}
