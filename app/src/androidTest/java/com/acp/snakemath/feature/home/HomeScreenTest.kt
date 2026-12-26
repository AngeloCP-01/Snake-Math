package com.acp.snakemath.feature.home

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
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
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class HomeScreenTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private fun setContent(content: @Composable () -> Unit) {
        rule.runOnUiThread { rule.activity.setContent(content = content) }
    }

    private fun card(mode: String) = rule.onNodeWithTag("mode_card_$mode")

    private fun show(state: HomeUiState, classic: () -> Unit = {}, mdas: () -> Unit = {},
        shop: () -> Unit = {}, settings: () -> Unit = {}) {
        setContent { SnakeMathTheme { HomeScreen(state, classic, mdas, shop, settings) } }
    }

    @Test fun homeFitsPhoneSizesWithoutScrolling() {
        for (scale in listOf(1f, 1.5f, 2f)) {
            assertFits(320, 504, scale, 88, 68, 56)
            assertFits(360, 576, scale, 88, 68, 56)
            assertFits(390, 780, scale, 116, 88, 68)
        }
    }

    @Test fun homeFitsTabletWithoutScrolling() {
        for (scale in listOf(1f, 1.5f, 2f)) assertFits(1024, 704, scale, 148, 116, 80)
    }

    @Test fun homeFitsShortPhonesAtMaximumTextSize() {
        assertFits(320, 416, 2f, 88, 68, 56)
        assertFits(320, 400, 2f, 88, 68, 56)
        assertFits(360, 480, 2f, 88, 68, 56)
    }

    private fun assertFits(width: Int, height: Int, scale: Float, cardHeight: Int, tile: Int, play: Int) {
        // Allow 64 dp for system insets in the reference profiles.
        for (state in listOf(HomeUiState(120, 340), HomeUiState(3170, 9999), HomeUiState())) {
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(1f, scale)) {
                    Box(Modifier.requiredSize(width.dp, height.dp).testTag("viewport")
                        .consumeWindowInsets(WindowInsets.safeDrawing)) {
                        SnakeMathTheme { HomeScreen(state.copy(coins = 100_000), {}, {}, {}, {}) }
                    }
                }
            }
            val viewport = rule.onNodeWithTag("viewport").getUnclippedBoundsInRoot()
            val coins = assertFullyContained(rule.onNodeWithTag("home_coins"), viewport)
            val logo = assertFullyContained(rule.onNodeWithContentDescription("Snake & Math"), viewport)
            assertSeparatedAbove(coins, logo)
            // Only the shortest screens have no room for the snake.
            val mascot = if (height <= 480) {
                rule.onNodeWithTag("home_mascot", useUnmergedTree = true).assertDoesNotExist()
                logo
            } else assertFullyContained(rule.onNodeWithTag("home_mascot", useUnmergedTree = true)
                .assertHeightIsAtLeast(40.dp), viewport).also { assertSeparatedAbove(logo, it) }
            val classic = assertCardFits("classic", "Classic Apple", "CLASSIC", "APPLE", state.classicBest,
                viewport, cardHeight, tile, play)
            val math = assertCardFits("mdas", "Math Fruits", "MATH", "FRUITS", state.mdasBest,
                viewport, cardHeight, tile, play)
            val shop = assertFitsButton("SHOP", viewport)
            val settings = assertFitsButton("SETTINGS", viewport)
            assertSeparatedAbove(classic, math)
            assertSeparatedAbove(math, shop)
            assertSeparatedAbove(math, settings)
            assertEquals(shop.top, settings.top)
            assertEquals(shop.bottom, settings.bottom)
            assertTrue(shop.right < settings.left)
            assertEquals(classic.left, math.left)
            assertEquals(classic.right, math.right)
            assertEquals(classic.left, shop.left)
            assertEquals(classic.right, settings.right)
            if (width > height) {
                assertTrue(maxOf(logo.right, mascot.right) <= classic.left)
                assertSeparatedAbove(coins, classic)
            } else assertSeparatedAbove(mascot, classic)
            rule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollBy)).assertCountEquals(0)
            val texts = rule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),
                useUnmergedTree = true)
            repeat(texts.fetchSemanticsNodes().size) {
                assertFullyContained(texts[it], viewport)
                assertShrunkTextFits(texts[it])
            }
        }
    }

    /**
     * Shrunk text is judged by its own paragraph, as assertTextFits would measure it unshrunk. Text that kept
     * its size can report a false overflow there, so that is measured again at its real size.
     */
    private fun assertShrunkTextFits(node: SemanticsNodeInteraction) {
        val layouts = mutableListOf<TextLayoutResult>()
        node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        val text = layouts.single().layoutInput.text
        assertEquals("$text lines", text.text.lines().size, layouts.single().lineCount)
        if (layouts.single().hasVisualOverflow) assertTextFits(node)
    }

    private fun assertFitsButton(label: String, viewport: DpRect): DpRect {
        val button = rule.onNodeWithText(label).assertHasClickAction()
            .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        return assertFullyContained(button, viewport)
    }

    private fun assertCardFits(mode: String, name: String, first: String, second: String, score: Int?,
        viewport: DpRect, height: Int, tileSize: Int, playSize: Int): DpRect {
        val card = card(mode).assertHasClickAction().assertHeightIsEqualTo(height.dp).assertWidthIsAtLeast(48.dp)
        val bounds = assertFullyContained(card, viewport)
        val tile = rule.onNodeWithTag("mode_fruit_$mode", useUnmergedTree = true)
            .assertWidthIsEqualTo(tileSize.dp).assertHeightIsEqualTo(tileSize.dp)
        val play = rule.onNodeWithTag("mode_face_$mode", useUnmergedTree = true)
            .assertWidthIsEqualTo(playSize.dp).assertHeightIsEqualTo(playSize.dp).assertHasNoClickAction()
        val info = rule.onNodeWithContentDescription("About $name").assertHasClickAction()
            .assertWidthIsEqualTo(48.dp).assertHeightIsEqualTo(48.dp)
        val tileBounds = assertFullyContained(tile, bounds)
        val infoBounds = assertFullyContained(info, bounds)
        val playBounds = assertFullyContained(play, bounds)
        assertTrue(infoBounds.right <= playBounds.left + .5.dp)
        val textBounds = listOf(first, second, score?.toString() ?: "—").map { text ->
            val node = rule.onNode(hasText(text) and hasAnyAncestor(hasTestTag("mode_card_$mode")), useUnmergedTree = true)
            val layouts = mutableListOf<TextLayoutResult>()
            node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
            assertEquals(1, layouts.single().lineCount)
            assertFalse("$text is cut", layouts.single().hasVisualOverflow)
            val line = assertFullyContained(node, bounds)
            assertTrue(tileBounds.right <= line.left + .5.dp)
            assertTrue(line.right <= infoBounds.left + .5.dp)
            // The font's box is much taller than its capitals and digits, so the letters are compared.
            val baseline = line.top + layouts.single().firstBaseline.dp
            val letters = with(layouts.single().layoutInput) { with(density) { style.fontSize.toPx() } * .7f }
            DpRect(line.left, baseline - letters.dp, line.right, baseline)
        }
        textBounds.zipWithNext().forEach { (above, below) -> assertSeparatedAbove(above, below) }
        val trophy = assertFullyContained(rule.onNodeWithTag("mode_trophy_$mode", useUnmergedTree = true), bounds)
        assertTrue(tileBounds.right <= trophy.left + .5.dp)
        assertTrue(trophy.right <= textBounds.last().left + .5.dp)
        return bounds
    }

    @Test fun modesAreSingleButtonsWithIndependentScoresAndInfoActions() {
        show(HomeUiState(120, 340))
        for ((mode, name, best) in listOf(Triple("classic", "Classic Apple", "Classic best, 120"),
            Triple("mdas", "Math Fruits", "Math best, 340"))) {
            card(mode).assertIsDisplayed().assertHasClickAction().assertContentDescriptionEquals("Play $name, $best")
                .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
                .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Text))
            rule.onNodeWithContentDescription("About $name").assertHasClickAction()
                .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        }
        rule.onAllNodes(hasClickAction()).assertCountEquals(6)
        for (label in listOf("PLAY", "THEMES", "BEST SCORES", "A little game of growth", "Easy", "Medium", "Hard")) {
            rule.onNodeWithText(label).assertDoesNotExist()
        }
    }

    @Test fun loadingScoresAreBlankAndKeepTheCardSize() {
        var state by mutableStateOf(HomeUiState(120, 340))
        setContent { SnakeMathTheme { HomeScreen(state, {}, {}, {}, {}) } }
        val filled = listOf("classic", "mdas").map { card(it).getUnclippedBoundsInRoot() }
        rule.runOnIdle { state = HomeUiState(loading = true, coinsLoading = true) }
        rule.onNodeWithContentDescription("Play Classic Apple, Classic best, loading").assertExists()
        rule.onNodeWithContentDescription("Play Math Fruits, Math best, loading").assertExists()
        rule.onNodeWithContentDescription("Coins, loading").assertExists()
        for (text in listOf("—", "120", "340")) rule.onAllNodesWithText(text, useUnmergedTree = true).assertCountEquals(0)
        assertEquals(filled, listOf("classic", "mdas").map { card(it).getUnclippedBoundsInRoot() })
    }

    @Test fun missingScoresAreUnavailable() {
        show(HomeUiState())
        rule.onNodeWithContentDescription("Play Classic Apple, Classic best, unavailable").assertExists()
        rule.onNodeWithContentDescription("Play Math Fruits, Math best, unavailable").assertExists()
        rule.onNodeWithContentDescription("Coins, unavailable").assertExists()
        rule.onAllNodesWithText("—", useUnmergedTree = true).assertCountEquals(3)
    }

    @Test fun coinsAreShownAndSpoken() {
        for ((coins, spoken) in listOf(240 to "You have 240 coins", 1 to "You have 1 coin", 0 to "You have 0 coins")) {
            show(HomeUiState(120, 340, coins = coins))
            rule.onNodeWithContentDescription(spoken).assertIsDisplayed()
            rule.onNodeWithText("$coins", useUnmergedTree = true).assertIsDisplayed()
        }
    }

    @Test fun actionsDispatchSeparateCallbacks() {
        var classic = 0
        var mdas = 0
        var shops = 0
        var settings = 0
        show(HomeUiState(), { classic++ }, { mdas++ }, { shops++ }, { settings++ })
        rule.onNodeWithTag("mode_fruit_classic", useUnmergedTree = true).performTouchInput { click() }
        rule.runOnIdle { assertEquals(listOf(1, 0, 0, 0), listOf(classic, mdas, shops, settings)) }
        rule.onNodeWithTag("mode_face_mdas", useUnmergedTree = true).performTouchInput { click() }
        rule.runOnIdle { assertEquals(listOf(1, 1, 0, 0), listOf(classic, mdas, shops, settings)) }
        rule.onNodeWithText("SHOP").performClick()
        rule.runOnIdle { assertEquals(listOf(1, 1, 1, 0), listOf(classic, mdas, shops, settings)) }
        rule.onNodeWithText("SETTINGS").performClick()
        rule.runOnIdle { assertEquals(listOf(1, 1, 1, 1), listOf(classic, mdas, shops, settings)) }
    }

    @Test fun touchInformationKeepsFullCopyWithoutStarting() {
        var starts = 0
        show(HomeUiState(), { starts++ }, { starts++ })
        for ((name, copy) in listOf(
            "About Classic Apple" to "Wrap around the edges. Avoid your own body.",
            "About Math Fruits" to "Solve the question. Find its fruit. Five lives to keep learning. " +
                "Practises the order of operations.")) {
            rule.onNodeWithText(copy).assertDoesNotExist()
            rule.onNodeWithContentDescription(name).performTouchInput { click() }
            rule.onNodeWithText(copy).assertIsDisplayed()
            rule.onNodeWithText("CLOSE").performClick()
            rule.onNodeWithText(copy).assertDoesNotExist()
            rule.onNodeWithContentDescription(name).performClick()
            rule.waitUntil(5_000) { !rule.activity.hasWindowFocus() }
            androidx.test.platform.app.InstrumentationRegistry.getInstrumentation()
                .sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
            rule.onNodeWithText(copy).assertDoesNotExist()
            card("classic").assertExists()
        }
        rule.runOnIdle { assertEquals(0, starts) }
    }

    @OptIn(ExperimentalTestApi::class)
    @Test fun keyboardInformationReturnsInputFocusAfterBothDismissals() {
        lateinit var inputMode: InputModeManager
        setContent {
            val current = LocalInputModeManager.current
            SideEffect { inputMode = current }
            SnakeMathTheme { HomeScreen(HomeUiState(), {}, {}, {}, {}) }
        }
        rule.runOnIdle { org.junit.Assert.assertTrue(inputMode.requestInputMode(InputMode.Keyboard)) }
        for (name in listOf("About Classic Apple", "About Math Fruits")) {
            val origin = rule.onNodeWithContentDescription(name)
            origin.performSemanticsAction(SemanticsActions.RequestFocus) { it() }
            origin.assertIsFocused().performKeyInput { pressKey(Key.Enter) }
            rule.onNodeWithText("CLOSE").performSemanticsAction(SemanticsActions.RequestFocus) { it() }
            rule.onNodeWithText("CLOSE").assertIsFocused().performKeyInput { pressKey(Key.Enter) }
            rule.waitUntil(5_000) { rule.activity.hasWindowFocus() }
            origin.assertIsFocused().performKeyInput { pressKey(Key.Enter) }
            rule.waitUntil(5_000) { !rule.activity.hasWindowFocus() }
            androidx.test.platform.app.InstrumentationRegistry.getInstrumentation()
                .sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
            rule.waitUntil(5_000) { rule.activity.hasWindowFocus() }
            origin.assertIsFocused()
        }
    }

    private fun showInformation(width: Int, height: Int, scale: Float, mdas: Boolean, onClose: () -> Unit = {}) {
        setContent {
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
                val texts = rule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true)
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
