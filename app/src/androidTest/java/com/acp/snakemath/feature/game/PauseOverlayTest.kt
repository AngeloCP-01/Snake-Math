package com.acp.snakemath.feature.game

import android.content.res.Configuration
import android.util.Log
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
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
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.acp.snakemath.app.MainActivity
import com.acp.snakemath.core.model.ClassicState
import com.acp.snakemath.core.ui.components.LocalTapSound
import com.acp.snakemath.core.ui.drawing.LocalStillBoardObserver
import com.acp.snakemath.core.ui.theme.SnakeMathTheme
import com.acp.snakemath.feature.classic.ClassicGameScreen
import com.acp.snakemath.feature.classic.classicFixture
import com.acp.snakemath.feature.home.assertFullyContained
import com.acp.snakemath.feature.home.assertTextFits
import com.acp.snakemath.feature.mdas.MdasGameScreen
import com.acp.snakemath.feature.mdas.mdasFixture
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

private val SWITCH_WORDS = setOf("SOUND", "MUSIC", "ON", "OFF")

/** The card of a paused round, as both game screens show it. */
class PauseOverlayTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private val shown = mutableStateOf<GameUiState?>(null)
    private val sound = mutableStateOf(true)
    private val music = mutableStateOf(false)
    private val events = mutableListOf<String>()
    private var pictureDraws = 0

    private val isSwitch = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch)

    /** The system's own large text, which from Android 14 grows small text more than large text. */
    private fun systemDensity(scale: Float, dpi: Int = 160): Density = Density(rule.activity.createConfigurationContext(
        Configuration(rule.activity.resources.configuration).apply { fontScale = scale; densityDpi = dpi }))

    /** A screen of [width] × [height] dp at one pixel per dp. */
    private fun host(width: Int = 390, height: Int = 780, scale: Float = 1f,
        density: Density = Density(1f, scale)) {
        shown.value = null
        // On the main thread, as in the app. From the test's own thread it can meet a frame being drawn.
        rule.runOnUiThread {
            rule.activity.setContent {
                CompositionLocalProvider(LocalDensity provides density,
                    LocalStillBoardObserver provides { pictureDraws++ },
                    LocalTapSound provides { events += "tick"; Unit }) {
                    Box(Modifier.requiredSize(width.dp, height.dp).testTag("viewport")
                        .consumeWindowInsets(WindowInsets.safeDrawing)) {
                        SnakeMathTheme {
                            val audio = PauseAudio(sound.value, music.value,
                                { events += "sound $it"; sound.value = it },
                                { events += "music $it"; music.value = it })
                            shown.value?.let {
                                if (it.round is ClassicState) ClassicGameScreen(it, { 0f }, {}, {},
                                    { events += "resume" }, { events += "restart" }, { events += "home" }, audio = audio)
                                else MdasGameScreen(it, { 0f }, {}, {},
                                    { events += "resume" }, { events += "restart" }, { events += "home" }, audio = audio)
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

    private fun classic(score: Int = 80, best: Int? = 120): GameUiState {
        val state = classicFixture(GamePhase.PAUSED)
        return state.copy(round = state.classic.copy(score = score), best = best)
    }

    private fun math(score: Int = 40, lives: Int = 3) =
        mdasFixture(GamePhase.PAUSED, score = score, lives = lives, best = 340)

    /** A text inside the card. The unmerged tree also has the cleared texts of the screen behind it. */
    private fun onCard(text: String) =
        rule.onNode(hasText(text) and hasAnyAncestor(hasTestTag("round_card")), useUnmergedTree = true)

    private fun switch(name: String) = rule.onNode(isSwitch and hasContentDescription(name))

    private fun placed(tag: String) =
        rule.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().any { it.layoutInfo.isPlaced }

    private fun cardScrollRange() = rule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))
        .fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange]

    private fun cardScroll() = cardScrollRange().maxValue()

    private fun bounds(node: SemanticsNodeInteraction) = node.getUnclippedBoundsInRoot()

    private fun fontSize(node: SemanticsNodeInteraction): TextUnit {
        val layouts = mutableListOf<TextLayoutResult>()
        node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        return layouts.single().layoutInput.style.fontSize
    }

    @Test fun classicShowsItsModeScoreBestAndTheSnake() {
        host()
        show(classic())
        rule.onNode(SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, "PAUSED")).assertExists()
        rule.onNodeWithText("PAUSED").assertIsDisplayed()
        rule.onNodeWithText("CLASSIC APPLE").assertIsDisplayed()
        rule.onNode(hasText("SCORE") and hasText("80")).assertIsDisplayed()
        rule.onNodeWithContentDescription("Best score, 120").assertIsDisplayed()
        onCard("BEST").assertIsDisplayed()
        assertTrue("The picture is shown", placed("pause_picture"))
        // The picture is made off the main thread.
        rule.waitUntil(20_000) { pictureDraws > 0 }
        onCard("LIVES").assertDoesNotExist()

        show(classic(best = null))
        rule.onNodeWithContentDescription("Best score, unavailable").assertIsDisplayed()
    }

    @Test fun mathShowsItsLevelScoreAndLives() {
        host()
        show(math())
        rule.onNodeWithText("MATH FRUITS · HARD").assertIsDisplayed()
        rule.onNode(hasText("SCORE") and hasText("40")).assertIsDisplayed()
        rule.onNode(hasText("LIVES") and hasContentDescription("3 of 5 lives left")).assertIsDisplayed()
        onCard("BEST").assertDoesNotExist()
        assertTrue(placed("pause_picture"))
    }

    @Test fun soundAndMusicAreSwitchesThatSayOnOrOff() {
        host()
        show(classic())
        rule.onAllNodes(isSwitch).assertCountEquals(2)
        switch("Sound").assertIsOn().assertContentDescriptionEquals("Sound")
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Text)).assertHeightIsAtLeast(48.dp)
        switch("Music").assertIsOff().assertContentDescriptionEquals("Music")
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Text)).assertHeightIsAtLeast(48.dp)
        // The words are on the card, so colour is not the only sign.
        for (word in listOf("SOUND", "MUSIC", "ON", "OFF")) onCard(word).assertIsDisplayed()

        switch("Sound").performClick()
        rule.runOnIdle { assertEquals(listOf("sound false", "tick"), events) }
        switch("Sound").assertIsOff()
        onCard("ON").assertDoesNotExist()
        events.clear()
        switch("Music").performClick()
        rule.runOnIdle { assertEquals(listOf("music true", "tick"), events) }
        switch("Music").assertIsOn()
        onCard("ON").assertIsDisplayed()
    }

    @Test fun resumeIsWideAndRestartAndHomeShareARow() {
        for ((width, height) in listOf(390 to 780, 320 to 504)) {
            host(width, height)
            show(classic())
            val resume = bounds(rule.onNodeWithText("RESUME"))
            val restart = bounds(rule.onNodeWithText("RESTART"))
            val home = bounds(rule.onNodeWithText("HOME"))
            val card = bounds(rule.onNodeWithTag("round_card"))
            val inset = if (height < 640) 14.dp else 18.dp
            assertEquals((card.right - card.left - inset * 2).value, (resume.right - resume.left).value, 1f)
            assertEquals(restart.top, home.top)
            assertEquals((restart.right - restart.left).value, (home.right - home.left).value, 1f)
            assertEquals(10f, (home.left - restart.right).value, 1f)
            assertEquals(resume.left.value, restart.left.value, 1f)
            assertEquals(resume.right.value, home.right.value, 1f)
        }
        events.clear()
        for (label in listOf("RESUME", "RESTART", "HOME")) rule.onNodeWithText(label).performClick()
        rule.runOnIdle { assertEquals(listOf("tick", "resume", "tick", "restart", "tick", "home"), events) }
    }

    @Test fun pairedControlsUseOneTextSize() {
        for ((width, height, scale) in listOf(Triple(390, 780, 1f), Triple(320, 504, 1f), Triple(390, 780, 2f),
            Triple(320, 504, 2f))) {
            host(width, height, scale)
            show(classic())
            val case = "${width}x$height text=$scale"
            assertEquals(case, fontSize(onCard("SOUND")), fontSize(onCard("MUSIC")))
            assertEquals(case, fontSize(onCard("ON")), fontSize(onCard("OFF")))
            assertEquals(case, fontSize(onCard("RESTART")), fontSize(onCard("HOME")))
        }
    }

    @Test fun systemLargeTextKeepsEveryWordOnOneLine() {
        val failures = mutableListOf<String>()
        // At 420 dpi a dp is not a whole number of pixels, so that every size is rounded.
        for (dpi in listOf(160, 420)) for (scale in listOf(1.3f, 1.5f, 1.8f, 2f)) for (width in listOf(320, 360, 390, 411)) {
            host(width, 780, density = systemDensity(scale, dpi))
            for (on in listOf(true, false)) {
                rule.runOnIdle { sound.value = on; music.value = !on }
                show(math())
                for (word in listOf("RESTART", "HOME", "SOUND", "MUSIC", "ON", "OFF")) {
                    val layouts = mutableListOf<TextLayoutResult>()
                    onCard(word).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
                    val lines = layouts.single().lineCount
                    if (lines != 1) failures += "${width}dp dpi=$dpi text=$scale $word: $lines lines"
                    try { assertTextFits(onCard(word)) }
                    catch (failure: AssertionError) { failures += "${width}dp dpi=$dpi text=$scale: ${failure.message}" }
                }
            }
        }
        assertTrue(failures.distinct().joinToString("\n"), failures.isEmpty())
    }

    /** The design's screens: nothing has to be scrolled, and only the small phone drops the picture. */
    @Test fun theDesignedPhonesNeedNoScrolling() {
        for ((width, height) in listOf(390 to 780, 390 to 844, 360 to 728, 1024 to 704)) {
            host(width, height)
            for (state in listOf(classic(), math())) {
                show(state)
                assertEquals("${width}x$height scrolls", 0f, cardScroll(), 0f)
                assertTrue("${width}x$height has no picture", placed("pause_picture"))
            }
        }
        // A 320 × 568 phone, with and without its system bars taken off.
        for (height in listOf(464, 504)) {
            host(320, height)
            for (state in listOf(classic(), math())) {
                show(state)
                assertEquals("320x$height scrolls", 0f, cardScroll(), 0f)
                assertFalse("320x$height keeps the picture", placed("pause_picture"))
            }
        }
    }

    @Test fun thePictureGoesBeforeTheCardScrolls() {
        var droppedAndStill = false
        var droppedAndScrolling = false
        for (height in 800 downTo 320 step 16) {
            host(390, height)
            show(classic())
            val picture = placed("pause_picture")
            val scroll = cardScroll()
            if (picture) {
                assertEquals("Height $height keeps the picture and scrolls", 0f, scroll, 0f)
                assertFalse("The picture came back at $height", droppedAndStill || droppedAndScrolling)
            } else if (scroll == 0f) droppedAndStill = true
            else droppedAndScrolling = true
            rule.onNodeWithText("RESUME").assertExists()
        }
        assertTrue("No height drops only the picture", droppedAndStill)
        assertTrue("No height scrolls", droppedAndScrolling)
    }

    @Test fun nothingIsCutAndEveryControlIsReachable() {
        val states = listOf("classic" to classic(1890, 3170), "no best" to classic(80, null),
            "math" to math(1890, 5), "math lost" to math(0, 1))
        val failures = mutableListOf<String>()
        for ((width, height) in listOf(320 to 440, 320 to 464, 320 to 504, 320 to 568, 360 to 568, 360 to 576,
            360 to 728, 390 to 780, 390 to 844, 1024 to 704)) {
            for (scale in listOf(1f, 1.3f, 1.5f, 2f)) {
                host(width, height, scale)
                for ((name, state) in states) for (on in listOf(true, false)) {
                    rule.runOnIdle { sound.value = on; music.value = !on }
                    show(state)
                    Log.i("PauseFit", "${width}x$height text=$scale $name sound=$on")
                    try { assertWholeCard() }
                    catch (failure: AssertionError) {
                        failures += "${width}x$height text=$scale $name sound=$on: ${failure.message}"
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
        assertTrue("Only ${nodes.size} texts", nodes.size >= 11)
        val remeasured = mutableListOf<Int>()
        rule.runOnIdle {
            for ((index, node) in nodes.withIndex()) {
                val words = node.config[SemanticsProperties.Text].joinToString()
                val layouts = mutableListOf<TextLayoutResult>()
                node.config[SemanticsActions.GetTextLayoutResult].action!!.invoke(layouts)
                val layout = layouts.single()
                val density = node.layoutInfo.density.density
                val left = node.positionInRoot.x / density
                val top = (node.positionInRoot.y + scrolled) / density
                val right = left + node.size.width / density
                val bottom = top + node.size.height / density
                assertTrue("$words leaves the card sideways: $left..$right in $card",
                    left >= card.left.value - .5f && right <= card.right.value + .5f)
                assertTrue("$words cannot be scrolled into view: $top..$bottom in $card + $scroll",
                    top >= card.top.value - .5f && bottom <= card.bottom.value + scroll / density + .5f)
                if (layout.layoutInput.softWrap) remeasured += index
                else {
                    assertEquals("$words lines", 1, layout.lineCount)
                    // The switches' plain words: their own overflow flag is always set, as their layout is
                    // rebuilt at the parent's width. They are remeasured instead.
                    if (words in SWITCH_WORDS) remeasured += index
                    else assertFalse("$words is cut", layout.hasVisualOverflow)
                }
            }
        }
        for (index in remeasured) assertTextFits(texts[index])
        for (node in listOf(rule.onNodeWithText("RESUME"), rule.onNodeWithText("RESTART"),
            rule.onNodeWithText("HOME"), switch("Sound"), switch("Music"))) {
            node.performScrollTo()
            node.assertIsDisplayed().assertHeightIsAtLeast(48.dp).assertHasClickAction()
            assertFullyContained(node, viewport)
        }
    }
}
