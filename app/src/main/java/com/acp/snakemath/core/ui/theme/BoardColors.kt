package com.acp.snakemath.core.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.acp.snakemath.core.model.BoardTheme

/**
 * The colours of the game screen on [theme], from `LOOK` of the surroundings design (T-044). GRASS has the
 * forest colours of every other screen. Cream, gold, hearts and coins are the same on all boards.
 */
fun boardColors(theme: BoardTheme): SnakeMathColors = when (theme) {
    BoardTheme.GRASS -> SnakeMathColors()
    BoardTheme.SNOW -> surroundings(deep = 0x123A5C, panel = 0x11365A, inner = 0x0B2743, border = 0x3B77A6,
        accent = 0xA9E1FF, secondaryTop = 0x2F75A8, secondaryBottom = 0x28669A, ring = 0x7DBDE6,
        secondaryLip = 0x174263, primaryTop = 0xE3F5FF, primaryBottom = 0xA5DBF8, lip = 0x4C8DB5, ink = 0x0C3352,
        dim = 0x051220, off = 0x93AFC6)
    BoardTheme.DESERT -> surroundings(deep = 0x4F2A12, panel = 0x4A260F, inner = 0x351A09, border = 0x8A5423,
        accent = 0xFFC65C, secondaryTop = 0x96592A, secondaryBottom = 0x864C20, ring = 0xCF8C45,
        secondaryLip = 0x4F2A10, primaryTop = 0xFFDE8A, primaryBottom = 0xF7B23C, lip = 0xA8661A, ink = 0x4A2507,
        dim = 0x180B03, off = 0xC2A688)
    BoardTheme.NIGHT -> surroundings(deep = 0x101440, panel = 0x151A4C, inner = 0x0C0F33, border = 0x3B4296,
        accent = 0xB0B8FF, secondaryTop = 0x3D459F, secondaryBottom = 0x343B8E, ring = 0x7C84E0,
        secondaryLip = 0x1B1F5A, primaryTop = 0xCDD2FF, primaryBottom = 0x99A3FF, lip = 0x4B53B0, ink = 0x141845,
        dim = 0x040514, off = 0x9A9DBE)
    BoardTheme.CANDY -> surroundings(deep = 0x42201A, panel = 0x43201B, inner = 0x2F1411, border = 0x8C4A5A,
        accent = 0xFF9CC8, secondaryTop = 0xA63F6B, secondaryBottom = 0x94345E, ring = 0xE07BA6,
        secondaryLip = 0x5A1C38, primaryTop = 0xFFC4DD, primaryBottom = 0xFA8DBB, lip = 0xB04676, ink = 0x5A1236,
        dim = 0x160706, off = 0xBFA0A0)
    BoardTheme.STONE -> surroundings(deep = 0x20272C, panel = 0x2A3238, inner = 0x1C2327, border = 0x5A6870,
        accent = 0xC3D8A8, secondaryTop = 0x56656E, secondaryBottom = 0x4A5861, ring = 0x8D9DA6,
        secondaryLip = 0x2A343A, primaryTop = 0xDDE9D0, primaryBottom = 0xAEC893, lip = 0x647A50, ink = 0x25301E,
        dim = 0x080B0D, off = 0x9AA5A8)
}

private fun surroundings(deep: Int, panel: Int, inner: Int, border: Int, accent: Int, secondaryTop: Int,
    secondaryBottom: Int, ring: Int, secondaryLip: Int, primaryTop: Int, primaryBottom: Int, lip: Int, ink: Int,
    dim: Int, off: Int): SnakeMathColors {
    fun solid(rgb: Int) = Color(0xFF000000.toInt() or rgb)
    val top = solid(primaryTop)
    val bottom = solid(primaryBottom)
    return SnakeMathColors(forest = solid(deep), panel = solid(panel), questionCard = solid(inner),
        border = solid(border), lime = solid(accent), secondaryTop = solid(secondaryTop),
        secondaryBottom = solid(secondaryBottom), secondaryRing = solid(ring),
        secondaryLip = solid(secondaryLip), primaryTop = top,
        // The stops between, at the same places as on the forest's button.
        primaryMiddle = lerp(top, bottom, .4f), primaryLower = lerp(top, bottom, .75f), primaryBottom = bottom,
        lip = solid(lip), onPrimary = solid(ink), resultScrim = solid(dim).copy(alpha = .7f), offText = solid(off))
}
