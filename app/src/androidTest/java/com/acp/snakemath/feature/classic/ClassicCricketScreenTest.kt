package com.acp.snakemath.feature.classic

import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import androidx.activity.compose.setContent
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.compose.ComposeNavigator
import androidx.navigation.testing.TestNavHostController
import androidx.test.platform.app.InstrumentationRegistry
import com.acp.snakemath.app.MainActivity
import com.acp.snakemath.app.navigation.SnakeMathNavHost
import com.acp.snakemath.core.model.ClassicConfig
import com.acp.snakemath.core.model.Direction
import com.acp.snakemath.core.model.GridPoint
import com.acp.snakemath.core.ui.drawing.ClassicCritter
import com.acp.snakemath.core.ui.drawing.ClassicMeshWork
import com.acp.snakemath.core.ui.drawing.ClassicRendererIdentityKey
import com.acp.snakemath.core.ui.drawing.CritterAtlas
import com.acp.snakemath.core.ui.drawing.LocalClassicMeshObserver
import com.acp.snakemath.core.ui.drawing.MESH_WORK_EXTRA
import com.acp.snakemath.core.ui.drawing.RENDERER_RUN_EXTRA
import com.acp.snakemath.core.ui.drawing.WithClassicRendererExperiment
import com.acp.snakemath.core.ui.theme.SnakeMathTheme
import com.acp.snakemath.feature.game.ClassicGameRoute
import com.acp.snakemath.feature.game.GamePhase
import com.acp.snakemath.feature.game.GameViewModel
import com.acp.snakemath.testutil.FakeBestScoreRepository
import com.acp.snakemath.testutil.captureWindow
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import com.acp.snakemath.testutil.FakeCoinRepository

class ClassicCricketScreenTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private lateinit var owner: GameViewModel
    private var now = 0L
    private var saveStills = InstrumentationRegistry.getArguments().getString("t023Stills") == "true"

    @Test fun normalNavigationStartsWithAnEnabledEmptyGroup() {
        val state = navigateToClassic().uiState.value
        assertTrue(checkNotNull(state.classic.cricketGroup).crickets.isEmpty())
        rule.onNodeWithText("SWIPE TO MOVE").assertIsDisplayed()
    }

    @Test fun explicitReferenceExperimentUsesTheLegacyOwner() {
        val selection = Intent().putExtra(RENDERER_RUN_EXTRA, "cricket-legacy")
        assertNull(navigateToClassic(selection).uiState.value.classic.cricketGroup)
    }

    @Test fun ordinaryLaunchKeepsTheMeshAndGrassThroughBackgroundResumeAndRestart() {
        assumeTrue(Build.VERSION.SDK_INT >= 29)
        var drawn: ClassicMeshWork? = null
        // The work flag only counts what is drawn; without a run ID this is an ordinary launch.
        val game = navigateToClassic(Intent().putExtra(MESH_WORK_EXTRA, true)) { drawn = it }
        fun assertMeshWithGrass() {
            rule.onNodeWithTag("classic_board").assert(SemanticsMatcher.expectValue(
                ClassicRendererIdentityKey, "run=- mode=canvas_mesh"))
            val work = rule.runOnIdle { checkNotNull(drawn) { "No mesh frame was drawn" } }
            assertEquals("canvas_mesh", work.effectiveMode)
            assertTrue(work.bases > 0)
            assertEquals("Ordinary play must submit culled outlines", work.shadows + work.bases, work.culled)
            assertNotNull(game.uiState.value.classic.cricketGroup)
        }
        // Forget earlier frames, so that each check sees one drawn after the change.
        fun forget() = rule.runOnIdle { drawn = null }

        assertMeshWithGrass()
        rule.mainClock.autoAdvance = false
        forget()
        rule.onNodeWithTag("classic_board").performTouchInput { swipeDown() }
        settle()
        assertEquals(GamePhase.RUNNING, game.uiState.value.phase)
        assertMeshWithGrass()

        rule.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        rule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        settle()
        rule.onNodeWithText("PAUSED").assertIsDisplayed()
        forget()
        rule.onNodeWithText("RESUME").performClick()
        settle()
        assertEquals(GamePhase.RUNNING, game.uiState.value.phase)
        assertMeshWithGrass()

        val session = game.uiState.value.sessionId
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        settle()
        forget()
        rule.onNodeWithText("RESTART").performClick()
        settle()
        rule.onNodeWithText("SWIPE TO MOVE").assertIsDisplayed()
        assertTrue(game.uiState.value.sessionId != session)
        assertMeshWithGrass()
    }

    @Test fun pairSupportsPauseCatchGrowthResultsAndRetry() = pairFlow(ordinary = false)

    @Test fun ordinaryLaunchWithTheMeshSupportsTheSameCricketFlow() {
        assumeTrue(Build.VERSION.SDK_INT >= 29)
        saveStills = false // The T-023 stills belong to the flow above.
        pairFlow(ordinary = true)
    }

    private fun pairFlow(ordinary: Boolean) {
        CritterAtlas.prepare(ClassicCritter.CRICKET)
        var drawn: ClassicMeshWork? = null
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
            )
            rule.activity.viewModelStore.put("cricket-game", owner)
            rule.activity.setContent {
                val game = @Composable { SnakeMathTheme { ClassicGameRoute(owner, {}, { true }) } }
                if (ordinary) {
                    WithClassicRendererExperiment(Intent().putExtra(MESH_WORK_EXTRA, true)) {
                        CompositionLocalProvider(LocalClassicMeshObserver provides { drawn = it }, content = game)
                    }
                } else game()
            }
        }
        settle()
        val zeroCricketPixels = cricketPixels("zero")
        rule.onNodeWithTag("classic_board").performTouchInput { swipeRight() }
        atMove(15_120L, 3)
        val spawned = owner.uiState.value
        val crickets = checkNotNull(spawned.classic.cricketGroup).crickets
        val twoCricketPixels = cricketPixels("two")
        if (ordinary) assertEquals("canvas_mesh", rule.runOnIdle { checkNotNull(drawn).effectiveMode })
        assertEquals(listOf(GridPoint(4, 2), GridPoint(1, 0)), crickets.map { it.source })
        assertEquals(listOf(0, 2), crickets.map { it.hopStep })

        rule.runOnUiThread { now = 15_240L }
        settle()
        rule.onNodeWithContentDescription("Pause").performClick()
        settle()
        val paused = owner.uiState.value
        assertEquals(.5f, paused.interval.fractionAt(15_240L), 0f)
        assertSame(spawned.classic, paused.classic)
        // The card's picture is made off the main thread: the frozen screen is the one that shows it.
        rule.waitUntil(20_000) {
            rule.mainClock.advanceTimeByFrame()
            rule.onAllNodesWithTag("pause_picture_leafy_grass", useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        rule.mainClock.advanceTimeBy(32)
        val pauseImage = rule.captureWindow(rule.onRoot())
        saveStill("paused", pauseImage)
        rule.runOnUiThread { now = 50_000L }
        settle()
        assertTrue(pauseImage.sameAs(rule.captureWindow(rule.onRoot())))
        rule.onNodeWithText("RESUME").performClick()
        settle()

        rule.onNodeWithTag("classic_board").performTouchInput { swipeDown() }
        atMove(50_120L, 4)
        val caught = owner.uiState.value
        rule.onNodeWithText("20").assertIsDisplayed()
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
        assertEquals(20, grown.classic.score)
        assertEquals(5, grown.classic.snake.size)
        assertEquals(0, grown.classic.pendingGrowth)
        assertEquals(caught.history.tailOrdinal, grown.history.tailOrdinal)
        if (saveStills) {
            rule.runOnUiThread { now = 50_540L }
            settle()
            saveStill("top-edge-hop", rule.captureWindow(rule.onNodeWithTag("classic_board")))
        }

        rule.onNodeWithTag("classic_board").performTouchInput { swipeUp() }
        atMove(50_600L, 6)
        val lastValid = owner.uiState.value
        rule.runOnUiThread { now = 50_840L }
        rule.waitUntil(10_000) { owner.uiState.value.phase == GamePhase.GAME_OVER }
        settle()
        assertSame(lastValid.history, owner.uiState.value.history)
        val resultsPane = SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, "GAME OVER")
        rule.onNode(hasText("20") and hasAnyAncestor(resultsPane)).assertIsDisplayed()
        if (saveStills) saveStill("results", rule.captureWindow(rule.onRoot()))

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

    private fun navigateToClassic(selection: Intent = Intent(),
        observer: ((ClassicMeshWork) -> Unit)? = null): GameViewModel {
        lateinit var controller: TestNavHostController
        rule.runOnUiThread {
            rule.activity.setContent {
                val context = LocalContext.current
                controller = remember {
                    TestNavHostController(context).apply { navigatorProvider.addNavigator(ComposeNavigator()) }
                }
                WithClassicRendererExperiment(selection) {
                    CompositionLocalProvider(LocalClassicMeshObserver provides observer) {
                        SnakeMathTheme { SnakeMathNavHost(controller, coins = FakeCoinRepository(), bestScores = FakeBestScoreRepository()) }
                    }
                }
            }
        }
        rule.onNodeWithTag("mode_card_classic").performClick()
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
        val board = rule.captureWindow(rule.onNodeWithTag("classic_board"))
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
