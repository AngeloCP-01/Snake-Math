package com.acp.snakemath.feature.settings

import android.graphics.Bitmap
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.test.platform.app.InstrumentationRegistry
import com.acp.snakemath.app.MainActivity
import com.acp.snakemath.core.model.GameSettings
import com.acp.snakemath.core.ui.components.LocalTapSound
import com.acp.snakemath.core.ui.theme.SnakeMathTheme
import com.acp.snakemath.feature.home.assertFullyContained
import com.acp.snakemath.feature.home.assertTextFits
import com.acp.snakemath.testutil.captureWindow
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class SettingsScreenTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private val events = mutableListOf<String>()
    private var shown = 0

    private val isSwitch = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch)
    private val saveFailedText = "Could not save. Your choices last until you close the app."
    private val tip = "No sound? Check your phone's volume."

    private val cards = listOf(
        Card("SOUND", "Sound", "Bites, wins and taps"),
        Card("MUSIC", "Music", "A tune while you play"),
        Card("VIBRATION", "Vibration", "A short buzz as you eat"))

    private fun card(card: Card) = rule.onNode(isSwitch and hasContentDescription("${card.spoken}, ${card.help}"))

    private fun show(state: SettingsUiState, width: Int? = null, height: Int = 0, scale: Float = 1f) {
        val case = ++shown
        rule.activity.setContent {
            val screen = @Composable {
                CompositionLocalProvider(LocalTapSound provides { events += "tick"; Unit }) {
                    SnakeMathTheme {
                        SettingsScreen(state, { events += "sound $it" }, { events += "music $it" },
                            { events += "vibration $it" }, { events += "credits" }, { events += "home" })
                    }
                }
            }
            // Each case starts fresh: without the key a case would keep the last one's scroll position.
            key(case) {
                if (width == null) screen() else CompositionLocalProvider(LocalDensity provides Density(1f, scale)) {
                    Box(Modifier.requiredSize(width.dp, height.dp).testTag("settings_viewport")
                        .consumeWindowInsets(WindowInsets.safeDrawing)) { screen() }
                }
            }
        }
        rule.waitForIdle()
    }

    @Test fun eachCardIsOneSwitchThatChangesWithATapAnywhereOnIt() {
        show(SettingsUiState(GameSettings(sound = true, music = false, vibration = false)), 390, 780)
        rule.onAllNodes(isSwitch).assertCountEquals(3)
        for ((card, value, call) in listOf(Triple(cards[0], true, "sound false"),
            Triple(cards[1], false, "music true"), Triple(cards[2], false, "vibration true"))) {
            val node = card(card)
            node.assertHeightIsAtLeast(48.dp)
            if (value) node.assertIsOn() else node.assertIsOff()
            // The icon, the middle and the switch are all the same switch.
            val places: List<TouchInjectionScope.() -> Offset> =
                listOf({ Offset(30f, centerY) }, { center }, { Offset(width - 30f, centerY) })
            for (place in places) {
                events.clear()
                node.performTouchInput { click(place()) }
                rule.runOnIdle { assertEquals(listOf(call, "tick"), events) }
            }
        }
    }

    @Test fun cardsShowTheirWordsAndOnOrOff() {
        show(SettingsUiState(GameSettings(sound = true, music = false, vibration = false)))
        for (card in cards) {
            rule.onNodeWithText(card.title, useUnmergedTree = true).assertIsDisplayed()
            rule.onNodeWithText(card.help, useUnmergedTree = true).assertIsDisplayed()
        }
        rule.onAllNodesWithText("ON", useUnmergedTree = true).assertCountEquals(1)
        rule.onAllNodesWithText("OFF", useUnmergedTree = true).assertCountEquals(2)
        rule.onNodeWithText(tip).assertIsDisplayed()
    }

    @Test fun iconsPictureAndOnOffAreSilent() {
        show(SettingsUiState())
        for (card in cards) {
            // The description is all that is read; the switch role adds on or off.
            card(card).assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Text))
                .assert(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription,
                    listOf("${card.spoken}, ${card.help}")))
        }
        rule.onNodeWithTag("settings_picture")
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.ContentDescription))
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Text))
    }

    @Test fun turningSoundOnTicks() {
        show(SettingsUiState(GameSettings(sound = false)))
        card(cards[0]).performClick()
        rule.runOnIdle { assertEquals(listOf("sound true", "tick"), events) }
    }

    @Test fun missingVibratorShowsNoSwitch() {
        show(SettingsUiState(vibrationAvailable = false))
        rule.onAllNodes(isSwitch).assertCountEquals(2)
        rule.onNodeWithText("VIBRATION").assertIsDisplayed()
        rule.onNodeWithText("This device cannot vibrate.").assertIsDisplayed()
        rule.onNodeWithText("A short buzz as you eat", useUnmergedTree = true).assertDoesNotExist()
        rule.onAllNodesWithText("ON", useUnmergedTree = true).assertCountEquals(2)
        rule.onAllNodesWithText("OFF", useUnmergedTree = true).assertCountEquals(0)
    }

    @Test fun failedSaveIsAnnounced() {
        show(SettingsUiState(saveFailed = true))
        rule.onNodeWithText(saveFailedText)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
        show(SettingsUiState())
        rule.onNodeWithText(saveFailedText).assertDoesNotExist()
    }

    @Test fun titleIsAHeadingAndBackWorks() {
        show(SettingsUiState())
        rule.onNodeWithText("SETTINGS").assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
        rule.onAllNodesWithContentDescription("Back to Home").assertCountEquals(1)
        rule.onNodeWithContentDescription("Back to Home").performClick()
        rule.runOnIdle { assertEquals(listOf("tick", "home"), events) }
    }

    @Test fun creditsButtonOpensTheCredits() {
        show(SettingsUiState())
        val button = rule.onNode(hasText("CREDITS") and hasClickAction())
        button.assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .assertHeightIsAtLeast(48.dp)
        button.performScrollTo().performClick()
        rule.runOnIdle { assertEquals(listOf("tick", "credits"), events) }
    }

    @Test fun thePictureGoesBeforeTheScreenScrolls() {
        show(SettingsUiState(), 390, 780)
        rule.onNodeWithTag("settings_picture").assertIsDisplayed()
        assertFalse(scrolls())
        // The small phone: no room for the picture, and still no need to scroll.
        show(SettingsUiState(), 320, 544)
        rule.onNodeWithTag("settings_picture").assertIsNotDisplayed()
        assertFalse(scrolls())
        show(SettingsUiState(), 320, 544, 2f)
        rule.onNodeWithTag("settings_picture").assertIsNotDisplayed()
        assertTrue(scrolls())
    }

    @Test fun aWideScreenHasThePictureLeftOfTheSettings() {
        show(SettingsUiState(), 1024, 704)
        val picture = rule.onNodeWithTag("settings_picture").getUnclippedBoundsInRoot()
        for (card in cards) {
            val bounds = card(card).getUnclippedBoundsInRoot()
            assertTrue("$picture / $bounds", picture.right < bounds.left)
        }
        assertTrue("$picture", picture.height > 300.dp)
    }

    private fun scrolls(): Boolean {
        val range = rule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))
            .fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange]
        return range.maxValue() > 0f
    }

    @Test fun everythingFits() {
        val states = mapOf(
            "all on" to SettingsUiState(GameSettings(vibration = true)),
            "all off" to SettingsUiState(GameSettings(sound = false, music = false, vibration = false)),
            "no vibrator" to SettingsUiState(vibrationAvailable = false),
            "failed save" to SettingsUiState(saveFailed = true))
        val failures = mutableListOf<String>()
        for ((width, height) in listOf(320 to 504, 320 to 544, 360 to 640, 390 to 780, 411 to 866, 1024 to 704,
            1280 to 752)) {
            for (scale in listOf(1f, 1.3f, 1.5f, 2f)) for ((name, state) in states) {
                show(state, width, height, scale)
                val case = "${width}x$height at $scale, $name"
                if (name == "all on" && (width == 390 && scale == 2f || width == 1024 && scale == 1f)) {
                    saveShot("settings-${width}x$height-${scale.toInt()}x.png")
                }
                try {
                    checkFits(state, needsNoScroll = scale == 1f && !(width == 320 && state.saveFailed))
                } catch (failure: AssertionError) {
                    failures += "$case: ${failure.message}"
                }
            }
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    /** Only with -e smSettingsShots true: keeps the case on screen for the task's evidence. */
    private fun saveShot(name: String) {
        if (InstrumentationRegistry.getArguments().getString("smSettingsShots") != "true") return
        val shot = rule.captureWindow(rule.onNodeWithTag("settings_viewport"))
        File(rule.activity.cacheDir, name).outputStream().use {
            assertTrue(shot.compress(Bitmap.CompressFormat.PNG, 100, it))
        }
    }

    private fun checkFits(state: SettingsUiState, needsNoScroll: Boolean) {
        val viewport = rule.onNodeWithTag("settings_viewport").getUnclippedBoundsInRoot()
        val texts = rule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),
            useUnmergedTree = true)
        val switches = rule.onAllNodes(isSwitch)
        val textCount = texts.fetchSemanticsNodes().size
        val switchCount = switches.fetchSemanticsNodes().size
        val switchTotal = if (state.vibrationAvailable) 3 else 2
        assertEquals(switchTotal, switchCount)
        // Title, three cards of two, ON or OFF on each switch, the tip, CREDITS and any save message.
        assertEquals(9 + switchTotal + if (state.saveFailed) 1 else 0, textCount)

        // Positions are compared at one scroll position, before anything scrolls.
        val textBounds = List(textCount) { texts[it].getUnclippedBoundsInRoot() }
        val switchBounds = List(switchCount) { switches[it].getUnclippedBoundsInRoot() }
        val back = rule.onNodeWithContentDescription("Back to Home").getUnclippedBoundsInRoot()
        val credits = rule.onNode(hasText("CREDITS") and hasClickAction())
        val creditsBounds = credits.getUnclippedBoundsInRoot()
        val creditsText = rule.onNodeWithText("CREDITS", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertDisjoint(textBounds + back)
        assertDisjoint(switchBounds + back + creditsBounds)
        for (text in textBounds) {
            val card = switchBounds.singleOrNull { overlaps(it, text) } ?: continue
            assertTrue("Text $text leaves its card $card", text.top >= card.top - .5.dp &&
                text.bottom <= card.bottom + .5.dp && text.left >= card.left - .5.dp &&
                text.right <= card.right + .5.dp)
        }
        // The switch picture is 60 wide at the card's end; names and descriptions stay clear of it.
        for (words in cards.flatMap { listOf(it.title, it.help) }) {
            val nodes = rule.onAllNodesWithText(words, useUnmergedTree = true)
            if (nodes.fetchSemanticsNodes().isEmpty()) continue
            val text = nodes[0].getUnclippedBoundsInRoot()
            val card = switchBounds.singleOrNull { overlaps(it, text) } ?: continue
            assertTrue("$words runs into the switch of $card", text.right <= card.right - 70.dp + .5.dp)
        }
        // The Credits button may be scrolled to; the rest of the screen must not need it.
        if (needsNoScroll) (textBounds + switchBounds - creditsText).forEach {
            assertTrue("Needs scrolling: $it in $viewport", it.bottom <= viewport.bottom + .5.dp)
        }
        assertTrue("Back is ${back.height}", back.height >= 48.dp)
        assertTrue("CREDITS is ${creditsBounds.height}", creditsBounds.height >= 48.dp)
        switchBounds.forEach { assertTrue("A card is ${it.height}", it.height >= 48.dp) }

        for (index in 0 until textCount) {
            scrollTo(texts[index])
            assertFullyContained(texts[index], viewport)
            assertWordsWhole(texts[index])
        }
        for (index in 0 until switchCount) {
            scrollTo(switches[index])
            assertFullyContained(switches[index], viewport)
        }
        scrollTo(credits)
        assertFullyContained(credits, viewport)
    }

    /** Nothing is cut, and no line ends inside a word. */
    private fun assertWordsWhole(node: SemanticsNodeInteraction) {
        val layouts = mutableListOf<TextLayoutResult>()
        node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        val layout = layouts.single()
        val words = layout.layoutInput.text.text
        // The header shrinks itself, which a second measure does not repeat; the rest is measured again.
        if (words == "SETTINGS") {
            assertFalse("SETTINGS is cut", layout.hasVisualOverflow)
            assertEquals(1, layout.lineCount)
        } else assertTextFits(node)
        for (line in 0 until layout.lineCount - 1) {
            val end = layout.getLineEnd(line)
            assertTrue("\"$words\" breaks inside a word", words[end - 1].isWhitespace())
        }
    }

    private fun scrollTo(node: SemanticsNodeInteraction) {
        var parent: SemanticsNode? = node.fetchSemanticsNode().parent
        while (parent != null && SemanticsActions.ScrollBy !in parent.config) parent = parent.parent
        if (parent != null) node.performScrollTo()
    }

    private fun overlaps(a: DpRect, b: DpRect) = a.right > b.left + .5.dp && b.right > a.left + .5.dp &&
        a.bottom > b.top + .5.dp && b.bottom > a.top + .5.dp

    private fun assertDisjoint(bounds: List<DpRect>) {
        for (i in bounds.indices) for (j in i + 1 until bounds.size) {
            assertTrue("Overlap: ${bounds[i]} / ${bounds[j]}", !overlaps(bounds[i], bounds[j]))
        }
    }

    private data class Card(val title: String, val spoken: String, val help: String)
}
