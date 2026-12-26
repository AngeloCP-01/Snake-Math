package com.acp.snakemath.feature.classic

import androidx.activity.compose.setContent
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.navigation.compose.ComposeNavigator
import androidx.navigation.testing.TestNavHostController
import com.acp.snakemath.app.MainActivity
import com.acp.snakemath.app.navigation.SnakeMathNavHost
import com.acp.snakemath.core.model.BestScores
import com.acp.snakemath.core.model.ClassicConfig
import com.acp.snakemath.core.model.Direction
import com.acp.snakemath.core.model.GameMode
import com.acp.snakemath.core.ui.theme.SnakeMathTheme
import com.acp.snakemath.data.preferences.BestScoreStore
import com.acp.snakemath.data.preferences.createPreferencesStore
import com.acp.snakemath.data.repository.BestScoresState
import com.acp.snakemath.data.repository.PreferencesBestScoreRepository
import com.acp.snakemath.feature.game.ClassicGameRoute
import com.acp.snakemath.feature.game.GamePhase
import com.acp.snakemath.feature.game.GameViewModel
import com.acp.snakemath.testutil.FakeBestScoreRepository
import java.io.File
import java.util.UUID
import kotlinx.coroutines.*
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import com.acp.snakemath.testutil.FakeCoinRepository

class ClassicBestScoreTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    /** Closing the storage scope and reopening the file stands in for the app being killed. */
    @Test fun scoreIsOnDiskWhileTheRoundIsStillRunning() {
        val file = File(rule.activity.cacheDir, "${UUID.randomUUID()}.preferences_pb")
        val storage = Job()
        val scope = CoroutineScope(Dispatchers.IO + storage)
        val store = BestScoreStore(createPreferencesStore(scope) { file })
        val repository = PreferencesBestScoreRepository(store, scope)
        val reopened = Job()
        try {
            var now = 0L
            var selection = 0
            lateinit var owner: GameViewModel
            rule.mainClock.autoAdvance = false
            rule.runOnUiThread {
                owner = GameViewModel(ClassicConfig.phone(), { now }, { if (selection++ == 0) 125 else 0 },
                    enableCrickets = false, chooseCricket = { 0 }, chooseHop = { 0 },
                    bestScores = repository)
                rule.activity.viewModelStore.put("best-score-game", owner)
                rule.activity.setContent { SnakeMathTheme { ClassicGameRoute(owner, {}, { true }) } }
            }
            rule.mainClock.advanceTimeByFrame()
            rule.waitForIdle()
            rule.runOnUiThread {
                owner.turn(Direction.RIGHT, owner.uiState.value.sessionId)
                now = 240
            }
            rule.waitUntil(10_000) { owner.uiState.value.classic.score == 10 }
            assertEquals(GamePhase.RUNNING, owner.uiState.value.phase)
            runBlocking {
                withTimeout(10_000) { while (store.read().classic != 10) delay(20) }
                storage.cancelAndJoin()
                val again = BestScoreStore(createPreferencesStore(CoroutineScope(Dispatchers.IO + reopened)) { file })
                assertEquals(10, again.read().classic)
            }
            rule.runOnUiThread { owner.pause(owner.uiState.value.sessionId) }
        } finally {
            runBlocking {
                storage.cancelAndJoin()
                reopened.cancelAndJoin()
            }
            file.delete()
        }
    }

    @Test fun homeShowsTheNewBestAfterLeaving() {
        val scores = FakeBestScoreRepository(BestScoresState.Ready(BestScores(classic = 20)))
        rule.runOnUiThread {
            rule.activity.setContent {
                val context = LocalContext.current
                val controller = remember { TestNavHostController(context).apply {
                    navigatorProvider.addNavigator(ComposeNavigator())
                } }
                SnakeMathTheme { SnakeMathNavHost(controller, coins = FakeCoinRepository(), bestScores = scores) }
            }
        }
        rule.onNodeWithTag("mode_card_classic").performClick()
        rule.onNodeWithContentDescription("Best, 20").assertIsDisplayed()
        rule.runOnIdle { scores.submit(GameMode.CLASSIC, 30) }
        rule.onNodeWithContentDescription("Best, 30").assertIsDisplayed()
        rule.onNodeWithContentDescription("Pause").performClick()
        rule.onNodeWithText("HOME").performClick()
        rule.onNodeWithContentDescription("Play Classic Apple, Classic best, 30").assertIsDisplayed()
    }
}
