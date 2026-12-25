package com.acp.snakemath.core.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.acp.snakemath.core.model.BoardTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The colours of the game screen on each board, from `LOOK` of the surroundings design (T-044). */
class BoardColorsTest {
    private val others = BoardTheme.entries - BoardTheme.GRASS

    private fun contrast(text: Color, under: Color): Float {
        val (a, b) = text.luminance() to under.luminance()
        return (maxOf(a, b) + .05f) / (minOf(a, b) + .05f)
    }

    private fun pairs(colors: SnakeMathColors) = with(colors) {
        listOf("cream" to cream, "gold" to gold, "accent" to lime, "off" to offText).flatMap { (name, text) ->
            listOf("$name on panel" to contrast(text, panel), "$name on card" to contrast(text, questionCard))
        } + listOf("ink on top" to primaryTop, "ink on middle" to primaryMiddle, "ink on lower" to primaryLower,
            "ink on bottom" to primaryBottom).map { (name, under) -> name to contrast(onPrimary, under) }
    }

    @Test fun grassKeepsTheForestColoursExactly() {
        assertEquals(SnakeMathColors(), boardColors(BoardTheme.GRASS))
        // Only recorded: GRASS is not changed.
        println("GRASS " + pairs(boardColors(BoardTheme.GRASS)).joinToString { "${it.first} ${it.second}" })
    }

    @Test fun eachBoardHasTheColoursOfTheDesign() {
        data class Look(val deep: Long, val panel: Long, val inner: Long, val border: Long, val accent: Long,
            val top: Long, val bottom: Long, val ring: Long, val lipUnder: Long, val primaryTop: Long,
            val primaryBottom: Long, val lip: Long, val ink: Long, val dim: Long)
        val design = mapOf(
            BoardTheme.SNOW to Look(0x123A5C, 0x11365A, 0x0B2743, 0x3B77A6, 0xA9E1FF, 0x2F75A8, 0x28669A,
                0x7DBDE6, 0x174263, 0xE3F5FF, 0xA5DBF8, 0x4C8DB5, 0x0C3352, 0x051220),
            BoardTheme.DESERT to Look(0x4F2A12, 0x4A260F, 0x351A09, 0x8A5423, 0xFFC65C, 0x96592A, 0x864C20,
                0xCF8C45, 0x4F2A10, 0xFFDE8A, 0xF7B23C, 0xA8661A, 0x4A2507, 0x180B03),
            BoardTheme.NIGHT to Look(0x101440, 0x151A4C, 0x0C0F33, 0x3B4296, 0xB0B8FF, 0x3D459F, 0x343B8E,
                0x7C84E0, 0x1B1F5A, 0xCDD2FF, 0x99A3FF, 0x4B53B0, 0x141845, 0x040514),
            BoardTheme.CANDY to Look(0x42201A, 0x43201B, 0x2F1411, 0x8C4A5A, 0xFF9CC8, 0xA63F6B, 0x94345E,
                0xE07BA6, 0x5A1C38, 0xFFC4DD, 0xFA8DBB, 0xB04676, 0x5A1236, 0x160706),
            BoardTheme.STONE to Look(0x20272C, 0x2A3238, 0x1C2327, 0x5A6870, 0xC3D8A8, 0x56656E, 0x4A5861,
                0x8D9DA6, 0x2A343A, 0xDDE9D0, 0xAEC893, 0x647A50, 0x25301E, 0x080B0D))
        for ((theme, look) in design) {
            fun solid(rgb: Long) = Color(0xFF000000 or rgb)
            with(boardColors(theme)) {
                assertEquals("$theme deep", solid(look.deep), forest)
                assertEquals("$theme panel", solid(look.panel), panel)
                assertEquals("$theme card", solid(look.inner), questionCard)
                assertEquals("$theme border", solid(look.border), border)
                assertEquals("$theme accent", solid(look.accent), lime)
                assertEquals("$theme button top", solid(look.top), secondaryTop)
                assertEquals("$theme button bottom", solid(look.bottom), secondaryBottom)
                assertEquals("$theme ring", solid(look.ring), secondaryRing)
                assertEquals("$theme button lip", solid(look.lipUnder), secondaryLip)
                assertEquals("$theme primary top", solid(look.primaryTop), primaryTop)
                assertEquals("$theme primary bottom", solid(look.primaryBottom), primaryBottom)
                assertEquals("$theme lip", solid(look.lip), lip)
                assertEquals("$theme ink", solid(look.ink), onPrimary)
                assertEquals("$theme dim", solid(look.dim).copy(alpha = .7f), resultScrim)
                // The two middle stops of the large button lie between its top and bottom.
                for (middle in listOf(primaryMiddle, primaryLower)) {
                    assertTrue("$theme middle", middle.luminance() <= primaryTop.luminance() &&
                        middle.luminance() >= primaryBottom.luminance())
                }
            }
        }
    }

    @Test fun creamGoldHeartsAndCoinsStay() {
        val grass = SnakeMathColors()
        for (theme in others) with(boardColors(theme)) {
            assertEquals(grass.cream, cream)
            assertEquals(grass.gold, gold)
            assertEquals(grass.heart, heart)
            assertEquals(grass.heartLost, heartLost)
            assertEquals(grass.coinEdge, coinEdge)
            assertEquals(grass.titleCreamBottom, titleCreamBottom)
        }
    }

    @Test fun textReadsOnEveryBoard() {
        val failures = others.flatMap { theme ->
            pairs(boardColors(theme)).filter { it.second < 4.5f }.map { "$theme ${it.first}: ${it.second}" }
        }
        assertTrue(failures.joinToString(), failures.isEmpty())
    }

    /** A switch that is off must not look like one that is on, nor like plain text. */
    @Test fun offTextIsAMutedToneOfItsOwn() {
        for (theme in others) with(boardColors(theme)) {
            assertNotEquals("$theme", SnakeMathColors().offText, offText)
            assertTrue("$theme dimmer than cream", offText.luminance() < cream.luminance() * .6f)
            assertNotEquals("$theme", lime, offText)
        }
    }
}
