package com.acp.snakemath.feature.shop

import android.graphics.Bitmap
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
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
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.acp.snakemath.app.MainActivity
import com.acp.snakemath.core.model.ShopKind
import com.acp.snakemath.core.model.SnakeSkin
import com.acp.snakemath.core.ui.theme.SnakeMathTheme
import com.acp.snakemath.data.repository.CoinsState
import com.acp.snakemath.feature.home.HomeScreen
import com.acp.snakemath.feature.home.HomeUiState
import com.acp.snakemath.feature.home.assertFullyContained
import com.acp.snakemath.testutil.FakeCoinRepository
import com.acp.snakemath.testutil.captureWindow
import com.acp.snakemath.testutil.keepScreenshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** The shop screen with the real rules over a fake wallet. Nothing here touches the saved coins. */
class ShopScreenTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private val coins = FakeCoinRepository(wallet(240))
    private var backs = 0

    private fun wallet(total: Int, vararg bought: SnakeSkin, inUse: SnakeSkin? = null) =
        CoinsState.Ready(total, bought.toSet(), inUse?.let { mapOf(ShopKind.SNAKE to it) } ?: emptyMap())

    /** The shop in an area of [width] by [height] dp; at [density] 1 a dp is a pixel. */
    private fun show(width: Int = 360, height: Int = 760, fontScale: Float = 1f, density: Float? = null) {
        val owner = ShopViewModel(coins, SavedStateHandle())
        rule.activity.setContent {
            val device = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density ?: device, fontScale)) {
                Box(Modifier.requiredSize(width.dp, height.dp).testTag("viewport")
                    .consumeWindowInsets(WindowInsets.safeDrawing)) {
                    val state = owner.uiState.collectAsStateWithLifecycle()
                    SnakeMathTheme { ShopScreen(state.value, owner::show, owner::buy, owner::use, { backs++ }) }
                }
            }
        }
        rule.waitForIdle()
    }

    private fun card(skin: SnakeSkin) = rule.onNodeWithTag("shop_card_${skin.id}")
    private fun action() = rule.onNodeWithTag("shop_action")

    private fun waitFor(tag: String) = rule.waitUntil(30_000) {
        rule.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    }

    private fun waitForPictures(skin: SnakeSkin? = null) {
        for (each in SnakeSkin.entries) waitFor("shop_picture_${each.id}")
        if (skin != null) waitFor("shop_preview_${skin.id}")
    }

    @Test fun cardsSayNamePriceOrOwnershipAndWhichIsShown() {
        coins.state.value = wallet(240, SnakeSkin.BERRY, inUse = SnakeSkin.BERRY)
        show()
        val spoken = mapOf(SnakeSkin.LEAFY to "LEAFY, owned", SnakeSkin.BERRY to "BERRY, in use",
            SnakeSkin.TIGER to "TIGER, 150 coins", SnakeSkin.LOLLY to "LOLLY, 200 coins",
            SnakeSkin.CORAL to "CORAL, 300 coins", SnakeSkin.GALAXY to "GALAXY, 400 coins")
        for ((skin, words) in spoken) {
            card(skin).assertContentDescriptionEquals(words).assertHasClickAction()
            if (skin == SnakeSkin.BERRY) card(skin).assertIsSelected() else card(skin).assertIsNotSelected()
        }
        rule.onNodeWithContentDescription("You have 240 coins").assertIsDisplayed()
        action().assertContentDescriptionEquals("IN USE").assertIsNotEnabled()
    }

    @Test fun aTapOnlyShowsAndTheButtonBuysThenUses() {
        show()
        card(SnakeSkin.TIGER).performClick()
        card(SnakeSkin.TIGER).assertIsSelected()
        action().assertContentDescriptionEquals("Buy TIGER for 150 coins").assertIsEnabled()
        assertEquals(emptyList<Any>(), coins.boughtAsked + coins.used)
        action().performClick()
        rule.onNodeWithContentDescription("You have 90 coins").assertIsDisplayed()
        card(SnakeSkin.TIGER).assertContentDescriptionEquals("TIGER, owned")
        action().assertContentDescriptionEquals("USE TIGER").assertIsEnabled()
        // Buying does not put it in use.
        card(SnakeSkin.LEAFY).assertContentDescriptionEquals("LEAFY, in use")
        action().performClick()
        card(SnakeSkin.TIGER).assertContentDescriptionEquals("TIGER, in use")
        action().assertContentDescriptionEquals("IN USE").assertIsNotEnabled()
        assertEquals(listOf(SnakeSkin.TIGER), coins.boughtAsked)
        assertEquals(listOf(SnakeSkin.TIGER), coins.used)
        card(SnakeSkin.GALAXY).performScrollTo().performClick()
        action().assertContentDescriptionEquals("GALAXY needs 310 more coins").assertIsNotEnabled()
        rule.onNodeWithContentDescription("Back to Home").performClick()
        assertEquals(1, backs)
    }

    @Test fun unknownCoinsShowADashAndBuyingIsOff() {
        coins.state.value = CoinsState.Unavailable
        show()
        rule.onNodeWithContentDescription("Coins, unavailable").assertIsDisplayed()
        rule.onNodeWithText("—", useUnmergedTree = true).assertIsDisplayed()
        card(SnakeSkin.BERRY).performClick()
        action().assertContentDescriptionEquals("Buy BERRY for 100 coins").assertIsNotEnabled()
    }

    @Test fun smallPhoneFits() = assertFits(320, 520, 1f)
    @Test fun smallPhoneFitsWithTextAtOneAndAHalf() = assertFits(320, 520, 1.5f)
    @Test fun smallPhoneFitsWithTextAtDouble() = assertFits(320, 520, 2f)
    @Test fun phoneFitsWithTextAtDouble() = assertFits(390, 800, 2f)
    @Test fun tabletFits() = assertFits(1024, 704, 1f)
    @Test fun tabletFitsWithTextAtDouble() = assertFits(1024, 704, 2f)

    /** Nothing is cut off: the header and the button show at once, and every card can be reached whole. */
    private fun assertFits(width: Int, height: Int, fontScale: Float) {
        for (state in listOf(wallet(100_000), wallet(240, SnakeSkin.BERRY, inUse = SnakeSkin.BERRY))) {
            coins.state.value = state
            show(width, height, fontScale, density = 1f)
            val viewport = rule.onNodeWithTag("viewport").getUnclippedBoundsInRoot()
            for (skin in listOf(SnakeSkin.GALAXY, SnakeSkin.BERRY, SnakeSkin.TIGER)) {
                card(skin).performScrollTo().performClick()
                assertFullyContained(card(skin), viewport)
                card(skin).assertIsDisplayed().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
                assertFullyContained(action(), viewport)
                action().assertIsDisplayed().assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
                texts()
            }
            for (skin in SnakeSkin.entries) {
                card(skin).performScrollTo()
                assertFullyContained(card(skin), viewport)
                card(skin).assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
                texts()
            }
            assertFullyContained(rule.onNodeWithTag("shop_coins"), viewport)
            val back = rule.onNodeWithContentDescription("Back to Home")
            assertFullyContained(back, viewport)
            back.assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        }
    }

    private fun texts() {
        val nodes = rule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),
            useUnmergedTree = true)
        repeat(nodes.fetchSemanticsNodes().size) { assertOneWholeLine(nodes[it]) }
    }

    /**
     * Every text in the shop is one line, several of them sized to fit. For those the reported style keeps
     * the asked size, so this reads the paragraph that was laid out rather than measuring the style again.
     */
    private fun assertOneWholeLine(node: SemanticsNodeInteraction) {
        val layouts = mutableListOf<TextLayoutResult>()
        node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        for (layout in layouts) {
            val text = layout.layoutInput.text
            val paragraph = layout.multiParagraph
            assertEquals("$text is on one line", 1, layout.lineCount)
            assertTrue("$text is too wide: ${paragraph.intrinsics.maxIntrinsicWidth} in ${layout.size}",
                paragraph.intrinsics.maxIntrinsicWidth <= layout.size.width + 1f)
            assertTrue("$text is too tall: ${paragraph.height} in ${layout.size}",
                paragraph.height <= layout.size.height + 1f)
            assertTrue("$text is cut", !paragraph.didExceedMaxLines && !layout.isLineEllipsized(0))
        }
    }

    /** Each card draws its own snake: its colour is found in its picture. */
    @Test fun eachCardPictureShowsItsOwnSnake() {
        show()
        waitForPictures(SnakeSkin.LEAFY)
        val colours = mapOf(SnakeSkin.LEAFY to 0x8ABA16, SnakeSkin.BERRY to 0x3987DB, SnakeSkin.TIGER to 0xF08F25,
            SnakeSkin.LOLLY to 0xF272A7, SnakeSkin.CORAL to 0xD63A36, SnakeSkin.GALAXY to 0x472C97)
        for ((skin, colour) in colours) {
            card(skin).performScrollTo()
            val picture = rule.captureWindow(rule.onNodeWithTag("shop_picture_${skin.id}", useUnmergedTree = true))
            val near = count(picture, colour)
            assertTrue("$skin: $near pixels near its colour", near > picture.width * picture.height / 60)
        }
    }

    private fun count(bitmap: Bitmap, rgb: Int): Int {
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        return pixels.count { pixel ->
            listOf(0, 8, 16).all { kotlin.math.abs((pixel shr it and 255) - (rgb shr it and 255)) <= 24 }
        }
    }

    private fun keep(name: String) = rule.activity.keepScreenshot(
        rule.captureWindow(rule.onNodeWithTag("viewport")), name)

    @Test fun screenshotWithASnakeToBuy() {
        show(392, 820)
        card(SnakeSkin.TIGER).performClick()
        waitForPictures(SnakeSkin.TIGER)
        keep("shop-buy")
    }

    @Test fun screenshotWithTooFewCoins() {
        show(392, 820)
        card(SnakeSkin.GALAXY).performClick()
        waitForPictures(SnakeSkin.GALAXY)
        keep("shop-too-few")
    }

    @Test fun screenshotOfASmallPhoneWithDoubleText() {
        show(320, 520, fontScale = 2f, density = 2.75f)
        card(SnakeSkin.TIGER).performClick()
        waitForPictures()
        keep("shop-small-200")
    }

    @Test fun screenshotOfATablet() {
        coins.state.value = wallet(900, SnakeSkin.BERRY, inUse = SnakeSkin.BERRY)
        show(1024, 720, density = 1.4f)
        card(SnakeSkin.CORAL).performClick()
        waitForPictures(SnakeSkin.CORAL)
        keep("shop-tablet")
    }

    @Test fun screenshotOfHome() {
        rule.activity.setContent {
            Box(Modifier.requiredSize(392.dp, 820.dp).testTag("viewport")
                .consumeWindowInsets(WindowInsets.safeDrawing)) {
                SnakeMathTheme { HomeScreen(HomeUiState(120, 340, coins = 240), {}, {}, {}) }
            }
        }
        rule.waitForIdle()
        keep("home")
    }
}
