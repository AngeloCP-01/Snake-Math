package com.acp.snakemath.feature.results

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import android.util.Log
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import com.acp.snakemath.app.MainActivity
import com.acp.snakemath.core.model.*
import com.acp.snakemath.core.ui.drawing.Fruit
import com.acp.snakemath.core.ui.drawing.LocalStillBoardObserver
import com.acp.snakemath.core.ui.theme.SnakeMathTheme
import com.acp.snakemath.feature.classic.ClassicGameScreen
import com.acp.snakemath.feature.classic.classicFixture
import com.acp.snakemath.feature.game.GamePhase
import com.acp.snakemath.feature.game.GameUiState
import com.acp.snakemath.feature.home.assertFullyContained
import com.acp.snakemath.feature.home.assertTextFits
import com.acp.snakemath.feature.mdas.MIXED
import com.acp.snakemath.feature.mdas.MdasGameScreen
import com.acp.snakemath.feature.mdas.asking
import com.acp.snakemath.feature.mdas.mdasFixture
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import kotlin.math.abs

private const val BUMPED = "You bumped into your own body."
private val fruitNames = listOf("orange", "guava", "apple")

class ResultsOverlayTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private val shown = mutableStateOf<GameUiState?>(null)
    private var pictureDraws = 0

    /** A screen of [width] × [height] dp at one pixel per dp. */
    private fun host(width: Int = 390, height: Int = 780, scale: Float = 1f) {
        shown.value = null
        // On the main thread, as in the app. From the test's own thread it can meet a frame being drawn.
        rule.runOnUiThread {
            rule.activity.setContent {
                CompositionLocalProvider(LocalDensity provides Density(1f, scale),
                    LocalStillBoardObserver provides { pictureDraws++ }) {
                    Box(Modifier.requiredSize(width.dp, height.dp).testTag("viewport")
                        .consumeWindowInsets(WindowInsets.safeDrawing)) {
                        SnakeMathTheme {
                            shown.value?.let {
                                if (it.round is ClassicState) ClassicGameScreen(it, { 0f }, {}, {}, {}, {}, {})
                                else MdasGameScreen(it, { 0f }, {}, {}, {}, {}, {})
                            }
                        }
                    }
                }
            }
        }
    }

    private fun show(state: GameUiState) {
        rule.runOnIdle { shown.value = state }
        rule.waitForIdle()
    }

    private fun classic(score: Int, best: Int?, old: Int?, phase: GamePhase = GamePhase.GAME_OVER): GameUiState {
        val state = classicFixture(phase)
        return state.copy(round = state.classic.copy(score = score), best = best, previousBest = old)
    }

    /** A lost Hard round on [question], after eating the fruit worth [ate]. */
    private fun math(score: Int, best: Int?, old: Int?,
        question: MathQuestion = MathQuestion(MIXED, 11, listOf(11, 16, 13)), ate: Int = 16): GameUiState {
        val state = mdasFixture(GamePhase.GAME_OVER)
        // The two fruits left on the board are the ones that were not eaten.
        val left = question.options.filter { it != ate }.zip(state.mdas.answers) { value, apple ->
            AnswerApple(value, apple.cell)
        }
        return state.copy(round = state.mdas.copy(score = score, question = question, answers = left,
            lastAnswer = AnsweredQuestion(1, question, ate)), best = best, previousBest = old)
    }

    /** The same round with [coins] earned in it, out of [total] if that is known. */
    private fun GameUiState.paying(coins: Int, total: Int?): GameUiState = copy(coinTotal = total,
        round = when (val round = round) {
            is ClassicState -> round.copy(coins = coins)
            is MdasState -> round.copy(coins = coins)
        })

    private fun pane(title: String) = SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, title)
    private fun title(title: String) = rule.onNode(hasText(title) and hasAnyAncestor(pane(title)))
    private fun score(value: Int) = rule.onNode(hasText("SCORE") and hasText("$value"))
    private fun spoken(description: String) = rule.onNodeWithContentDescription(description)
    /** A text inside the card. The unmerged tree also has the cleared texts of the screen behind it. */
    private fun onCard(text: String) =
        rule.onNode(hasText(text) and hasAnyAncestor(hasTestTag("round_card")), useUnmergedTree = true)

    private fun placed(tag: String) =
        rule.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().any { it.layoutInfo.isPlaced }

    private fun cardScrollRange() = rule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))
        .fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange]

    private fun cardScroll() = cardScrollRange().maxValue()

    private fun bounds(node: SemanticsNodeInteraction) = node.getUnclippedBoundsInRoot()

    /** Each is below the one before it, or beside it on the right: the order TalkBack reads them. */
    private fun assertReadingOrder(vararg nodes: SemanticsNodeInteraction) {
        val boxes = nodes.map { bounds(it) }
        for ((first, second) in boxes.zipWithNext()) {
            val below = (second.top + second.bottom) / 2 > first.bottom
            val beside = second.left >= first.right - .5.dp
            assertTrue("$second must be read after $first", below || beside)
        }
    }

    private fun assertNoPraise() {
        for (text in listOf("NEW BEST!", "OLD BEST", "Your first best score!"))
            rule.onNodeWithText(text).assertDoesNotExist()
        rule.onNodeWithText("You beat your best", substring = true).assertDoesNotExist()
        assertFalse("No trophy", placed("result_trophy"))
    }

    private fun cardEdge(): Color {
        val pixels = rule.onNodeWithTag("round_card").captureToImage().toPixelMap()
        return pixels[pixels.width / 2, 1]
    }

    private fun assertGold(expected: Boolean) {
        val edge = cardEdge()
        val gold = edge.red > .85f && edge.green > .75f && edge.blue < .4f
        assertEquals("Card edge $edge", expected, gold)
    }

    @Test fun classicLossShowsTheScoresThePictureAndTheReason() {
        host()
        show(classic(80, 120, 120))
        title("GAME OVER").assertIsDisplayed()
        rule.onNodeWithText("CLASSIC APPLE").assertIsDisplayed()
        score(80).assertIsDisplayed()
        onCard("BEST").assertIsDisplayed()
        spoken("Best score, 120").assertIsDisplayed()
        assertTrue("The picture is shown", placed("result_picture"))
        // The picture is made off the main thread.
        rule.waitUntil(20_000) { pictureDraws > 0 }
        rule.onNodeWithText(BUMPED).assertIsDisplayed()
        assertNoPraise()
        assertGold(false)
        assertReadingOrder(title("GAME OVER"), rule.onNodeWithText("CLASSIC APPLE"), score(80),
            spoken("Best score, 120"), rule.onNodeWithText(BUMPED), rule.onNodeWithText("TRY AGAIN"),
            rule.onNodeWithText("HOME"))
    }

    @Test fun mathLossShowsTheSolvedQuestionAndBothFruits() {
        host()
        show(math(40, 340, 340))
        title("GAME OVER").assertIsDisplayed()
        rule.onNodeWithText("MATH FRUITS · HARD").assertIsDisplayed()
        score(40).assertIsDisplayed()
        spoken("Best score, 340").assertIsDisplayed()
        rule.onNodeWithText("5 + 3 × 2 = 11").assertIsDisplayed()
            .assertContentDescriptionEquals("5 plus 3 times 2 equals 11")
        spoken("You ate, guava, 16").assertIsDisplayed()
        spoken("Right answer, orange, 11").assertIsDisplayed()
        onCard("You ate").assertIsDisplayed()
        onCard("Right answer").assertIsDisplayed()
        rule.onNodeWithText(BUMPED).assertDoesNotExist()
        assertFalse(placed("result_picture"))
        assertNoPraise()
        assertReadingOrder(title("GAME OVER"), rule.onNodeWithText("MATH FRUITS · HARD"), score(40),
            spoken("Best score, 340"), rule.onNodeWithText("5 + 3 × 2 = 11"), spoken("You ate, guava, 16"),
            spoken("Right answer, orange, 11"), rule.onNodeWithText("TRY AGAIN"), rule.onNodeWithText("HOME"))
    }

    /** Large text must not shrink one box's label and leave the other large. */
    @Test fun theTwoFruitBoxesUseTheSameLabelSize() {
        // The drawn height of the first letter, a capital in both labels.
        fun capital(label: String): Int {
            val pixels = onCard(label).captureToImage().toPixelMap()
            val rows = mutableListOf<Int>()
            for (x in 0 until pixels.width) {
                val inked = (0 until pixels.height).filter { pixels[x, it].red > .5f }
                if (inked.isEmpty() && rows.isNotEmpty()) break
                rows += inked
            }
            return rows.max() - rows.min() + 1
        }
        for ((width, scale) in listOf(390 to 1f, 390 to 2f, 320 to 1.5f, 320 to 2f)) {
            host(width, 780, scale)
            show(math(40, 340, 340))
            val (ate, right) = capital("You ate") to capital("Right answer")
            assertTrue("${width}dp text=$scale: capitals $ate and $right px high", abs(ate - right) <= 1)
        }
    }

    @Test fun eatenAndRightFruitMatchTheQuestionCardOfThatRound() {
        fun colour(tag: String, down: Float): Color {
            val pixels = rule.onNodeWithTag(tag, useUnmergedTree = true).captureToImage().toPixelMap()
            return pixels[pixels.width / 2, (pixels.height * down).toInt()]
        }
        fun assertFruit(tag: String, fruit: Fruit) {
            val seen = colour(tag, if (fruit == Fruit.GUAVA) .62f else .5f)
            assertTrue("$tag $fruit $seen", when (fruit) {
                Fruit.ORANGE -> seen.red > .85f && seen.green in .4f..0.7f && seen.blue < .25f
                Fruit.GUAVA -> seen.red > .85f && seen.green > .6f && seen.blue > .6f
                Fruit.APPLE -> seen.red > .75f && seen.green < .35f
            })
        }
        host()
        for (options in listOf(listOf(16, 11, 13), listOf(11, 16, 13), listOf(13, 16, 11))) {
            val question = MathQuestion(MIXED, 11, options)
            for (ate in options - 11) {
                // The card the player read, while the round was running.
                show(mdasFixture(GamePhase.RUNNING).asking(question))
                val names = options.associateWith { value ->
                    Fruit.entries.single { fruit ->
                        rule.onAllNodesWithContentDescription("${fruitNames[fruit.ordinal]}, $value")
                            .fetchSemanticsNodes().isNotEmpty()
                    }
                }
                show(math(0, 0, 0, question, ate))
                val eaten = names.getValue(ate)
                val right = names.getValue(11)
                spoken("You ate, ${fruitNames[eaten.ordinal]}, $ate").assertExists()
                spoken("Right answer, ${fruitNames[right.ordinal]}, 11").assertExists()
                assertFruit("fruit_ate_${eaten.name}", eaten)
                assertFruit("fruit_right_${right.name}", right)
            }
        }
    }

    @Test fun aBeatenBestIsPraised() {
        host()
        show(classic(150, 150, 120))
        title("NEW BEST!").assertIsDisplayed()
        rule.onNodeWithText("GAME OVER").assertDoesNotExist()
        assertTrue("A trophy", placed("result_trophy"))
        assertGold(true)
        score(150).assertIsDisplayed()
        spoken("Old best, 120").assertIsDisplayed()
        onCard("OLD BEST").assertIsDisplayed()
        rule.onNodeWithText("You beat your best by 30 points!").assertIsDisplayed()
        rule.onNodeWithText(BUMPED).assertDoesNotExist()
        assertFalse(placed("result_picture"))
        assertReadingOrder(title("NEW BEST!"), rule.onNodeWithText("CLASSIC APPLE"), score(150),
            spoken("Old best, 120"), rule.onNodeWithText("You beat your best by 30 points!"),
            rule.onNodeWithText("TRY AGAIN"), rule.onNodeWithText("HOME"))

        // Math Fruits keeps its question box.
        show(math(150, 150, 120))
        title("NEW BEST!").assertIsDisplayed()
        assertGold(true)
        rule.onNodeWithText("You beat your best by 30 points!").assertIsDisplayed()
        rule.onNodeWithText("5 + 3 × 2 = 11").assertIsDisplayed()
        spoken("You ate, guava, 16").assertIsDisplayed()
        spoken("Right answer, orange, 11").assertIsDisplayed()
        assertReadingOrder(title("NEW BEST!"), rule.onNodeWithText("MATH FRUITS · HARD"), score(150),
            spoken("Old best, 120"), rule.onNodeWithText("You beat your best by 30 points!"),
            rule.onNodeWithText("5 + 3 × 2 = 11"), rule.onNodeWithText("TRY AGAIN"), rule.onNodeWithText("HOME"))
    }

    @Test fun theFirstBestScoreIsNamed() {
        host()
        for (state in listOf(classic(40, 40, 0), math(40, 40, 0))) {
            show(state)
            title("NEW BEST!").assertIsDisplayed()
            spoken("Old best, 0").assertIsDisplayed()
            rule.onNodeWithText("Your first best score!").assertIsDisplayed()
            rule.onNodeWithText("You beat your best", substring = true).assertDoesNotExist()
        }
    }

    @Test fun aTieALowerScoreOrAnUnknownOldBestIsNotPraised() {
        host()
        for (state in listOf(classic(120, 120, 120), classic(80, 120, 120), classic(150, 150, null),
            classic(150, null, null), classic(0, 0, 0), math(120, 120, 120), math(150, 150, null))) {
            show(state)
            title("GAME OVER").assertIsDisplayed()
            assertNoPraise()
            assertGold(false)
            if (state.best == null) spoken("Best score, unavailable").assertIsDisplayed()
            else spoken("Best score, ${state.best}").assertIsDisplayed()
        }
    }

    @Test fun aFullBoardUsesTheGoldLook() {
        host()
        show(classic(1890, 3170, 3170, GamePhase.COMPLETED))
        title("BOARD COMPLETE").assertIsDisplayed()
        assertTrue("A trophy", placed("result_trophy"))
        assertGold(true)
        spoken("Best score, 3170").assertIsDisplayed()
        rule.onNodeWithText(BUMPED).assertDoesNotExist()
        rule.onNodeWithText("GAME OVER").assertDoesNotExist()
        rule.onNodeWithText("NEW BEST!").assertDoesNotExist()
        assertFalse(placed("result_picture"))

        // A full board that also beat the old best says both.
        show(classic(1890, 1890, 1000, GamePhase.COMPLETED))
        title("BOARD COMPLETE").assertIsDisplayed()
        spoken("Old best, 1000").assertIsDisplayed()
        rule.onNodeWithText("You beat your best by 890 points!").assertIsDisplayed()
        rule.onNodeWithText("NEW BEST!").assertDoesNotExist()
    }

    @Test fun theCoinLineShowsTheRoundsCoinsAndTheTotal() {
        host()
        for (state in listOf(classic(80, 120, 120), math(40, 340, 340))) {
            show(state.paying(18, 258))
            spoken("18 coins this round. You have 258 coins").assertIsDisplayed()
            onCard("+18 COINS").assertIsDisplayed()
            onCard("You have 258").assertIsDisplayed()
            assertReadingOrder(score(state.round.score), spoken("18 coins this round. You have 258 coins"),
                rule.onNodeWithText("TRY AGAIN"), rule.onNodeWithText("HOME"))

            show(state.paying(1, null))
            spoken("1 coin this round").assertIsDisplayed()
            onCard("+1 COIN").assertIsDisplayed()
            rule.onNodeWithText("You have", substring = true, useUnmergedTree = true).assertDoesNotExist()

            show(state.paying(0, 1))
            spoken("You have 1 coin").assertIsDisplayed()
            onCard("You have 1").assertIsDisplayed()
            // Classic has COINS in its bar behind the card.
            rule.onNode(hasText("COIN", substring = true) and hasAnyAncestor(hasTestTag("round_card")),
                useUnmergedTree = true).assertDoesNotExist()

            show(state.paying(0, null))
            assertFalse(placed("result_coins"))
        }
    }

    /** The coin line goes only from a card that has already given up its picture. */
    @Test fun theCoinLineGoesAfterThePicture() {
        var keptWithoutPicture = false
        var dropped = false
        for (height in 800 downTo 320 step 16) {
            host(390, height)
            show(classic(80, 120, 120).paying(18, 258))
            val coins = placed("result_coins")
            if (!coins) {
                dropped = true
                assertFalse("The picture stayed without the coins at $height", placed("result_picture"))
            } else if (!placed("result_picture")) keptWithoutPicture = true
            rule.onNodeWithText("TRY AGAIN").assertExists()
        }
        assertTrue("No height drops only the picture", keptWithoutPicture)
        assertTrue("No height drops the coin line", dropped)
    }

    /** The design's screens: nothing has to be scrolled, and the picture is there. */
    @Test fun theDesignedPhonesNeedNoScrolling() {
        for ((width, height) in listOf(390 to 780, 390 to 844, 360 to 728, 1024 to 704)) {
            host(width, height)
            for (state in listOf(classic(80, 120, 120), math(40, 340, 340), classic(150, 150, 120))) {
                show(state.paying(18, 258))
                assertEquals("${width}x$height scrolls", 0f, cardScroll(), 0f)
                if (height >= 780) assertTrue("${width}x$height has no coin line", placed("result_coins"))
            }
            show(classic(80, 120, 120).paying(18, 258))
            assertTrue("${width}x$height has no picture", placed("result_picture"))
        }
        for ((width, height) in listOf(320 to 504, 320 to 568)) {
            host(width, height)
            show(math(40, 340, 340))
            assertEquals("Small phone ${width}x$height scrolls", 0f, cardScroll(), 0f)
        }
    }

    @Test fun thePictureGoesBeforeTheCardScrolls() {
        var droppedAndStill = false
        var droppedAndScrolling = false
        for (height in 800 downTo 320 step 16) {
            host(390, height)
            show(classic(80, 120, 120))
            val picture = placed("result_picture")
            val scroll = cardScroll()
            if (picture) {
                assertEquals("Height $height keeps the picture and scrolls", 0f, scroll, 0f)
                assertFalse("The picture came back at $height", droppedAndStill || droppedAndScrolling)
            } else if (scroll == 0f) droppedAndStill = true
            else droppedAndScrolling = true
            rule.onNodeWithText(BUMPED).assertExists()
        }
        assertTrue("No height drops only the picture", droppedAndStill)
        assertTrue("No height scrolls", droppedAndScrolling)
    }

    @Test fun nothingIsCutAndBothButtonsAreReachable() {
        val widest = MathExpression(listOf(19, 81, 9), listOf(MathOperator.ADD, MathOperator.DIVIDE))
        val long = MathQuestion(widest, 144, listOf(144, 132, 120))
        val states = listOf(
            "classic" to classic(1890, 3170, 3170),
            "math" to math(1890, 3170, 3170, long, 132),
            "classic new best" to classic(3170, 3170, 1890),
            "math new best" to math(3170, 3170, 1890, long, 132),
            "first best" to classic(40, 40, 0),
            "complete" to classic(1890, 3170, 3170, GamePhase.COMPLETED),
            "unavailable" to classic(80, null, null),
            "coins" to classic(1890, 3170, 3170).paying(188, 123_456),
            "math coins" to math(1890, 3170, 3170, long, 132).paying(188, 123_456),
            "new best coins" to classic(3170, 3170, 1890).paying(1, 1),
        )
        val failures = mutableListOf<String>()
        for ((width, height) in listOf(320 to 440, 320 to 504, 320 to 568, 360 to 568, 360 to 576,
            360 to 728, 390 to 780, 390 to 844, 1024 to 704)) {
            for (scale in listOf(1f, 1.3f, 1.5f, 2f)) {
                host(width, height, scale)
                for ((name, state) in states) {
                    show(state)
                    Log.i("ResultsFit", "${width}x$height text=$scale $name")
                    try { assertWholeCard() }
                    catch (failure: AssertionError) {
                        failures += "${width}x$height text=$scale $name: ${failure.message}"
                    }
                }
            }
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    /**
     * Every text fits, and lies inside the card's scrollable length. One pass over the semantics tree,
     * because a round trip for each text of each card takes too long. The screen has one pixel per dp.
     */
    private fun assertWholeCard() {
        val viewport = bounds(rule.onNodeWithTag("viewport"))
        val card: DpRect = assertFullyContained(rule.onNodeWithTag("round_card"), viewport)
        // The card may still be scrolled from the case before, so positions are taken back to the top.
        val range = cardScrollRange()
        val (scrolled, scroll) = range.value() to range.maxValue()
        val texts = rule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult) and
            hasAnyAncestor(hasTestTag("round_card")), useUnmergedTree = true)
        val nodes = texts.fetchSemanticsNodes()
        assertTrue("Only ${nodes.size} texts", nodes.size >= 7)
        val wrapping = mutableListOf<Int>()
        rule.runOnIdle {
            for ((index, node) in nodes.withIndex()) {
                val words = node.config[SemanticsProperties.Text].joinToString()
                val layouts = mutableListOf<TextLayoutResult>()
                node.config[SemanticsActions.GetTextLayoutResult].action!!.invoke(layouts)
                val layout = layouts.single()
                // The card's bounds are in the dp of its own density, as positions must be here.
                val density = node.layoutInfo.density.density
                val left = node.positionInRoot.x / density
                val top = (node.positionInRoot.y + scrolled) / density
                val right = left + node.size.width / density
                val bottom = top + node.size.height / density
                assertTrue("$words leaves the card sideways: $left..$right in $card",
                    left >= card.left.value - .5f && right <= card.right.value + .5f)
                assertTrue("$words cannot be scrolled into view: $top..$bottom in $card + $scroll",
                    top >= card.top.value - .5f && bottom <= card.bottom.value + scroll / node.layoutInfo.density.density + .5f)
                if (layout.layoutInput.softWrap) wrapping += index
                else {
                    assertEquals("$words lines", 1, layout.lineCount)
                    assertFalse("$words is cut", layout.hasVisualOverflow)
                }
            }
        }
        for (index in wrapping) assertTextFits(texts[index])
        for (action in listOf("TRY AGAIN", "HOME")) {
            val node = rule.onNodeWithText(action)
            node.performScrollTo()
            node.assertIsDisplayed().assertHeightIsAtLeast(48.dp).assertHasClickAction()
            assertFullyContained(node, viewport)
        }
    }
}
