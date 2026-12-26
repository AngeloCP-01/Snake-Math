package com.acp.snakemath.core.ui.components

import androidx.activity.compose.setContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import com.acp.snakemath.app.MainActivity
import com.acp.snakemath.core.ui.theme.SnakeMathTheme
import com.acp.snakemath.feature.home.HomeScreen
import com.acp.snakemath.feature.home.HomeUiState
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class HomeComponentsTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    @Test fun settingsHasMinimumWidthAndVisibleCreamIcon() {
        showHome()
        val button = rule.onNodeWithText("SETTINGS")
        button.assertWidthIsAtLeast(136.dp).assertHeightIsAtLeast(48.dp)
        val gear = rule.onNodeWithTag("settings_gear", useUnmergedTree = true)
        gear.assertWidthIsEqualTo(26.dp).assertHeightIsEqualTo(26.dp)
        val pixels = gear.captureToImage().toPixelMap()
        assertTrue("Settings must draw its cream gear", (0 until pixels.width).any { x ->
            (0 until pixels.height).any { y -> pixels[x, y].run { red > .8f && green > .8f && blue > .5f } }
        })
        assertTrue("Gear must retain a dark central opening", pixels[pixels.width / 2, pixels.height / 2].red < .3f)
    }

    @Test fun eachModeDrawsAGoldTrophy() {
        showHome()
        for (mode in listOf("classic", "mdas")) {
            val pixels = rule.onNodeWithTag("mode_trophy_$mode", useUnmergedTree = true).captureToImage().toPixelMap()
            assertTrue("The $mode card must draw a gold trophy", (0 until pixels.width).any { x ->
                (0 until pixels.height).any { y -> pixels[x, y].run { red > .8f && green > .5f && blue < .5f } }
            })
        }
    }

    @Test fun playFaceSinksWhenItsCardIsPressed() {
        showHome()
        val card = rule.onNodeWithTag("mode_card_classic")
        val face = rule.onNodeWithTag("mode_face_classic", useUnmergedTree = true)
        val rest = face.captureToImage().toPixelMap()
        card.performTouchInput { down(Offset(width * .15f, height * .5f)) }
        try {
            rule.mainClock.advanceTimeBy(300)
            val pressed = face.captureToImage().toPixelMap()
            val x = rest.width / 2
            val y = rest.height - with(rule.density) { 4.dp.roundToPx() }
            assertTrue("The bright face must cover the lip when pressed", pressed[x, y].green > rest[x, y].green + .2f)
        } finally {
            card.performTouchInput { cancel() }
        }
    }

    private fun showHome() {
        rule.runOnUiThread {
            rule.activity.setContent { SnakeMathTheme { HomeScreen(HomeUiState(120, 340), {}, {}, {}, {}) } }
        }
    }
}
