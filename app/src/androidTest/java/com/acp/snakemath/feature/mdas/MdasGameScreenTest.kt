package com.acp.snakemath.feature.mdas

import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.acp.snakemath.app.MainActivity
import com.acp.snakemath.core.game.MdasEngine
import com.acp.snakemath.core.model.*
import com.acp.snakemath.core.ui.drawing.*
import com.acp.snakemath.core.ui.theme.SnakeMathTheme
import com.acp.snakemath.feature.game.GamePhase
import com.acp.snakemath.feature.game.GameUiState
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import java.io.File

class MdasGameScreenTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private val actions = mutableListOf<String>()
    private val turns = mutableListOf<Direction>()

    private fun show(state: GameUiState, probe: ShadingParityProbe? = null) {
        rule.activity.setContent {
            CompositionLocalProvider(LocalShadingParityProbe provides probe) {
                SnakeMathTheme { Screen(state) }
            }
        }
        rule.waitForIdle()
    }

    @androidx.compose.runtime.Composable
    private fun Screen(state: GameUiState) {
        MdasGameScreen(state, { 0f }, { turns += it }, { actions += "pause" }, { actions += "resume" },
            { actions += "restart" }, { actions += "home" })
    }

    private val eightPlusFive = MathExpression(listOf(8, 5), listOf(MathOperator.ADD))

    private fun answered(expression: MathExpression, chosen: Int) =
        AnsweredQuestion(1, questionFor(expression), chosen)

    private fun polite() = SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)

    private fun drawnApples(probe: ShadingParityProbe, state: GameUiState): List<RenderApple> {
        rule.waitUntil(10_000) { probe.draws.lastOrNull()?.pose?.history === state.history }
        return probe.draws.last().apples
    }

    private val fruitNames = listOf("orange", "guava", "apple")

    @Test fun fruitsMatchTheChoices() {
        for (options in listOf(listOf(16, 11, 13), listOf(144, 9, 100))) {
            val state = mdasFixture().asking(MathQuestion(MIXED, options[1], options))
            val probe = ShadingParityProbe()
            show(state, probe)
            val lefts = Fruit.entries.zip(options).map { (fruit, value) ->
                val number = rule.onNodeWithContentDescription("${fruitNames[fruit.ordinal]}, $value")
                    .assertTextEquals("$value").getUnclippedBoundsInRoot()
                val icon = rule.onNodeWithTag("fruit_${fruit.name}").getUnclippedBoundsInRoot()
                assertTrue("$fruit stands left of $value: $icon $number",
                    icon.right <= number.left && icon.bottom > number.top && icon.top < number.bottom)
                icon.left
            }
            assertEquals("Orange, guava and apple read left to right", lefts.sorted(), lefts)
            val apples = drawnApples(probe, state)
            assertEquals(3, apples.size)
            for (answer in state.mdas.answers) {
                assertEquals("${answer.value}", Fruit.entries[options.indexOf(answer.value)],
                    apples.single { it.cell == answer.cell }.fruit)
            }
        }
        // A one-life round ends on the guava, so the other two stay on the board as the same fruits.
        val asked = mdasFixture(GamePhase.RUNNING, lives = 1)
            .asking(MathQuestion(MIXED, 16, listOf(16, 11, 13)))
        val ahead = asked.mdas.config.board.neighbor(asked.mdas.snake.first(), asked.mdas.direction)
        val round = asked.mdas.copy(answers = asked.mdas.answers.map {
            if (it.value == 11) it.copy(cell = ahead) else it
        })
        val state = asked.copy(round = MdasEngine.tick(round, { 0 }, { 0 }), phase = GamePhase.GAME_OVER,
            history = RenderHistoryReducer.commit(asked.history, round.plannedMove!!))
        // In one composition, so that apples remembered from before the last answer would show.
        val probe = ShadingParityProbe()
        val before = asked.copy(round = round)
        val shown = mutableStateOf(before)
        rule.activity.setContent {
            CompositionLocalProvider(LocalShadingParityProbe provides probe) { SnakeMathTheme { Screen(shown.value) } }
        }
        rule.waitForIdle()
        assertEquals(Fruit.entries.toList(), drawnApples(probe, before).map { it.fruit })
        rule.runOnIdle { shown.value = state }
        assertEquals(listOf(Fruit.ORANGE, Fruit.APPLE), drawnApples(probe, state).map { it.fruit })
    }

    /** The card draws each fruit itself, so check that the icon beside a number is that fruit. */
    @Test fun cardIconsShowTheirFruit() {
        show(mdasFixture())
        fun colour(fruit: Fruit, down: Float): Color {
            val pixels = rule.onNodeWithTag("fruit_${fruit.name}").captureToImage().toPixelMap()
            return pixels[pixels.width / 2, (pixels.height * down).toInt()]
        }
        val orange = colour(Fruit.ORANGE, .5f)
        assertTrue("Orange: $orange", orange.red > .85f && orange.green in .4f..0.7f && orange.blue < .25f)
        val guava = colour(Fruit.GUAVA, .62f)
        assertTrue("Guava: $guava", guava.red > .85f && guava.green > .6f && guava.blue > .6f)
        val apple = colour(Fruit.APPLE, .5f)
        assertTrue("Apple: $apple", apple.red > .75f && apple.green < .35f)
    }

    @Test fun readyShowsEverything() {
        show(mdasFixture())
        for (text in listOf("5 + 3 × 2 = ?", "16", "11", "13", "FIND THE ANSWER", "MATH FRUITS",
            "SWIPE TO MOVE")) rule.onNodeWithText(text).assertIsDisplayed()
        for (description in listOf("Pause", "5 of 5 lives left", "Best, unavailable"))
            rule.onNodeWithContentDescription(description).assertIsDisplayed()
        rule.onNodeWithText("CLASSIC APPLE").assertDoesNotExist()
        rule.onNodeWithContentDescription("Pause").performClick()
        rule.runOnIdle { assertEquals(listOf("pause"), actions) }
    }

    @Test fun questionAndAnswersAreSpoken() {
        show(mdasFixture())
        rule.onNodeWithContentDescription("Question 1. What is 5 plus 3 times 2?").assert(polite())
        for (choice in listOf("orange, 16", "guava, 11", "apple, 13")) rule.onNodeWithContentDescription(choice).assertExists()
        rule.onNodeWithContentDescription("Snake game board. Answer fruits: orange, guava and apple").assertExists()
        show(mdasFixture(expression = MathExpression(listOf(9, 4), listOf(MathOperator.SUBTRACT))))
        rule.onNodeWithContentDescription("Question 1. What is 9 minus 4?").assertExists()
        rule.onNodeWithText("9 − 4 = ?").assertExists()
        show(mdasFixture(expression = MathExpression(listOf(81, 9), listOf(MathOperator.DIVIDE))))
        rule.onNodeWithContentDescription("Question 1. What is 81 divided by 9?").assertExists()
        rule.onNodeWithText("81 ÷ 9 = ?").assertExists()
    }

    @Test fun correctFeedbackShowsTheSolvedQuestion() {
        show(mdasFixture(GamePhase.RUNNING, score = 10, answered = answered(eightPlusFive, 13)))
        rule.onNodeWithText("Correct! 8 + 5 = 13").assertIsDisplayed().assert(polite())
            .assertContentDescriptionEquals("Correct. 8 plus 5 equals 13")
        rule.onNodeWithText("5 + 3 × 2 = ?").assertIsDisplayed()
    }

    @Test fun wrongFeedbackShowsTheRightAnswer() {
        for ((lives, spoken) in listOf(1 to "1 life left", 3 to "3 lives left")) {
            show(mdasFixture(GamePhase.RUNNING, lives = lives, answered = answered(MIXED, 16)))
            rule.onNodeWithText("Not quite. 5 + 3 × 2 = 11").assertIsDisplayed().assert(polite())
                .assertContentDescriptionEquals("Not quite. 5 plus 3 times 2 equals 11. $spoken")
            rule.onNodeWithContentDescription("$lives of 5 lives left").assertIsDisplayed()
        }
        rule.onNodeWithContentDescription("Pause").assertExists()
        rule.onNodeWithText("GAME OVER").assertDoesNotExist()
        rule.onNodeWithText("PAUSED").assertDoesNotExist()
    }

    @Test fun feedbackStaysWhilePausedAndClearsOnRestart() {
        val message = "Not quite. 5 + 3 × 2 = 11"
        val wrong = answered(MIXED, 16)
        for (phase in listOf(GamePhase.RUNNING, GamePhase.PAUSED, GamePhase.RUNNING)) {
            show(mdasFixture(phase, lives = 4, answered = wrong))
            // Behind the pause card the screen is kept out of TalkBack, but it is still drawn.
            rule.onNodeWithText(message, useUnmergedTree = true).assertExists()
        }
        show(mdasFixture())
        rule.onNodeWithTag("mdas_message").assertTextEquals("SWIPE TO MOVE")
        show(mdasFixture(GamePhase.RUNNING))
        rule.onNodeWithTag("mdas_message").assertTextEquals("")
        rule.onNodeWithText("SWIPE TO MOVE").assertDoesNotExist()
    }

    @Test fun pauseHidesTheBoardFromTalkBack() {
        show(mdasFixture(GamePhase.PAUSED))
        rule.onNodeWithText("PAUSED").assertIsDisplayed()
        rule.onNodeWithText("RESUME").performClick()
        rule.onNodeWithText("RESTART").performClick()
        rule.onNodeWithText("HOME").performClick()
        for (description in listOf("Question 1. What is 5 plus 3 times 2?",
            "Snake game board. Answer fruits: orange, guava and apple", "Pause"))
            rule.onNodeWithContentDescription(description).assertDoesNotExist()
        rule.onNodeWithText("5 + 3 × 2 = ?").assertDoesNotExist()
        rule.onNodeWithTag("mdas_board").assertDoesNotExist()
        rule.runOnIdle { assertEquals(listOf("resume", "restart", "home"), actions) }
    }

    @Test fun resultsExplainTheLastMistake() {
        show(mdasFixture(GamePhase.GAME_OVER, score = 30, best = 120))
        for (text in listOf("GAME OVER", "MATH FRUITS · HARD", "30", "5 + 3 × 2 = 11"))
            rule.onNodeWithText(text).assertIsDisplayed()
        // 16 was the orange and 11, the answer, the guava.
        for (fruit in listOf("You ate, orange, 16", "Right answer, guava, 11"))
            rule.onNodeWithContentDescription(fruit).assertIsDisplayed()
        rule.onNodeWithContentDescription("Best score, 120").assertIsDisplayed()
        rule.onNodeWithText("5 + 3 × 2 = 11")
            .assertContentDescriptionEquals("5 plus 3 times 2 equals 11")
        rule.onNodeWithText("TRY AGAIN").performClick()
        rule.onNodeWithText("HOME").performClick()
        rule.runOnIdle { assertEquals(listOf("restart", "home"), actions) }
    }

    @Test fun boardUsesTheFastRenderer() {
        assumeTrue(Build.VERSION.SDK_INT >= 29)
        var drawn: ClassicMeshWork? = null
        val state = mdasFixture(GamePhase.RUNNING)
        for (reference in listOf(false, true)) {
            drawn = null
            rule.activity.setContent {
                key(reference) {
                    val intent = remember {
                        Intent().putExtra(MESH_WORK_EXTRA, true).apply {
                            if (reference) putExtra(RENDERER_MODE_EXTRA, "reference")
                                .putExtra(RENDERER_RUN_EXTRA, "T027-screen")
                        }
                    }
                    WithClassicRendererExperiment(intent) {
                        CompositionLocalProvider(LocalClassicMeshObserver provides { drawn = it }) {
                            SnakeMathTheme { Screen(state) }
                        }
                    }
                }
            }
            rule.waitUntil(10_000) { drawn != null }
            rule.runOnIdle {
                val work = drawn!!
                if (reference) assertEquals("reference", work.effectiveMode) else {
                    assertEquals("canvas_mesh", work.effectiveMode)
                    assertTrue(work.bases > 0)
                    assertEquals(work.shadows + work.bases, work.culled)
                }
            }
        }
    }

    /** Opt-in (t027Stills=true): the screen as it looks, for comparison with the mockup. */
    @Test fun saveScreenStills() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("t027Stills") == "true")
        val folder = File(rule.activity.filesDir, "t027/stills").apply { mkdirs() }
        /** A null size fills the device screen at its own density. */
        fun still(name: String, state: GameUiState, size: Pair<Int, Int>? = null, density: Float = 3.5f,
            text: Float = 1f) {
            rule.activity.setContent {
                key(name) {
                    if (size == null) SnakeMathTheme { Screen(state) }
                    else CompositionLocalProvider(LocalDensity provides Density(density, text)) {
                        Box(Modifier.requiredSize(size.first.dp, size.second.dp).testTag("viewport")
                            .consumeWindowInsets(WindowInsets.safeDrawing)) {
                            SnakeMathTheme { Screen(state) }
                        }
                    }
                }
            }
            rule.waitForIdle()
            val node = if (size == null) rule.onRoot() else rule.onNodeWithTag("viewport")
            File(folder, "$name.png").outputStream().use {
                assertTrue(node.captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it))
            }
        }
        val wrong = answered(MIXED, 16)
        still("screen-ready", mdasFixture(best = 120))
        still("screen-wrong", mdasFixture(GamePhase.RUNNING, score = 30, lives = 4, answered = wrong, best = 120))
        still("screen-results", mdasFixture(GamePhase.GAME_OVER, score = 30, best = 120))
        val widest = MathExpression(listOf(19, 81, 9), listOf(MathOperator.ADD, MathOperator.DIVIDE))
        still("screen-360x568", mdasFixture(GamePhase.RUNNING, score = 1890, lives = 3, best = 3170,
            answered = answered(widest, 33)).asking(MathQuestion(widest, 144, listOf(144, 132, 120))), 360 to 568)
        still("screen-360x728-text2", mdasFixture(GamePhase.RUNNING, score = 30, lives = 4, answered = wrong,
            best = 120), 360 to 728, text = 2f)
        still("screen-tablet", mdasFixture(GamePhase.RUNNING, tablet = true, score = 30, lives = 4,
            answered = wrong, best = 120), 1024 to 704, density = 1.4f)
    }

    @Test fun swipesTurnAndNothingElseDoes() {
        show(mdasFixture(GamePhase.RUNNING))
        // Pause is the only thing to press: there are no arrow buttons.
        rule.onAllNodes(hasClickAction()).assertCountEquals(1)
        val step = 24f * rule.activity.resources.displayMetrics.density
        rule.onNodeWithTag("mdas_board").performTouchInput {
            down(center); moveBy(Offset(0f, -step)); up()
        }
        rule.runOnIdle { assertEquals(listOf(Direction.UP), turns) }
        show(mdasFixture(GamePhase.PAUSED))
        rule.onRoot().performTouchInput { swipeUp() }
        rule.runOnIdle { assertEquals(listOf(Direction.UP), turns) }
    }
}
