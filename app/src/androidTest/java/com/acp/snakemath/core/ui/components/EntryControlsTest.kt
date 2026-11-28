package com.acp.snakemath.core.ui.components

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.acp.snakemath.app.MainActivity
import com.acp.snakemath.core.ui.theme.SnakeMathTheme
import com.acp.snakemath.feature.home.assertTextFits
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class EntryControlsTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    @Test fun keyboardFocusIsVisibleInsideStableBounds() {
        lateinit var inputMode: InputModeManager
        rule.activity.setContent {
            val current = LocalInputModeManager.current
            SideEffect { inputMode = current }
            CompositionLocalProvider(LocalDensity provides Density(1f)) {
                SnakeMathTheme { Column {
                    EntryBackButton("Other action", {})
                    EntryPrimaryButton("CLASSIC", {})
                } }
            }
        }
        rule.runOnIdle { assertTrue(inputMode.requestInputMode(InputMode.Keyboard)) }
        rule.onNodeWithContentDescription("Other action").performSemanticsAction(SemanticsActions.RequestFocus) { it() }
        val action = rule.onNodeWithText("CLASSIC")
        val before = action.captureToImage().toPixelMap()
        val bounds = action.getUnclippedBoundsInRoot()
        action.performSemanticsAction(SemanticsActions.RequestFocus) { assertTrue(it()) }
        action.assertIsFocused()
        val focused = action.captureToImage().toPixelMap()
        val changed = (0 until before.width).sumOf { x ->
            (0 until before.height).count { y ->
                val a = before[x, y]; val b = focused[x, y]
                kotlin.math.abs(a.red - b.red) + kotlin.math.abs(a.green - b.green) + kotlin.math.abs(a.blue - b.blue) > .5f
            }
        }
        assertTrue("Keyboard focus must visibly change the rendered button; changed=$changed", changed > 100)
        assertEquals(bounds, action.getUnclippedBoundsInRoot())
        action.assertWidthIsEqualTo(224.dp).assertHeightIsEqualTo(56.dp)
    }
    @Test fun fixedBoundsAndReadableLabelsAcrossProfiles() {
        for (width in listOf(320, 1024)) for (scale in listOf(1f, 1.5f, 2f)) {
            rule.activity.setContent {
                CompositionLocalProvider(LocalDensity provides Density(1f, scale)) {
                    SnakeMathTheme { Column(Modifier.requiredSize(width.dp, 504.dp)) {
                        EntryPrimaryButton("CLASSIC", {})
                        EntryPrimaryButton("MDAS", {})
                    } }
                }
            }
            for (label in listOf("CLASSIC", "MDAS")) {
                val node = rule.onNodeWithText(label)
                node.assertWidthIsEqualTo(224.dp).assertHeightIsEqualTo(56.dp)
                val textNode = rule.onNodeWithText(label, useUnmergedTree = true)
                try {
                    assertTextFits(textNode)
                } catch (failure: AssertionError) {
                    val layouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
                    textNode.performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult) { it(layouts) }
                    throw AssertionError("width=$width scale=$scale label=$label layouts=" + layouts.map {
                        "size=${it.size}, paragraphHeight=${it.multiParagraph.height}, overflow=${it.hasVisualOverflow}, font=${it.layoutInput.style.fontSize}, lineHeight=${it.layoutInput.style.lineHeight}, density=${it.layoutInput.density}"
                    }, failure)
                }
                val before = node.getUnclippedBoundsInRoot()
                node.performTouchInput { down(center) }
                rule.waitForIdle()
                assertEquals(before, node.getUnclippedBoundsInRoot())
                node.performTouchInput { up() }
                rule.waitForIdle()
                assertEquals(before, node.getUnclippedBoundsInRoot())
            }
        }
    }
    @Test fun backIsNamed48dpAndDispatchesOnce() {
        var backs = 0
        rule.activity.setContent { SnakeMathTheme { EntryBackButton("Back to Home", { backs++ }) } }
        rule.onNodeWithContentDescription("Back to Home").assertWidthIsEqualTo(48.dp)
            .assertHeightIsEqualTo(48.dp).performClick()
        rule.runOnIdle { assertEquals(1, backs) }
    }
}
