package com.acp.snakemath.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.acp.snakemath.R
import com.acp.snakemath.core.model.BoardTheme
import com.acp.snakemath.core.model.SnakeSkin
import com.acp.snakemath.core.ui.drawing.BoardLook
import com.acp.snakemath.core.ui.drawing.BoardPicture
import com.acp.snakemath.core.ui.drawing.LocalStillBoardObserver
import com.acp.snakemath.core.ui.drawing.PictureScene
import com.acp.snakemath.core.ui.theme.SnakeMathTheme

/** The sizes of a card over a stopped round, on a phone or on a short one. */
internal class RoundCardLook(val tight: Boolean, val margin: Dp, val padding: Dp, val gap: Dp,
    val title: TextStyle, val chipSides: Dp, val chipEnds: Dp, val scoresEnds: Dp, val score: TextStyle,
    val best: TextStyle, val winTrophy: Dp, val primary: Dp, val secondary: Dp)

@Composable
private fun roundCardLook(tight: Boolean): RoundCardLook {
    val type = SnakeMathTheme.typography
    return if (tight) RoundCardLook(true, 0.dp, 12.dp, 8.dp, type.cardTitleTight, 14.dp, 2.dp, 4.dp,
        type.cardScoreTight, type.cardBestTight, 56.dp, 56.dp, 52.dp)
    else RoundCardLook(false, 4.dp, 16.dp, 12.dp, type.cardTitle, 16.dp, 5.dp, 10.dp, type.cardScore,
        type.cardBest, 72.dp, 60.dp, 54.dp)
}

/** What a card that is too tall leaves out first, and what only after that. */
private enum class Droppable { DECORATION, LAST }

/** Left out of a [RoundCard] that would not fit with it. Only for a direct part of the card. */
internal fun Modifier.droppable(): Modifier = layoutId(Droppable.DECORATION)

/** Left out only of a card that is still too tall without its [droppable] parts. */
internal fun Modifier.droppableLast(): Modifier = layoutId(Droppable.LAST)

/**
 * A card over a stopped round, with [title] as its name for TalkBack. [win] gives it the gold edge. When
 * it is too tall, its droppable parts are left out, the ones marked last only if need be, and after that
 * it scrolls.
 */
@Composable
internal fun RoundCard(title: String, win: Boolean, modifier: Modifier = Modifier,
    content: @Composable (RoundCardLook) -> Unit) {
    val colors = SnakeMathTheme.colors
    val dims = SnakeMathTheme.dimens
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val look = roundCardLook(maxHeight < dims.roundCardTightHeight)
        val edge = if (win) dims.roundCardWinBorder else dims.border
        val inset = look.padding + edge
        val limit = maxHeight - inset * 2
        val shape = RoundedCornerShape(dims.roundCardRadius)
        Box(Modifier.padding(horizontal = look.margin).widthIn(max = dims.gameOverlayWidth).fillMaxWidth()
            .testTag("round_card").cardShadow(shape).background(colors.panel, shape)
            .border(edge, if (win) colors.gold else colors.border, shape).clip(shape)
            .semantics { paneTitle = title }.verticalScroll(rememberScrollState()).padding(inset)) {
            FittedColumn(limit, look.gap) { content(look) }
        }
    }
}

/** A centred column. While it is taller than [limit], the parts marked droppable are left unplaced. */
@Composable
private fun FittedColumn(limit: Dp, gap: Dp, content: @Composable () -> Unit) {
    Layout(content, Modifier.fillMaxWidth()) { measurables, constraints ->
        val free = constraints.copy(minWidth = 0, minHeight = 0, maxHeight = Constraints.Infinity)
        val parts = measurables.map { (it.layoutId as? Droppable) to it.measure(free) }
        val space = gap.roundToPx()
        fun height(of: List<Pair<Droppable?, Placeable>>) =
            of.sumOf { it.second.height } + space * (of.size - 1).coerceAtLeast(0)
        var shown = parts
        for (drop in Droppable.entries) {
            if (height(shown) <= limit.roundToPx()) break
            shown = shown.filterNot { it.first == drop }
        }
        layout(constraints.maxWidth, height(shown)) {
            var top = 0
            for ((_, part) in shown) {
                part.placeRelative((constraints.maxWidth - part.width) / 2, top)
                top += part.height + space
            }
        }
    }
}

