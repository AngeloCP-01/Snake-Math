package com.acp.snakemath.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.acp.snakemath.R
import com.acp.snakemath.core.ui.components.*
import com.acp.snakemath.core.ui.drawing.Fruit
import com.acp.snakemath.core.ui.theme.HomeCardDimens
import com.acp.snakemath.core.ui.theme.HomeDimens
import com.acp.snakemath.core.ui.theme.SnakeMathTheme

/** The whole card starts the mode. The info button opens its own dialog. */
@Composable
internal fun HomeModeCard(mdas: Boolean, score: Int?, loading: Boolean, size: HomeCardDimens,
    infoFocus: FocusRequester, onStart: () -> Unit, onInfo: () -> Unit) {
    val dims = SnakeMathTheme.dimens
    val colors = SnakeMathTheme.colors
    val type = SnakeMathTheme.typography
    val mode = if (mdas) "mdas" else "classic"
    val nameStyle = when (size) {
        HomeDimens.small -> type.homeModeNameSmall
        HomeDimens.tablet -> type.homeModeNameWide
        else -> type.homeModeName
    }
    val scoreStyle = if (size == HomeDimens.small) type.homeModeScoreSmall else type.homeModeScore
    val best = stringResource(if (mdas) R.string.mdas_best else R.string.classic_best)
    val spokenScore = when {
        loading -> stringResource(R.string.score_loading, best)
        score != null -> stringResource(R.string.score_description, best, score)
        else -> stringResource(R.string.score_unavailable, best)
    }
    val start = stringResource(if (mdas) R.string.play_mdas else R.string.play_classic)
    val description = stringResource(R.string.home_mode_description, start, spokenScore)
    val shape = RoundedCornerShape(size.radius)
    val interactions = remember { MutableInteractionSource() }
    val focused by interactions.collectIsFocusedAsState()
    Row(Modifier.fillMaxWidth().height(size.height).testTag("mode_card_$mode")
        .cardShadow(shape).background(colors.panel, shape)
        .border(dims.border, if (focused) colors.cream else colors.border, shape)
        .semantics { contentDescription = description }
        .clickable(interactions, indication = null, role = Role.Button, onClick = withTapSound(onStart))
        .padding(horizontal = size.sides), verticalAlignment = Alignment.CenterVertically) {
        ModeFruitTile(mdas, mode, size)
        Spacer(Modifier.width(size.innerGap))
        Column(Modifier.weight(1f).clearAndSetSemantics {}) {
            ModeLine(stringResource(if (mdas) R.string.home_mode_math_title else R.string.home_mode_classic_title),
                nameStyle.copy(color = colors.cream), size.nameLine)
            ModeLine(stringResource(if (mdas) R.string.home_mode_fruits_title else R.string.home_mode_apple_title),
                nameStyle.copy(color = colors.lime), size.nameLine)
            Spacer(Modifier.height(size.scoreTop))
            Row(Modifier.height(size.scoreLine), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(HomeDimens.trophyGap)) {
                Trophy(Modifier.size(size.trophy).testTag("mode_trophy_$mode"))
                if (!loading) {
                    ModeLine(score?.toString() ?: stringResource(R.string.unavailable_value),
                        scoreStyle.copy(color = colors.gold), size.scoreLine)
                }
            }
        }
        Spacer(Modifier.width(size.innerGap - 4.dp))
        EntryInfoButton(stringResource(if (mdas) R.string.about_mdas else R.string.about_classic), onInfo,
            Modifier.focusRequester(infoFocus))
        Spacer(Modifier.width(size.innerGap - 8.dp))
        RaisedPrimaryFace(Modifier.size(size.play).testTag("mode_face_$mode"), interactions) { face ->
            Box(face, contentAlignment = Alignment.Center) { PlayIcon(Modifier.size(HomeDimens.playIcon)) }
        }
    }
}

/** One line of capitals or digits, [line] high. Large system text grows it until the letters fill the line. */
@Composable
private fun ModeLine(text: String, style: TextStyle, line: Dp) {
    val tallest = with(LocalDensity.current) { (line * LETTERS_PER_LINE).toSp() }
    val fontSize = if (style.fontSize.value > tallest.value) tallest else style.fontSize
    BasicText(text, Modifier.lineBox(line), style = style.copy(fontSize = fontSize), maxLines = 1,
        softWrap = false, autoSize = TextAutoSize.StepBased(8.sp, fontSize, .5.sp))
}

/** Capitals are about .65 of the font size, so letters of this size still leave a gap between two lines. */
private const val LETTERS_PER_LINE = 1.15f

@Composable
private fun ModeFruitTile(mdas: Boolean, mode: String, size: HomeCardDimens) {
    val colors = SnakeMathTheme.colors
    val shape = RoundedCornerShape(size.tileRadius)
    Box(Modifier.size(size.tile).testTag("mode_fruit_$mode")
        .background(Brush.radialGradient(listOf(colors.homeFruitCenter, colors.homeFruitEdge)), shape)
        .border(HomeDimens.tileFrame, colors.leaf, shape), contentAlignment = Alignment.Center) {
        if (mdas) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                FruitIcon(Fruit.ORANGE, size.fruit)
                Row {
                    FruitIcon(Fruit.GUAVA, size.guava)
                    FruitIcon(Fruit.APPLE, size.fruit)
                }
            }
        } else FruitIcon(Fruit.APPLE, size.apple)
    }
}
