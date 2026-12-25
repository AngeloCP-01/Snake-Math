package com.acp.snakemath.core.ui.drawing

import com.acp.snakemath.core.model.SnakeSkin
import com.acp.snakemath.core.ui.theme.GameDrawingTokens as Tokens
import com.acp.snakemath.core.ui.theme.GrassTokens
import org.junit.Assert.*
import org.junit.Test

class SkinLookTest {
    private fun argb(rgb: Long) = (0xFF000000L or rgb).toInt()

    @Test fun leafyIsTheAppsOwnSnake() {
        val leafy = SkinLook.of(SnakeSkin.LEAFY)
        assertArrayEquals(Tokens.ribbonColors, leafy.ribbons)
        assertEquals(Tokens.SNAKE_BASE, leafy.base)
        assertEquals(GrassTokens.jaw[0], leafy.line)
        assertTrue(leafy.sprites.isEmpty())
    }

    @Test fun eachOtherSkinRunsFromItsEdgeColourToItsMiddleColour() {
        // Edge, middle, base and line, from the design's SKINS.
        val designed = mapOf(
            SnakeSkin.BERRY to listOf(0x1C58A0L, 0x4F9DECL, 0x2A71C2L, 0x0D2F5CL),
            SnakeSkin.TIGER to listOf(0xC7650CL, 0xFAA540L, 0xE07A15L, 0x4A2204L),
            SnakeSkin.LOLLY to listOf(0xD2457DL, 0xF98DBBL, 0xE65B93L, 0x6E1B3EL),
            SnakeSkin.CORAL to listOf(0xA01C22L, 0xE34E46L, 0xBE282BL, 0x3C0709L),
            SnakeSkin.GALAXY to listOf(0x2A1760L, 0x5838B0L, 0x38217CL, 0x120833L),
        )
        for ((skin, colours) in designed) {
            val look = SkinLook.of(skin)
            val (edge, middle, base, line) = colours.map(::argb)
            assertEquals("$skin", Tokens.RIBBONS, look.ribbons.size)
            assertEquals("$skin edge", edge, look.ribbons.first())
            assertEquals("$skin other edge", edge, look.ribbons.last())
            assertEquals("$skin middle", middle, look.ribbons[Tokens.RIBBONS / 2])
            assertEquals("$skin base", base, look.base)
            assertEquals("$skin line", line, look.line)
            assertTrue("$skin has marks", look.sprites.isNotEmpty() && look.spacing > 0f)
        }
        assertEquals(listOf(.85f, .44f, .5f, 1.25f, .34f), designed.keys.map { SkinLook.of(it).spacing })
    }
}