@Composable
internal fun TextStyle.lineDp(): Dp = with(LocalDensity.current) { lineHeight.toDp() }

/** One centred line of the style's line height, which shrinks rather than wraps. */
@Composable
internal fun CardLine(text: AnnotatedString, style: TextStyle, modifier: Modifier = Modifier,
    smallest: TextUnit = 8.sp) {
    BasicText(text, modifier.lineBox(style.lineDp()), style = style.copy(textAlign = TextAlign.Center),
        maxLines = 1, softWrap = false, autoSize = TextAutoSize.StepBased(smallest, style.fontSize, 1.sp))
}

/** A number or word beside an icon, as wide as its text. It gets the row's height and shrinks sideways. */
@Composable
internal fun RowScope.CardValue(text: String, style: TextStyle) {
    BasicText(text, Modifier.weight(1f, fill = false).wrapContentHeight(unbounded = true), style = style,
        maxLines = 1, softWrap = false, autoSize = TextAutoSize.StepBased(8.sp, style.fontSize, 1.sp))
}

@Composable
internal fun CardTitle(title: String, win: Boolean, look: RoundCardLook) {
    val colors = SnakeMathTheme.colors
    CardLine(AnnotatedString(title), look.title.copy(color = if (win) colors.gold else colors.cream),
        smallest = 12.sp)
}

/** The mode's name, its second word in lime, and the level if the mode has one. */
@Composable
internal fun CardModeChip(mode: String, level: String?, look: RoundCardLook) {
    val colors = SnakeMathTheme.colors
    val dims = SnakeMathTheme.dimens
    val style = SnakeMathTheme.typography.cardChip
    val words = level?.let { stringResource(R.string.mdas_mode_level, mode, it) } ?: mode
    Box(Modifier.background(colors.questionCard, CircleShape).border(dims.border, colors.border, CircleShape)
        .padding(horizontal = look.chipSides + dims.border, vertical = look.chipEnds + dims.border)) {
        BasicText(buildAnnotatedString {
            val second = mode.substringAfter(' ')
            append(words.substringBefore(second))
            withStyle(SpanStyle(color = colors.lime)) { append(second) }
            append(words.substringAfter(second))
        }, Modifier.height(style.lineDp()).wrapContentHeight(unbounded = true),
            style = style.copy(color = colors.cream), maxLines = 1, softWrap = false,
            autoSize = TextAutoSize.StepBased(8.sp, style.fontSize, 1.sp))
    }
}

/** The box with two columns side by side, each a [CardColumn]. */
@Composable
internal fun CardScores(look: RoundCardLook, first: @Composable (Modifier) -> Unit,
    second: @Composable (Modifier) -> Unit) {
    val colors = SnakeMathTheme.colors
    val dims = SnakeMathTheme.dimens
    val shape = RoundedCornerShape(dims.panelRadius)
    val height = SnakeMathTheme.typography.cardLabel.lineDp() + look.score.lineDp()
    Row(Modifier.fillMaxWidth().background(colors.questionCard, shape).border(dims.border, colors.border, shape)
        .padding(horizontal = dims.border, vertical = look.scoresEnds + dims.border),
        verticalAlignment = Alignment.CenterVertically) {
        first(Modifier.weight(1f))
        Box(Modifier.width(dims.border).height(height).background(colors.border))
        second(Modifier.weight(1f))
    }
}

/** A label over its value. TalkBack reads the column as one. */
@Composable
internal fun CardColumn(label: String, modifier: Modifier, value: @Composable () -> Unit) {
    Column(modifier.semantics(mergeDescendants = true) {}, horizontalAlignment = Alignment.CenterHorizontally) {
        CardLine(AnnotatedString(label), SnakeMathTheme.typography.cardLabel
            .copy(color = SnakeMathTheme.colors.cream))
        value()
    }
}

/** The score of this round. */
@Composable
internal fun CardScore(score: Int, look: RoundCardLook, modifier: Modifier) {
    CardColumn(stringResource(R.string.current_score), modifier) {
        CardLine(AnnotatedString(score.toString()), look.score.copy(color = SnakeMathTheme.colors.gold))
    }
}

