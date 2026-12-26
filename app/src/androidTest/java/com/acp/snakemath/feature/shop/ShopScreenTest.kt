package com.acp.snakemath.feature.shop

import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.platform.app.InstrumentationRegistry
import com.acp.snakemath.app.MainActivity
import com.acp.snakemath.core.model.BoardTheme
import com.acp.snakemath.core.model.ShopItem
import com.acp.snakemath.core.model.ShopKind
import com.acp.snakemath.core.model.SnakeSkin
import com.acp.snakemath.core.ui.drawing.BoardLook
import com.acp.snakemath.core.ui.theme.SnakeMathTheme
import com.acp.snakemath.data.repository.CoinsState
import com.acp.snakemath.feature.home.HomeScreen
import com.acp.snakemath.feature.home.HomeUiState
import com.acp.snakemath.feature.home.assertFullyContained
import com.acp.snakemath.testutil.FakeCoinRepository
import com.acp.snakemath.testutil.captureWindow
import com.acp.snakemath.testutil.keepScreenshot
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

/** The shop screen with the real rules over a fake wallet. Nothing here touches the saved coins. */
class ShopScreenTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private val coins = FakeCoinRepository(wallet(240))
    private var backs = 0

    private fun wallet(total: Int, vararg bought: ShopItem, inUse: ShopItem? = null) =
        CoinsState.Ready(total, bought.toSet(), inUse?.let { mapOf(it.kind to it) } ?: emptyMap())

    /** The shop in an area of [width] by [height] dp; at [density] 1 a dp is a pixel. */
    private fun show(width: Int = 360, height: Int = 760, fontScale: Float = 1f, density: Float? = null) {
        val owner = ShopViewModel(coins, SavedStateHandle())
        // On the UI thread: a test that hosts again does so while the last screen's pictures are still arriving
        // there, and composing from the test's thread at the same time can corrupt the composition.
        rule.runOnUiThread {
            rule.activity.setContent {
                val device = LocalDensity.current.density
                CompositionLocalProvider(LocalDensity provides Density(density ?: device, fontScale)) {
                    Box(Modifier.requiredSize(width.dp, height.dp).testTag("viewport")
                        .consumeWindowInsets(WindowInsets.safeDrawing)) {
                        val state = owner.uiState.collectAsStateWithLifecycle()
                        SnakeMathTheme {
                            ShopScreen(state.value, owner::showTab, owner::show, owner::buy, owner::use, { backs++ })
                        }
                    }
                }
            }
        }
        rule.waitForIdle()
    }

    private fun card(item: ShopItem) = rule.onNodeWithTag("shop_card_${item.id}")
    private fun tab(kind: ShopKind) = rule.onNodeWithTag("shop_tab_${kind.name.lowercase()}")
    private fun action() = rule.onNodeWithTag("shop_action")

    private fun waitFor(tag: String) = rule.waitUntil(30_000) {
        rule.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    }

    /** The pictures of the open tab's cards, and the preview of [skin] on [board] if one is named. */
    private fun waitForPictures(skin: SnakeSkin? = null, board: BoardTheme = BoardTheme.GRASS,
        kind: ShopKind = ShopKind.SNAKE) {
        for (each in kind.items) waitFor(pictureOf(each))
        if (skin != null) waitFor("shop_preview_${skin.id}_${board.id}")
    }

    private fun pictureOf(item: ShopItem) = "shop_picture_" + when (item) {
        is SnakeSkin -> "${item.id}_${BoardTheme.GRASS.id}"
        is BoardTheme -> "${SnakeSkin.LEAFY.id}_${item.id}"
    }

    @Test fun theTabsSayWhichIsOpenAndShowItsCards() {
        show()
        for (kind in ShopKind.entries) {
            tab(kind).assertHasClickAction().assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
            tab(kind).assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))
        }
        tab(ShopKind.SNAKE).assertIsSelected()
        tab(ShopKind.BOARD).assertIsNotSelected()
        rule.onNodeWithText("SNAKES", useUnmergedTree = true).assertIsDisplayed()
        rule.onNodeWithText("BOARDS", useUnmergedTree = true).assertIsDisplayed()
        card(SnakeSkin.TIGER).performClick()
        tab(ShopKind.BOARD).performClick()
        tab(ShopKind.BOARD).assertIsSelected()
        tab(ShopKind.SNAKE).assertIsNotSelected()
        card(SnakeSkin.TIGER).assertDoesNotExist()
        val spoken = mapOf(BoardTheme.GRASS to "GRASS, in use", BoardTheme.SNOW to "SNOW, 100 coins",
            BoardTheme.DESERT to "DESERT, 150 coins", BoardTheme.NIGHT to "NIGHT, 200 coins",
            BoardTheme.CANDY to "CANDY, 250 coins", BoardTheme.STONE to "STONE, 300 coins")
        for ((board, words) in spoken) card(board).assertContentDescriptionEquals(words).assertHasClickAction()
        card(BoardTheme.GRASS).assertIsSelected()
        // Each tab keeps its own shown thing.
        tab(ShopKind.SNAKE).performClick()
        card(SnakeSkin.TIGER).assertIsSelected()
    }

    @Test fun aBoardIsShownThenBoughtAndUsed() {
        show()
        tab(ShopKind.BOARD).performClick()
        card(BoardTheme.SNOW).performClick()
        card(BoardTheme.SNOW).assertIsSelected()
        action().assertContentDescriptionEquals("Buy SNOW for 100 coins").assertIsEnabled()
        action().performClick()
        rule.onNodeWithContentDescription("You have 140 coins").assertIsDisplayed()
        action().assertContentDescriptionEquals("USE SNOW").assertIsEnabled()
        card(BoardTheme.GRASS).assertContentDescriptionEquals("GRASS, in use")
        action().performClick()
        card(BoardTheme.SNOW).assertContentDescriptionEquals("SNOW, in use")
        action().assertContentDescriptionEquals("IN USE").assertIsNotEnabled()
        assertEquals(listOf<ShopItem>(BoardTheme.SNOW), coins.boughtAsked)
        assertEquals(listOf<ShopItem>(BoardTheme.SNOW), coins.used)
        card(BoardTheme.STONE).performScrollTo().performClick()
        action().assertContentDescriptionEquals("STONE needs 160 more coins").assertIsNotEnabled()
    }

    /** The preview is the shown board with the shown snake, and each board card draws its own ground. */
    @Test fun thePreviewAndTheBoardCardsDrawTheirOwnBoards() {
        coins.state.value = wallet(240, SnakeSkin.BERRY, inUse = SnakeSkin.BERRY)
        show()
        waitForPictures(SnakeSkin.BERRY)
        tab(ShopKind.BOARD).performClick()
        waitForPictures(SnakeSkin.BERRY, kind = ShopKind.BOARD)
        for (board in BoardTheme.entries) {
            card(board).performScrollTo().performClick()
            waitFor("shop_preview_${SnakeSkin.BERRY.id}_${board.id}")
            val preview = rule.captureWindow(rule.onNodeWithTag("shop_preview"))
            assertEquals("$board preview", board, nearestGround(preview))
            val picture = rule.captureWindow(rule.onNodeWithTag(pictureOf(board), useUnmergedTree = true))
            assertEquals("$board card", board, nearestGround(picture))
            // LEAFY is on the card, whichever snake is in use.
            assertTrue("$board: LEAFY", count(picture, 0x8ABA16) > picture.width * picture.height / 100)
        }
    }

    /** The board whose ground colour most of the picture is nearest to. */
    private fun nearestGround(bitmap: Bitmap): BoardTheme {
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        fun middle(shift: Int) = IntArray(pixels.size) { pixels[it] shr shift and 255 }.apply { sort() }[pixels.size / 2]
        val colour = listOf(16, 8, 0).map(::middle)
        return BoardTheme.entries.minBy { board ->
            val ground = BoardLook.of(board).ground
            listOf(16, 8, 0).withIndex().maxOf { (i, shift) -> kotlin.math.abs(colour[i] - (ground shr shift and 255)) }
        }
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
        val states = listOf(wallet(100_000),
            wallet(240, SnakeSkin.BERRY, BoardTheme.SNOW, inUse = SnakeSkin.BERRY))
        for (state in states) for (kind in ShopKind.entries) {
            coins.state.value = state
            show(width, height, fontScale, density = 1f)
            tab(kind).performClick()
            val viewport = rule.onNodeWithTag("viewport").getUnclippedBoundsInRoot()
            // The longest button texts of each tab, among them.
            val some = if (kind == ShopKind.SNAKE) listOf(SnakeSkin.GALAXY, SnakeSkin.BERRY, SnakeSkin.TIGER)
                else listOf(BoardTheme.DESERT, BoardTheme.SNOW, BoardTheme.STONE)
            for (item in some) {
                card(item).performScrollTo().performClick()
                assertFullyContained(card(item), viewport)
                card(item).assertIsDisplayed().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
                assertFullyContained(action(), viewport)
                action().assertIsDisplayed().assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
                texts()
            }
            for (item in kind.items) {
                card(item).performScrollTo()
                assertFullyContained(card(item), viewport)
                card(item).assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
                texts()
            }
            for (each in ShopKind.entries) {
                assertFullyContained(tab(each), viewport)
                tab(each).assertIsDisplayed().assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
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
            val picture = rule.captureWindow(rule.onNodeWithTag(pictureOf(skin), useUnmergedTree = true))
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

    @Test fun screenshotOfBoardsWithOneToBuy() {
        show(392, 820)
        tab(ShopKind.BOARD).performClick()
        card(BoardTheme.SNOW).performClick()
        waitForPictures(SnakeSkin.LEAFY, BoardTheme.SNOW, ShopKind.BOARD)
        keep("shop-boards-buy")
    }

    @Test fun screenshotOfBoardsOnASmallPhoneWithDoubleText() {
        show(320, 520, fontScale = 2f, density = 2.75f)
        tab(ShopKind.BOARD).performClick()
        card(BoardTheme.DESERT).performClick()
        waitForPictures(kind = ShopKind.BOARD)
        keep("shop-boards-small-200")
    }

    @Test fun screenshotOfBoardsOnATablet() {
        coins.state.value = wallet(900, SnakeSkin.BERRY, inUse = SnakeSkin.BERRY)
        show(1024, 720, density = 1.4f)
        tab(ShopKind.BOARD).performClick()
        card(BoardTheme.NIGHT).performClick()
        waitForPictures(SnakeSkin.BERRY, BoardTheme.NIGHT, ShopKind.BOARD)
        keep("shop-boards-tablet")
    }

    /**
     * Opt-in (t042Timing=true): how long the pictures take from opening the shop and from changing the tab,
     * and the longest the main thread was away meanwhile. Run alone, so that the opening is a first one.
     */
    @Test fun measureOpeningAndTheTabChange() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("t042Timing") == "true")
        val handler = Handler(Looper.getMainLooper())
        fun measure(name: String, open: () -> Unit, kind: ShopKind) {
            val watching = AtomicBoolean(true)
            var longest = 0L
            // How long the main thread takes to get to a small task, asked from another thread. It rests
            // between, so that the test can still see the screen settle.
            val watch = thread {
                while (watching.get()) {
                    val ran = CountDownLatch(1)
                    val asked = SystemClock.uptimeMillis()
                    handler.post { ran.countDown() }
                    ran.await()
                    longest = maxOf(longest, SystemClock.uptimeMillis() - asked)
                    SystemClock.sleep(16)
                }
            }
            val from = SystemClock.uptimeMillis()
            open()
            val shown = SystemClock.uptimeMillis() - from
            waitForPictures(kind = kind)
            val whole = SystemClock.uptimeMillis() - from
            watching.set(false)
            watch.join()
            Log.i("SM.shop", "$name: screen $shown ms, every picture $whole ms, longest main-thread wait $longest ms")
        }
        measure("first opening", { show() }, ShopKind.SNAKE)
        measure("first BOARDS tab", { tab(ShopKind.BOARD).performClick() }, ShopKind.BOARD)
        measure("back to SNAKES", { tab(ShopKind.SNAKE).performClick() }, ShopKind.SNAKE)
        measure("BOARDS again", { tab(ShopKind.BOARD).performClick() }, ShopKind.BOARD)
    }

    @Test fun screenshotOfHome() {
        rule.runOnUiThread {
            rule.activity.setContent {
                Box(Modifier.requiredSize(392.dp, 820.dp).testTag("viewport")
                    .consumeWindowInsets(WindowInsets.safeDrawing)) {
                    SnakeMathTheme { HomeScreen(HomeUiState(120, 340, coins = 240), {}, {}, {}, {}) }
                }
            }
        }
        rule.waitForIdle()
        keep("home")
    }
}
