package com.acp.snakemath.core.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

@Immutable
data class SnakeMathColors(
    val resultScrim: Color = Color(0xFF01140A).copy(alpha = .72f),
    val forest: Color = Color(0xFF023E21),
    val glow: Color = Color(0xFF08502B),
    val homeFruitCenter: Color = Color(0xFF2C8A3C),
    val homeFruitEdge: Color = Color(0xFF14642B),
    val panel: Color = Color(0xFF053F1C),
    val border: Color = Color(0xFF195C20),
    val cream: Color = Color(0xFFF7F2BB),
    /** The card of the shown thing in the shop. */
    val shopSelected: Color = Color(0xFF0A4F2A),
    val shopOwned: Color = Color(0xFFC9D3A0),
    val gold: Color = Color(0xFFF7D548),
    val ink: Color = Color(0xFF03371F),
    val onPrimary: Color = Color(0xFF03481A),
    val lime: Color = Color(0xFFA6DA24),
    val primaryTop: Color = Color(0xFFC1EB43),
    val primaryMiddle: Color = Color(0xFFB1E630),
    val primaryLower: Color = Color(0xFF9EDE1E),
    val primaryBottom: Color = Color(0xFF95DC18),
    val lip: Color = Color(0xFF3C851B),
    val secondaryTop: Color = Color(0xFF1D7A2A),
    val secondaryBottom: Color = Color(0xFF197126),
    val secondaryRing: Color = Color(0xFF50A037),
    val secondaryLip: Color = Color(0xFF0C4A16),
    val titleCreamTop: Color = Color(0xFFFFFBE6),
    val titleCreamBottom: Color = Color(0xFFFDF0B7),
    val titleLimeTop: Color = Color(0xFFCCF151),
    val leaf: Color = Color(0xFF58B437),
    val leafVein: Color = Color(0xFF155E2B),
    val trophyHighlight: Color = Color(0xFFFFE45C),
    val trophyGold: Color = Color(0xFFFCCD20),
    val trophyShade: Color = Color(0xFFF5B10A),
    val boardField: Color = Color(0xFF01411E),
    val boardGrid: Color = Color(0xFF0D5426),
    val boardFrame: Color = Color(0xFF58B437),
    val boardHighlight: Color = Color(0xFF6CBE3B),
    val questionCard: Color = Color(0xFF023814),
    val heart: Color = Color(0xFFF9453E),
    val heartLost: Color = Color(0xFFF7F2BB).copy(alpha = .55f),
    val signOff: Color = Color(0xFF3B7A45),
    val switchOffTrack: Color = Color(0xFF123D22),
    val switchOffBorder: Color = Color(0xFF3F6B3A),
    /** The words and icon of a setting that is off. */
    val offText: Color = Color(0xFF9DB58A),
    /** The edge of the results card's coin line. */
    val coinEdge: Color = Color(0xFFDCA41E),
)