/** A best score, with [spoken] as what TalkBack says. An unknown one is a dash. */
@Composable
internal fun CardBest(label: String, spoken: String, score: Int?, trophy: Boolean, look: RoundCardLook,
    modifier: Modifier) {
    CardColumn(label, modifier.semantics { contentDescription = spoken }) {
        Row(Modifier.fillMaxWidth().height(look.best.lineDp()), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(SnakeMathTheme.dimens.smallGap,
                Alignment.CenterHorizontally)) {
            if (trophy) Trophy(Modifier.size(SnakeMathTheme.dimens.cardTrophy))
            CardValue(score?.toString() ?: stringResource(R.string.unavailable_value),
                look.best.copy(color = SnakeMathTheme.colors.gold))
        }
    }
}

/** The card's lime button, as wide as the card. */
@Composable
internal fun CardPrimaryButton(text: String, onClick: () -> Unit, look: RoundCardLook,
    icon: @Composable () -> Unit) {
    EntryPrimaryButton(text, onClick, Modifier.fillMaxWidth().height(look.primary),
        labelStyle = SnakeMathTheme.typography.cardAction, icon = icon)
}

/** One of the card's green buttons. Give one the card's width, or two of them a weight to share a row. */
@Composable
internal fun CardSecondaryButton(text: String, onClick: () -> Unit, look: RoundCardLook,
    modifier: Modifier = Modifier, labelStyle: TextStyle = SnakeMathTheme.typography.cardSecondary,
    sides: Dp = SnakeMathTheme.dimens.gutter, icon: @Composable () -> Unit) {
    PillButton(text, onClick, modifier.heightIn(min = look.secondary), icon, labelStyle, sides)
}

/**
 * A still picture of the player's snake on their board, in a rounded field as wide as the card. The board's
 * ground colour shows until the picture is made. It has no words.
 */
@Composable
internal fun CardPicture(skin: SnakeSkin, theme: BoardTheme, scene: PictureScene, tag: String,
    modifier: Modifier = Modifier) {
    val colors = SnakeMathTheme.colors
    val dims = SnakeMathTheme.dimens
    val shape = RoundedCornerShape(dims.modePictureRadius)
    Box(modifier.fillMaxWidth().height(dims.resultPictureHeight).testTag(tag).clip(shape)
        .background(Color(BoardLook.of(theme).ground)).border(dims.border, colors.border, shape)
        .padding(dims.border)) {
        BoardPicture(skin, theme, scene,
            Modifier.fillMaxSize().clip(RoundedCornerShape(dims.modePictureRadius - dims.border)), tag = tag,
            onDrawn = LocalStillBoardObserver.current)
    }
}

/** [style], small enough for the widest of [texts] to fit [width], so that all of them match. */
@Composable
internal fun sharedStyle(texts: List<String>, style: TextStyle, width: Dp): TextStyle {
    val measurer = rememberTextMeasurer()
    val room = with(LocalDensity.current) { roomFor(width) }
    return style.scaled(fittingScale(room) { scale ->
        texts.maxOf { measurer.measure(it, style.scaled(scale)).size.width }
    })
}

/**
 * [width] in pixels for text, less two. The paddings and icons beside a text are each rounded to whole pixels,
 * which together can take a pixel or two from it.
 */
internal fun Density.roomFor(width: Dp): Int = width.roundToPx() - 2

/** The same style at [scale] of its size. */
internal fun TextStyle.scaled(scale: Float): TextStyle = if (scale == 1f) this else copy(fontSize = fontSize * scale)

/**
 * The scale, at most 1, at which what [needed] measures fits in [room] pixels. Each size is measured, because
 * text does not shrink in step with its size: letters are rounded, and large system text grows unevenly.
 */
internal fun fittingScale(room: Int, needed: (Float) -> Int): Float {
    val full = needed(1f)
    if (full <= room) return 1f
    var scale = room.toFloat() / full * .97f
    while (scale > SMALLEST_TEXT && needed(scale) > room) scale -= .02f
    return scale
}

private const val SMALLEST_TEXT = .3f
