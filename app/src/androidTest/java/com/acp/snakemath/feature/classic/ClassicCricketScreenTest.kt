package com.acp.snakemath.feature.classic

import android.content.Intent
import android.graphics.Bitmap
import androidx.activity.compose.setContent
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.swipeUp
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.compose.ComposeNavigator
import androidx.navigation.testing.TestNavHostController
import androidx.test.platform.app.InstrumentationRegistry
import com.acp.snakemath.app.MainActivity
import com.acp.snakemath.app.navigation.SnakeMathNavHost
import com.acp.snakemath.core.model.ClassicConfig
import com.acp.snakemath.core.model.Direction
import com.acp.snakemath.core.model.GridPoint
import com.acp.snakemath.core.ui.drawing.RENDERER_RUN_EXTRA
import com.acp.snakemath.core.ui.drawing.WithClassicRendererExperiment
import com.acp.snakemath.core.ui.theme.SnakeMathTheme
import com.acp.snakemath.feature.game.ClassicGameRoute
import com.acp.snakemath.feature.game.GamePhase
import com.acp.snakemath.feature.game.GameViewModel
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ClassicCricketScreenTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private lateinit var owner: GameViewModel
    private var now = 0L
    private val saveStills = InstrumentationRegistry.getArguments().getString("t023Stills") == "true"

    @Test fun normalNavigationStartsWithAnEnabledEmptyGroup() {
        val state = navigateToClassic().uiState.value
        assertTrue(checkNotNull(state.classic.cricketGroup).crickets.isEmpty())
        rule.onNodeWithText("SWIPE TO MOVE").assertIsDisplayed()
    }

    @Test fun explicitReferenceExperimentUsesTheLegacyOwner() {
        val selection = Intent().putExtra(RENDERER_RUN_EXTRA, "cricket-legacy")
        assertNull(navigateToClassic(selection).uiState.value.classic.cricketGroup)
    }

    @Test fun pairSupportsPauseCatchGrowthResultsAndRetry() {
        val defaultConfig = if (rule.activity.resources.configuration.smallestScreenWidthDp >= 600) {
            ClassicConfig.tablet()
        } else ClassicConfig.phone()
        val board = defaultConfig.board
        val config = ClassicConfig(
            board, listOf(GridPoint(2, 2), GridPoint(1, 2), GridPoint(0, 2)), Direction.RIGHT,
        )
        // After the first move the free-cell index of (4,2) is 2 * columns.
        val draws = listOf(0, 80, 2 * board.columns, 0).iterator()
        rule.mainClock.autoAdvance = false
        rule.runOnUiThread {
            owner = GameViewModel(
                config, { now }, { 0 },
                enableCrickets = true,
                chooseCricket = { draws.next() },
                chooseHop = { 0 },
                nextGrassSeed = { 23L },
            )
            rule.activity.viewModelStore.put("cricket-game", owner)
            rule.activity.setContent { SnakeMathTheme { ClassicGameRoute(owner, {}, { true }) } }
        }
        settle()
        val zeroCricketPixels = cricketPixels("zero")
        rule.onNodeWithTag("classic_board").performTouchInput { swipeRight() }
        atMove(15_120L, 3)
        val spawned = owner.uiState.value
        val crickets = checkNotNull(spawned.classic.cricketGroup).crickets
        val twoCricketPixels = cricketPixels("two")
        assertEquals(listOf(GridPoint(4, 2), GridPoint(1, 0)), crickets.map { it.source })
        assertEquals(listOf(0, 2), crickets.map { it.hopStep })

        rule.runOnUiThread { now = 15_240L }
        settle()
        rule.onNodeWithContentDescription("Pause").performClick()
        settle()
        val paused = owner.uiState.value
        assertEquals(.5f, paused.interval.fractionAt(15_240L), 0f)
        assertSame(spawned.classic, paused.classic)
        val pauseImage = rule.onRoot().captureToImage().asAndroidBitmap()
        saveStill("paused", pauseImage)
        rule.runOnUiThread { now = 50_000L }
        settle()
        assertTrue(pauseImage.sameAs(rule.onRoot().captureToImage().asAndroidBitmap()))
        rule.onNodeWithText("RESUME").performClick()
        settle()

        rule.onNodeWithTag("classic_board").performTouchInput { swipeDown() }
        atMove(50_120L, 4)
        val caught = owner.uiState.value
        rule.onNodeWithText("2").assertIsDisplayed()
        val oneCricketPixels = cricketPixels("one")
        assertTrue("The board should draw both extra gold sprites, then one",
            zeroCricketPixels < oneCricketPixels && oneCricketPixels < twoCricketPixels)
        assertEquals(4, caught.classic.snake.size)
        assertEquals(1, caught.classic.pendingGrowth)
        assertEquals(listOf(crickets[1].id), checkNotNull(caught.classic.cricketGroup).crickets.map { it.id })
        assertEquals(spawned.classic.apple, caught.classic.apple)
        assertEquals(spawned.history.tailOrdinal, caught.history.tailOrdinal)

        rule.onNodeWithTag("classic_board").performTouchInput { swipeLeft() }
        atMove(50_360L, 5)
        val grown = owner.uiState.value
        assertEquals(2, grown.classic.score)
        assertEquals(5, grown.classic.snake.size)
        assertEquals(0, grown.classic.pendingGrowth)
        assertEquals(caught.history.tailOrdinal, grown.history.tailOrdinal)
        if (saveStills) {
            rule.runOnUiThread { now = 50_540L }
            settle()
            saveStill("top-edge-hop", rule.onNodeWithTag("classic_board").captureToImage().asAndroidBitmap())
        }

        rule.onNodeWithTag("classic_board").performTouchInput { swipeUp() }
        atMove(50_600L, 6)
        val lastValid = owner.uiState.value
        rule.runOnUiThread { now = 50_840L }
        rule.waitUntil(10_000) { owner.uiState.value.phase == GamePhase.GAME_OVER }
        settle()
        assertSame(lastValid.history, owner.uiState.value.history)
        val resultsPane = SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, "GAME OVER")
        rule.onNode(hasText("2") and hasAnyAncestor(resultsPane)).assertIsDisplayed()
        if (saveStills) saveStill("results", rule.onRoot().captureToImage().asAndroidBitmap())

        rule.onNodeWithText("TRY AGAIN").performClick()
        settle()
        val ready = owner.uiState.value
        assertEquals(config.initialSnake, ready.classic.snake)
        assertEquals(0, ready.classic.score)
        assertEquals(0, ready.classic.pendingGrowth)
        val readyGroup = checkNotNull(ready.classic.cricketGroup)
        assertTrue(readyGroup.crickets.isEmpty())
        assertEquals(15_000L, readyGroup.nextCheckMillis)
        assertNull(ready.interval.startedAtMillis)
        rule.onNodeWithText("SWIPE TO MOVE").assertIsDisplayed()
    }

    private fun navigateToClassic(selection: Intent = Intent()): GameViewModel {
        lateinit var controller: TestNavHostController
        rule.activity.setContent {
            val context = LocalContext.current
            controller = remember {
                TestNavHostController(context).apply { navigatorProvider.addNavigator(ComposeNavigator()) }
            }
            WithClassicRendererExperiment(selection) { SnakeMathTheme { SnakeMathNavHost(controller) } }
        }
        rule.onNodeWithText("PLAY").performClick()
        rule.onNodeWithText("CLASSIC").performClick()
        rule.onNodeWithText("SWIPE TO MOVE").assertIsDisplayed()
        return rule.runOnIdle {
            ViewModelProvider(checkNotNull(controller.currentBackStackEntry))[GameViewModel::class.java]
        }
    }

    private fun atMove(time: Long, ordinal: Long) {
        rule.runOnUiThread { now = time }
        rule.waitUntil(10_000) { owner.uiState.value.history.headOrdinal == ordinal }
        settle()
    }

    private fun cricketPixels(still: String): Int {
        val board = rule.onNodeWithTag("classic_board").captureToImage().asAndroidBitmap()
        saveStill(still, board)
        val pixels = IntArray(board.width * board.height)
        board.getPixels(pixels, 0, board.width, 0, 0, board.width, board.height)
        return pixels.count { it == 0xffe3bd59.toInt() }
    }

    private fun saveStill(name: String, bitmap: Bitmap) {
        if (!saveStills) return
        val directory = File(rule.activity.filesDir, "t023").apply { mkdirs() }
        File(directory, "$name.png").outputStream().use { output ->
            check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output))
        }
    }

    private fun settle() {
        rule.mainClock.advanceTimeBy(32)
        rule.waitForIdle()
    }
}
