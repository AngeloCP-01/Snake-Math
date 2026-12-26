package com.acp.snakemath.feature.mdas

import android.util.Log
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import com.acp.snakemath.app.MainActivity
import com.acp.snakemath.core.model.*
import com.acp.snakemath.core.ui.drawing.Fruit
import com.acp.snakemath.core.ui.theme.SnakeMathTheme
import com.acp.snakemath.feature.game.GamePhase
import com.acp.snakemath.feature.game.GameUiState
import com.acp.snakemath.feature.home.assertFullyContained
import com.acp.snakemath.feature.home.assertOneLine
import com.acp.snakemath.feature.home.assertTextFits
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class MdasGameLayoutTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private data class Viewport(val width: Int, val height: Int, val tablet: Boolean, val smallestCell: Float?)

    private val viewports = listOf(
        Viewport(320, 504, false, null),
        Viewport(360, 568, false, 18f),
        Viewport(360, 728, false, 18f),
        Viewport(390, 780, false, 18f),
        Viewport(1024, 704, true, 18f),
        Viewport(360, 576, true, null),
    )
    private val scales = listOf(1f, 1.3f, 2f)

    private val shown = mutableStateOf<GameUiState?>(null)

    private fun host(width: Int, height: Int, scale: Float) {
        shown.value = null
        rule.activity.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, scale)) {
                Box(Modifier.requiredSize(width.dp, height.dp).testTag("viewport")
                    .consumeWindowInsets(WindowInsets.safeDrawing)) {
                    SnakeMathTheme { shown.value?.let { MdasGameScreen(it, { 0f }, {}, {}, {}, {}, {}) } }
                }
            }
        }
    }

    private fun show(state: GameUiState) {
        rule.runOnIdle { shown.value = state }
        rule.waitForIdle()
    }

    private val widest = MathExpression(listOf(19, 81, 9), listOf(MathOperator.ADD, MathOperator.DIVIDE))
    private val short = MathExpression(listOf(8, 5), listOf(MathOperator.ADD))
    private val widestWrong = AnsweredQuestion(1, questionFor(widest), 33)

    private fun widestState(tablet: Boolean, score: Int = 0, best: Int? = null) =
        mdasFixture(GamePhase.RUNNING, tablet, score, answered = widestWrong, best = best)
            .asking(MathQuestion(widest, 144, listOf(144, 132, 120)))

    private fun bounds(node: SemanticsNodeInteraction) = node.getUnclippedBoundsInRoot()

    /** The shrunk paragraph itself: assertTextFits would measure it at its unshrunk size. */
    private fun assertShrunkTextFits(node: SemanticsNodeInteraction, what: String) {
        val layouts = mutableListOf<TextLayoutResult>()
        node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        assertEquals("$what lines", 1, layouts.single().lineCount)
        assertFalse("$what is cut", layouts.single().hasVisualOverflow)
    }

    private fun assertDisjoint(named: List<Pair<String, DpRect>>, where: String) {
        for (i in named.indices) for (j in i + 1 until named.size) {
            val (first, a) = named[i]
            val (second, b) = named[j]
            assertTrue("$where: $first $a overlaps $second $b", a.right <= b.left + .5.dp ||
                b.right <= a.left + .5.dp || a.bottom <= b.top + .5.dp || b.bottom <= a.top + .5.dp)
        }
    }

    @Test fun everythingFits() {
        val failures = mutableListOf<String>()
        for (view in viewports) for (scale in scales) {
            val where = "${view.width}x${view.height} text=$scale"
            host(view.width, view.height, scale)
            show(widestState(view.tablet))
            try { assertEverythingFits(view, scale, where) }
            catch (failure: AssertionError) { failures += "$where: ${failure.message}" }
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    @Test fun boardHasRoomOnShortPhonesAtMaximumTextSize() {
        val shortPhones = listOf(Viewport(320, 480, false, 11f), Viewport(320, 400, false, 7f),
            Viewport(360, 480, false, 11f))
        for (view in shortPhones) {
            host(view.width, view.height, 2f)
            show(widestState(view.tablet))
            assertEverythingFits(view, 2f, "${view.width}x${view.height} text=2")
        }
    }

    private fun assertEverythingFits(view: Viewport, scale: Float, where: String) {
        val viewport = bounds(rule.onNodeWithTag("viewport"))
        val pieces = mutableListOf<Pair<String, DpRect>>()
        fun piece(name: String, node: SemanticsNodeInteraction) {
            pieces += name to assertFullyContained(node, viewport)
        }
        val pause = rule.onNodeWithContentDescription("Pause")
        piece("pause", pause)
        val pauseBounds = bounds(pause)
        assertTrue("Pause too small", pauseBounds.right - pauseBounds.left >= 48.dp &&
            pauseBounds.bottom - pauseBounds.top >= 48.dp)
        for (text in listOf("SCORE", "0")) {
            piece(text, rule.onNodeWithText(text))
            assertTextFits(rule.onNodeWithText(text))
        }
        piece("best", rule.onNodeWithContentDescription("Best, unavailable"))
        rule.onAllNodesWithText("SNAKE", substring = true).fetchSemanticsNodes().let {
            if (it.isNotEmpty()) {
                piece("logo", rule.onNodeWithText("SNAKE", substring = true))
                assertTextFits(rule.onNodeWithText("SNAKE", substring = true))
            }
        }
        for (text in listOf("MATH FRUITS", "FIND THE ANSWER")) {
            if (rule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()) {
                piece(text, rule.onNodeWithText(text))
                assertShrunkTextFits(rule.onNodeWithText(text), text)
            }
        }
        piece("hearts", rule.onNodeWithContentDescription("5 of 5 lives left"))
        val expression = rule.onNodeWithText("19 + 81 ÷ 9 = ?")
        piece("expression", expression)
        assertShrunkTextFits(expression, "expression")
        // The box is fixed, so measure the shrunk paragraph. One line of this font is 1.6 text sizes high.
        val paragraphs = mutableListOf<TextLayoutResult>()
        expression.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(paragraphs) }
        val expressionSize = paragraphs.single().run { multiParagraph.height / layoutInput.density.density } / 1.6f
        assertTrue("Expression is $expressionSize dp", expressionSize >= 35f)
        for ((fruit, choice) in Fruit.entries.zip(listOf("144", "132", "120"))) {
            piece(choice, rule.onNodeWithText(choice))
            assertShrunkTextFits(rule.onNodeWithText(choice), choice)
            piece(fruit.name, rule.onNodeWithTag("fruit_${fruit.name}"))
        }
        val message = rule.onNodeWithText("Not quite. 19 + 81 ÷ 9 = 28")
        piece("message", message)
        assertTextFits(message)
        val board = rule.onNodeWithTag("mdas_board")
        piece("board", board)
        assertDisjoint(pieces, where)

        val columns = if (view.tablet) 20 else 12
        val boardBounds = bounds(board)
        val across = ((boardBounds.right - boardBounds.left).value - 28f) / columns
        val down = ((boardBounds.bottom - boardBounds.top).value - 28f) / 16
        assertEquals("Playable cells must remain square", across, down, .1f)
        Log.i("MdasLayout", "$where ${columns}x16 cell=$across dp expression=$expressionSize dp")
        assertTrue("No room for the board", across > 0f)
        val smallest = view.smallestCell
        // 360 × 568 promises 18 dp at the ordinary text size only.
        if (smallest != null && (view.height != 568 || scale == 1f)) {
            assertTrue("Cell is $across dp", across >= smallest)
        }
    }

    @Test fun scoresFit() {
        val failures = mutableListOf<String>()
        for (view in viewports) for (scale in scales) {
            val where = "${view.width}x${view.height} text=$scale"
            host(view.width, view.height, scale)
            fun bestHeight(score: Int, best: Int): Float {
                show(widestState(view.tablet, score, best))
                val viewport = bounds(rule.onNodeWithTag("viewport"))
                assertFullyContained(rule.onNodeWithContentDescription("Pause"), viewport)
                assertFullyContained(rule.onNodeWithTag("mdas_board"), viewport)
                assertTextFits(rule.onNodeWithText("$score"))
                assertOneLine(rule.onNodeWithText("$score"))
                val found = assertFullyContained(rule.onNodeWithContentDescription("Best, $best"), viewport)
                return (found.bottom - found.top).value
            }
            try {
                val zero = bestHeight(0, 0)
                assertEquals("Best wrapped at 550", zero, bestHeight(550, 990), .5f)
                assertEquals("Best wrapped at 1890", zero, bestHeight(1890, 3170), .5f)
            } catch (failure: AssertionError) { failures += "$where: ${failure.message}" }
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    @Test fun boardNeverMoves() {
        val failures = mutableListOf<String>()
        for (view in viewports) for (scale in scales) {
            host(view.width, view.height, scale)
            val states = buildList {
                add("ready" to mdasFixture(tablet = view.tablet))
                add("running" to mdasFixture(GamePhase.RUNNING, view.tablet))
                add("correct" to mdasFixture(GamePhase.RUNNING, view.tablet,
                    answered = AnsweredQuestion(1, questionFor(short), 13)))
                add("wrong" to mdasFixture(GamePhase.RUNNING, view.tablet, answered = widestWrong))
                add("8 + 5" to mdasFixture(tablet = view.tablet, expression = short))
                add("19 + 81 ÷ 9" to mdasFixture(tablet = view.tablet, expression = widest))
                for (options in listOf(listOf(1, 2, 3), listOf(14, 25, 36), listOf(144, 132, 120))) {
                    add("$options" to mdasFixture(tablet = view.tablet)
                        .asking(MathQuestion(MIXED, options[0], options)))
                }
                for (lives in 5 downTo 0) add("lives $lives" to mdasFixture(tablet = view.tablet, lives = lives))
                for (score in listOf(0, 1890)) {
                    add("score $score" to mdasFixture(tablet = view.tablet, score = score, best = score))
                }
                for (score in listOf(1000, 4440, 8880)) {
                    add("score $score, higher best" to mdasFixture(tablet = view.tablet, score = score, best = 8880))
                }
                add("unavailable best" to mdasFixture(tablet = view.tablet, score = 1890))
            }
            var first: DpRect? = null
            for ((name, state) in states) {
                show(state)
                val board = bounds(rule.onNodeWithTag("mdas_board"))
                val expected = first ?: board.also { first = it }
                if (board != expected) {
                    failures += "${view.width}x${view.height} text=$scale $name: $board, not $expected"
                }
            }
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    @Test fun overlaysScrollAtLargeText() {
        for (phase in listOf(GamePhase.PAUSED, GamePhase.GAME_OVER)) {
            host(320, 440, 2f)
            show(mdasFixture(phase, score = 30, best = 120))
            for (action in if (phase == GamePhase.PAUSED) listOf("RESUME", "RESTART", "HOME")
                else listOf("TRY AGAIN", "HOME")) {
                val node = rule.onNodeWithText(action)
                if (!node.isDisplayed()) node.performScrollTo()
                node.assertIsDisplayed().assertHeightIsAtLeast(48.dp)
            }
        }
    }
}
