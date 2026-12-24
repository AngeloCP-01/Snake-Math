package com.acp.snakemath.core.ui.components

import android.util.Log
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.acp.snakemath.app.MainActivity
import com.acp.snakemath.core.ui.theme.SnakeMathTheme
import com.acp.snakemath.feature.classic.classicFixture
import com.acp.snakemath.feature.game.GameHeader
import com.acp.snakemath.feature.game.GamePhase
import com.acp.snakemath.feature.game.PauseAudio
import com.acp.snakemath.feature.game.PauseOverlay
import com.acp.snakemath.feature.home.assertTextFits
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** The look of the buttons that are not the main action (DD-053). Pictures are taken at density 2. */
class SecondaryButtonTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private val cream = Color(0xFFF7F2BB)
    private val panel = Color(0xFF053F1C)
    private val ring = Color(0xFF50A037)
    private val edge = Color(0xFF0C4A16)
    private lateinit var inputMode: InputModeManager

    private fun show(scale: Float = 1f, content: @Composable () -> Unit) {
        rule.activity.setContent {
            val current = LocalInputModeManager.current
            SideEffect { inputMode = current }
            CompositionLocalProvider(LocalDensity provides Density(2f, scale)) {
                key(scale) {
                    SnakeMathTheme { Box(Modifier.background(panel).padding(16.dp)) { content() } }
                }
            }
        }
        rule.waitForIdle()
    }

    private fun SemanticsNodeInteraction.pixels() = captureToImage().toPixelMap()

    private fun differs(a: Color, b: Color) = abs(a.red - b.red) + abs(a.green - b.green) + abs(a.blue - b.blue)

    private fun assertColor(what: String, expected: Color, actual: Color) =
        assertTrue("$what: expected $expected, drew $actual", differs(expected, actual) < .04f)

    /** The first row that the face or its ring covers, at a fifth of the width. */
    private fun PixelMap.faceTop() = (0 until height).first { this[width / 5, it].green > .4f }

    @Test fun raisedAndLighterThanTheCard() {
        show { PillButton("HOME", {}, Modifier.width(224.dp)) }
        val pixels = rule.onNodeWithText("HOME").pixels()
        // Left of the label, inside the ring and above the 4 dp edge.
        val face = (6 until pixels.height - 14).map { pixels[pixels.width * 3 / 20, it] }
        val lightest = face.maxBy { it.luminance() }
        assertTrue("The face must stand out from the card: $lightest", differs(lightest, panel) > .15f)
        val contrast = (cream.luminance() + .05f) / (lightest.luminance() + .05f)
        Log.i("SecondaryButton", "contrast=$contrast face=$lightest")
        assertTrue("Cream on the lightest face pixel: $contrast", contrast >= 4.5f)
        assertColor("Ring", ring, pixels[pixels.width / 2, 2])
        assertColor("Raised edge", edge, pixels[pixels.width / 2, pixels.height - 3])
    }

    @Test fun pressMovesTheFaceNotTheBounds() {
        show { PillButton("HOME", {}, Modifier.width(224.dp)) }
        val node = rule.onNodeWithText("HOME")
        val bounds = node.getUnclippedBoundsInRoot()
        val rest = node.pixels().faceTop()
        node.performTouchInput { down(center) }
        rule.waitForIdle()
        val pressed = node.pixels()
        assertEquals("The face must sink 3 dp", 6f, (pressed.faceTop() - rest).toFloat(), 1f)
        assertColor("A 1 dp edge stays", edge, pressed[pressed.width / 2, pressed.height - 1])
        assertEquals(bounds, node.getUnclippedBoundsInRoot())
        node.performTouchInput { up() }
        rule.waitForIdle()
        assertEquals(rest, node.pixels().faceTop())
    }

    @Test fun minimumSizeAndOneAction() {
        var actions = 0
        for (scale in listOf(1f, 1.5f, 2f)) {
            show(scale) { PillButton("RESTART", { actions++ }, Modifier.width(224.dp)) }
            val node = rule.onNodeWithText("RESTART")
            node.assertHeightIsAtLeast(48.dp).assertWidthIsEqualTo(224.dp).assertHasClickAction()
                .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            assertTextFits(rule.onNodeWithText("RESTART", useUnmergedTree = true))
            actions = 0
            node.performClick()
            rule.runOnIdle { assertEquals(1, actions) }
        }
    }

    @Test fun cardButtonsFillTheCardAsOneRowAndOnePair() {
        show { PauseOverlay(classicFixture(GamePhase.PAUSED).round, 120, PauseAudio(), {}, {}, {}) }
        val card = rule.onNodeWithTag("round_card").getUnclippedBoundsInRoot()
        val (resume, restart, home) = listOf("RESUME", "RESTART", "HOME")
            .map { rule.onNodeWithText(it).getUnclippedBoundsInRoot() }
        // The lime button is as wide as the card inside its 2 dp edge and padding, 12 or 16 dp.
        val inner = (resume.right - resume.left).value
        val inset = (card.right - card.left).value - inner
        assertTrue("Inset $inset", abs(inset - 36f) < .5f || abs(inset - 28f) < .5f)
        // The two green buttons share that width, with 10 dp between them.
        assertEquals(resume.left.value, restart.left.value, .5f)
        assertEquals(resume.right.value, home.right.value, .5f)
        assertEquals((inner - 10f) / 2, (restart.right - restart.left).value, .5f)
        assertEquals((inner - 10f) / 2, (home.right - home.left).value, .5f)
        assertEquals(restart.top, home.top)
    }

    @Test fun backAndPauseShareTheFaceAndRing() {
        show { Column {
            EntryBackButton("Back to Home", {})
            GameHeader(0, 0, false, {})
        } }
        for (name in listOf("Back to Home", "Pause")) {
            val node = rule.onNodeWithContentDescription(name)
            node.assertWidthIsEqualTo(48.dp).assertHeightIsEqualTo(48.dp)
            val pixels = node.pixels()
            assertColor("$name ring", ring, pixels[pixels.width / 2, 2])
            val face = pixels[pixels.width / 2, 8]
            assertTrue("$name face $face", face.green in .43f.. .49f && face.red in .09f.. .12f)
        }
    }

    @Test fun homeAndRestartIconsAreCreamWithoutSemantics() {
        for ((tag, icon) in listOf<Pair<String, @Composable () -> Unit>>(
            "home_icon" to { HomeIcon(Modifier.size(22.dp)) },
            "restart_icon" to { RestartIcon(Modifier.size(22.dp)) })) {
            show { PillButton("GO", {}, Modifier.width(224.dp), icon) }
            val node = rule.onNodeWithTag(tag, useUnmergedTree = true)
            node.assertWidthIsEqualTo(22.dp).assertHeightIsEqualTo(22.dp)
            val config = node.fetchSemanticsNode().config
            assertFalse(SemanticsProperties.ContentDescription in config)
            assertFalse(SemanticsProperties.Text in config)
            val pixels = node.pixels()
            val drawn = (0 until pixels.width).sumOf { x ->
                (0 until pixels.height).count { y -> differs(pixels[x, y], cream) < .1f }
            }
            assertTrue("$tag must draw in cream: $drawn", drawn > pixels.width * pixels.height / 6)
        }
    }

    @Test fun focusShowsARing() {
        // The same start each time. Leaving touch mode, Android itself focuses the first button.
        InstrumentationRegistry.getInstrumentation().setInTouchMode(true)
        show { Column {
            PillButton("HOME", {}, Modifier.width(224.dp))
            EntryBackButton("Back to Home", {})
            GameHeader(0, 0, false, {})
        } }
        rule.runOnIdle { assertTrue(inputMode.requestInputMode(InputMode.Keyboard)) }
        // Focus starts on the last button, so that each one is first seen without it.
        rule.onNodeWithContentDescription("Pause")
            .performSemanticsAction(SemanticsActions.RequestFocus) { assertTrue(it()) }
        for (node in listOf(rule.onNodeWithText("HOME"), rule.onNodeWithContentDescription("Back to Home"),
            rule.onNodeWithContentDescription("Pause"))) {
            node.assertIsNotFocused()
            val before = node.pixels()
            assertFalse(differs(before[before.width / 2, 2], cream) < .1f)
            val bounds = node.getUnclippedBoundsInRoot()
            node.performSemanticsAction(SemanticsActions.RequestFocus) { assertTrue(it()) }
            node.assertIsFocused()
            val focused = node.pixels()
            // Debug indication tints the focused button a little, so allow for that.
            assertTrue("Cream ring: ${focused[focused.width / 2, 2]}",
                differs(focused[focused.width / 2, 2], cream) < .4f)
            assertEquals(bounds, node.getUnclippedBoundsInRoot())
        }
    }
}
