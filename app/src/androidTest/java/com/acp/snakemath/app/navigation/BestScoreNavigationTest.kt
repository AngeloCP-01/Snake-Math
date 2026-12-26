package com.acp.snakemath.app.navigation

import androidx.activity.compose.setContent
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.navigation.compose.ComposeNavigator
import androidx.navigation.testing.TestNavHostController
import com.acp.snakemath.MainApplication
import com.acp.snakemath.app.MainActivity
import com.acp.snakemath.core.model.BestScores
import com.acp.snakemath.core.ui.theme.SnakeMathTheme
import com.acp.snakemath.data.repository.BestScoreRepository
import com.acp.snakemath.data.repository.BestScoresState
import com.acp.snakemath.data.repository.scoresOrNull
import com.acp.snakemath.testutil.FakeBestScoreRepository
import org.junit.Assert.assertSame
import org.junit.Rule
import org.junit.Test
import com.acp.snakemath.testutil.FakeCoinRepository

class BestScoreNavigationTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private fun host(bestScores: BestScoreRepository) {
        rule.runOnUiThread {
            rule.activity.setContent {
                val context = LocalContext.current
                val controller = remember { TestNavHostController(context).apply {
                    navigatorProvider.addNavigator(ComposeNavigator())
                } }
                SnakeMathTheme { SnakeMathNavHost(controller, coins = FakeCoinRepository(), bestScores = bestScores) }
            }
        }
        rule.waitForIdle()
    }

    private fun assertScores(classic: Int, mdas: Int) {
        rule.onNodeWithContentDescription("Play Classic Apple, Classic best, $classic").assertIsDisplayed()
        rule.onNodeWithContentDescription("Play Math Fruits, Math best, $mdas").assertIsDisplayed()
    }

    @Test fun homeCardsShowSavedScores() {
        host(FakeBestScoreRepository(BestScoresState.Ready(BestScores(120, 340))))
        assertScores(120, 340)
        rule.onNodeWithTag("mode_card_classic").assertHasClickAction()
        rule.onNodeWithTag("mode_card_mdas").assertHasClickAction()
    }

    @Test fun homeUpdatesWhenScoresLoad() {
        val scores = FakeBestScoreRepository(BestScoresState.Loading)
        host(scores)
        rule.onNodeWithContentDescription("Play Classic Apple, Classic best, loading").assertExists()
        rule.runOnIdle { scores.state.value = BestScoresState.Ready(BestScores(120, 0)) }
        assertScores(120, 0)
    }

    /** Reads the application's real scores and writes nothing. */
    @Test fun recreationKeepsTheSameRepository() {
        val repository = (rule.activity.application as MainApplication).bestScores
        rule.waitUntil(10_000) { repository.state.value is BestScoresState.Ready }
        val classic = checkNotNull(repository.state.value.scoresOrNull()).classic
        rule.activityRule.scenario.recreate()
        assertSame(repository, (rule.activity.application as MainApplication).bestScores)
        rule.onNodeWithContentDescription("Play Classic Apple, Classic best, $classic").assertExists()
    }
}
