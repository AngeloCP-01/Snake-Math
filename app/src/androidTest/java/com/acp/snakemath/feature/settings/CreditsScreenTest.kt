package com.acp.snakemath.feature.settings

import android.graphics.Bitmap
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.acp.snakemath.app.MainActivity
import com.acp.snakemath.core.ui.components.LocalTapSound
import com.acp.snakemath.core.ui.theme.SnakeMathTheme
import com.acp.snakemath.feature.home.assertFullyContained
import com.acp.snakemath.feature.home.assertTextFits
import com.acp.snakemath.testutil.captureWindow
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

private val LINES = listOf(
    "Music: \"Chillin' Poupi\" by Komiku",
    "Winning jingle: \"WIN\" by Komiku",
    "Sound effects: Kenney (kenney.nl)",
    "Free to use under CC0. Thank you!",
)

class CreditsScreenTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private val events = mutableListOf<String>()
    private var shown = 0

    private fun show(width: Int? = null, height: Int = 0, scale: Float = 1f) {
        val case = ++shown
        rule.activity.setContent {
            val screen = @androidx.compose.runtime.Composable {
                CompositionLocalProvider(LocalTapSound provides { events += "tick"; Unit }) {
                    SnakeMathTheme { CreditsScreen({ events += "back" }) }
                }
            }
            key(case) {
                if (width == null) screen() else CompositionLocalProvider(LocalDensity provides Density(1f, scale)) {
                    Box(Modifier.requiredSize(width.dp, height.dp).testTag("credits_viewport")
                        .consumeWindowInsets(WindowInsets.safeDrawing)) { screen() }
                }
            }
        }
        rule.waitForIdle()
    }

    @Test fun bothAuthorsAreCreditedUnderAHeading() {
        show()
        rule.onNodeWithText("Credits").assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
        for (line in LINES) rule.onNodeWithText(line).assertExists()
    }

    /** Children use this game: nothing here may open a browser, so the back button is all that takes a tap. */
    @Test fun nothingButBackCanBeTapped() {
        show()
        rule.onAllNodes(hasClickAction()).assertCountEquals(1)
        rule.onNodeWithContentDescription("Back to Settings").performClick()
        rule.runOnIdle { assertEquals(listOf("tick", "back"), events) }
    }

    @Test fun everythingFits() {
        val failures = mutableListOf<String>()
        for ((width, height) in listOf(320 to 504, 390 to 780, 1024 to 704)) {
            for (scale in listOf(1f, 1.5f, 2f)) {
                show(width, height, scale)
                if (width == 390 && (scale == 1f || scale == 2f) || width == 1024 && scale == 1f) {
                    saveShot("credits-${width}x$height-${scale.toInt()}x.png")
                }
                try {
                    checkFits()
                } catch (failure: AssertionError) {
                    failures += "${width}x$height at $scale: ${failure.message}"
                }
            }
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    /** Only with -e smSettingsShots true: keeps the case on screen for the task's evidence. */
    private fun saveShot(name: String) {
        if (InstrumentationRegistry.getArguments().getString("smSettingsShots") != "true") return
        val shot = rule.captureWindow(rule.onNodeWithTag("credits_viewport"))
        File(rule.activity.cacheDir, name).outputStream().use {
            assertTrue(shot.compress(Bitmap.CompressFormat.PNG, 100, it))
        }
    }

    private fun checkFits() {
        val viewport = rule.onNodeWithTag("credits_viewport").getUnclippedBoundsInRoot()
        val texts = rule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),
            useUnmergedTree = true)
        val count = texts.fetchSemanticsNodes().size
        assertEquals("The title and the four lines", 1 + LINES.size, count)
        val bounds = List(count) { texts[it].getUnclippedBoundsInRoot() } +
            rule.onNodeWithContentDescription("Back to Settings").getUnclippedBoundsInRoot()
        for (i in bounds.indices) for (j in i + 1 until bounds.size) {
            assertTrue("Overlap: ${bounds[i]} / ${bounds[j]}", !overlaps(bounds[i], bounds[j]))
        }
        for (index in 0 until count) {
            scrollTo(texts[index])
            assertFullyContained(texts[index], viewport)
            assertTextFits(texts[index])
        }
    }

    private fun scrollTo(node: SemanticsNodeInteraction) {
        var parent: SemanticsNode? = node.fetchSemanticsNode().parent
        while (parent != null && SemanticsActions.ScrollBy !in parent.config) parent = parent.parent
        if (parent != null) node.performScrollTo()
    }

    private fun overlaps(a: DpRect, b: DpRect) = a.right > b.left + .5.dp && b.right > a.left + .5.dp &&
        a.bottom > b.top + .5.dp && b.bottom > a.top + .5.dp
}
