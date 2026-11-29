package com.acp.snakemath.debug.renderer

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.acp.snakemath.core.model.BoardSize
import com.acp.snakemath.core.ui.theme.SnakeMathTheme
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class RendererInspectionTest {
    @get:Rule val rule = createAndroidComposeRule<RendererInspectionActivity>()

    @Test fun resizingKeepsGridAndControlsRemainReachableAt200PercentText() {
        var width by mutableStateOf(390.dp)
        val density = rule.density.density
        rule.activity.setContent { SnakeMathTheme {
            CompositionLocalProvider(LocalDensity provides Density(density, 2f)) {
                Box(Modifier.width(width).fillMaxHeight()) { RendererInspectionScreen(BoardSize(12, 16)) }
            }
        } }
        rule.onNodeWithTag("profile-tablet").performScrollTo().performClick()
        val original = rule.onNodeWithTag("inspection-board").fetchSemanticsNode().boundsInRoot.width
        rule.runOnIdle { width = 280.dp }
        assertTrue(rule.onNodeWithTag("inspection-board").fetchSemanticsNode().boundsInRoot.width < original)
        rule.onNodeWithTag("profile-tablet").performScrollTo().assertIsSelected()
        for (tag in listOf("play", "reset", "interval-next", "phase-1.0", "speed-960")) {
            rule.onNodeWithTag(tag).performScrollTo().assertIsDisplayed()
        }
    }

    @Test fun exactPhaseResetAndReverseSeekAreReproducible() {
        rule.onNodeWithTag("phase-0.35").performScrollTo().performClick()
        assertEquals(.35f, phase(), 1e-6f)
        rule.onNodeWithTag("interval-next").performScrollTo().performClick()
        rule.onNodeWithTag("interval-previous").performScrollTo().performClick()
        assertEquals(0f, phase(), 1e-6f)
        rule.onNodeWithTag("phase-slider").performScrollTo().performSemanticsAction(SemanticsActions.SetProgress) { it(.75f) }
        assertEquals(.75f, phase(), 1e-6f)
        rule.onNodeWithTag("reset").performScrollTo().performClick()
        assertEquals(0f, phase(), 1e-6f)
    }
    @Test(timeout = 120_000) fun backgroundAndRecreationRequireExplicitPlaybackWithoutCatchUp() {
        try {
            // Off-screen controls need layout/scroll synchronization before freezing the clock.
            rule.mainClock.autoAdvance = true
            rule.onNodeWithTag("scene-next").performClick() // moving first-up scene
            rule.onNodeWithText("First direction: up").assertExists()
            rule.onNodeWithTag("play").performScrollTo()
            rule.mainClock.autoAdvance = false
            rule.onNodeWithTag("play").performClick()
            rule.mainClock.advanceTimeBy(128)
            rule.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
            rule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
            rule.mainClock.advanceTimeBy(16)
            rule.onNodeWithTag("play").assertTextEquals("Play")
            val frozen = phase()
            rule.mainClock.advanceTimeBy(1000)
            assertEquals(frozen, phase(), 1e-6f)
            // Explicit resume must establish a fresh baseline and advance once per display frame.
            repeat(3) {
                rule.mainClock.autoAdvance = true
                rule.onNodeWithTag("reset").performScrollTo().performClick()
                rule.onNodeWithTag("play").performScrollTo()
                rule.mainClock.autoAdvance = false
                rule.onNodeWithTag("play").performClick()
                rule.mainClock.advanceTimeByFrame()
                rule.mainClock.advanceTimeByFrame()
                val baseline = phase()
                rule.mainClock.advanceTimeBy(96)
                assertEquals("Exactly one resumed clock", baseline + .4f, phase(), .025f)
                rule.onNodeWithTag("play").performClick() // Pause.
                rule.mainClock.advanceTimeByFrame()
                val paused = phase()
                rule.mainClock.advanceTimeBy(480)
                assertEquals(paused, phase(), 1e-6f)
            }
            rule.mainClock.autoAdvance = true
            rule.onNodeWithTag("play").performScrollTo()
            rule.mainClock.autoAdvance = false
            rule.onNodeWithTag("play").performClick()
            rule.mainClock.advanceTimeByFrame()
            rule.mainClock.advanceTimeByFrame()
            rule.onNodeWithTag("play").assertTextEquals("Pause")
            // Android recreation/layout is outside MainTestClock; let synchronization drive the new owner.
            rule.mainClock.autoAdvance = true
            rule.activityRule.scenario.recreate()
            rule.onNodeWithTag("play").performScrollTo().assertTextEquals("Play")
        } finally {
            rule.mainClock.autoAdvance = true
        }
    }
    @Test fun selectedSyntheticProfileSurvivesActivityRecreationAndControlsStayReachable() {
        rule.onNodeWithTag("profile-tablet").performScrollTo().performClick()
        rule.onNodeWithTag("profile-tablet").assertIsSelected()
        rule.activityRule.scenario.recreate()
        rule.onNodeWithTag("profile-tablet").performScrollTo().assertIsSelected()
        for (tag in listOf("play", "reset", "interval-next", "phase-1.0", "speed-960", "scene-previous")) {
            rule.onNodeWithTag(tag).performScrollTo().assertIsDisplayed()
        }
    }

    private fun phase() = rule.onNodeWithTag("phase-slider").fetchSemanticsNode()
        .config[SemanticsProperties.ProgressBarRangeInfo].current
}
