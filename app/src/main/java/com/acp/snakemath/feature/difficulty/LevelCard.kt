package com.acp.snakemath.feature.difficulty

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.acp.snakemath.R
import com.acp.snakemath.core.model.MathExpression
import com.acp.snakemath.core.model.MathOperator
import com.acp.snakemath.core.model.MdasDifficulty
import com.acp.snakemath.core.ui.components.*
import com.acp.snakemath.core.ui.drawing.*
import com.acp.snakemath.core.ui.theme.SnakeMathTheme

/** What one card says about its level. The examples are fixed and must stay possible questions (DD-057). */
internal enum class Level(val difficulty: MdasDifficulty, val ages: Int, val summary: Int, val guidance: Int,
    val example: MathExpression, val signs: Set<MathOperator>) {
    EASY(MdasDifficulty.EASY, R.string.easy_ages, R.string.easy_summary, R.string.easy_guidance,
        MathExpression(listOf(7, 5), listOf(MathOperator.ADD)),
        setOf(MathOperator.ADD, MathOperator.SUBTRACT)),
    MEDIUM(MdasDifficulty.MEDIUM, R.string.medium_ages, R.string.medium_summary, R.string.medium_guidance,
        MathExpression(listOf(6, 7), listOf(MathOperator.MULTIPLY)), MathOperator.entries.toSet()),
    HARD(MdasDifficulty.HARD, R.string.hard_ages, R.string.hard_summary, R.string.hard_guidance,
        MathExpression(listOf(5, 3, 2), listOf(MathOperator.ADD, MathOperator.MULTIPLY)),
        MathOperator.entries.toSet()),
}

/** The sizes of a card on a phone, a short phone or a tablet. */
internal class LevelLook(val wide: Boolean, val padSides: Dp, val padEnds: Dp, val gap: Dp, val dot: Dp,
    val name: TextStyle, val agesPadSides: Dp, val agesPadEnds: Dp, val summary: TextStyle, val ask: TextStyle,
    val sign: Dp, val signGap: Dp, val signText: TextStyle)

@Composable
internal fun levelLook(wide: Boolean, tight: Boolean): LevelLook {
    val dims = SnakeMathTheme.dimens
    val type = SnakeMathTheme.typography
    return when {
        wide -> LevelLook(true, dims.levelPadWide, dims.levelPadWide, 14.dp, dims.levelDot, type.levelNameWide,
            12.dp, 6.dp, type.levelSummaryWide, type.levelAskWide, dims.levelSignWide, dims.levelSignGapWide,
            type.levelSignWide)
        tight -> LevelLook(false, dims.levelPadSidesTight, dims.levelPadEndsTight, 4.dp, dims.levelDotTight,
            type.levelNameTight, 10.dp, 3.dp, type.levelSummary, type.levelAskTight, dims.levelSignTight,
            dims.levelSignGap, type.levelSignTight)
        else -> LevelLook(false, dims.levelPadSides, dims.levelPadEnds, 8.dp, dims.levelDot, type.levelName,
            12.dp, 6.dp, type.levelSummary, type.levelAsk, dims.levelSign, dims.levelSignGap, type.levelSign)
    }
}

/**
 * What fits on the cards. [summaryHeight] is that of the tallest short text, so that the cards line up.
 * [summaryLine] is set when the short text has to shrink to one line of it.
 */
internal class LevelFit(val look: LevelLook, val example: Boolean, val snake: Boolean, val summaryHeight: Dp,
    val summaryLine: Dp?)

// The snakes' pictures, in cells.
internal const val LEVEL_VIEW_WIDTH = 11f
internal const val LEVEL_VIEW_HEIGHT = 2.4f
/** From the left of the picture to the nose of the longest snake. */
internal const val LEVEL_LONGEST_SNAKE = 5.4f

/** The snake is longer for a harder level. On a tablet it is in the middle, above the question. */
private fun levelScene(level: Level, wide: Boolean): StillScene {
    val length = level.ordinal + 3
    val snake = (length downTo 1).map { it to 1 }
    val phase = .12f
    if (!wide) return stillScene(BoardRect(.8, .3, .8 + LEVEL_VIEW_WIDTH, .3 + LEVEL_VIEW_HEIGHT), snake, phase,
        alignStart = true)
    // Halfway between the tail, in the first cell, and the nose.
    val middle = (1.5 + length + .5 + phase + .6) / 2
    return stillScene(BoardRect(middle - 3.2, -1.6, middle + 3.2, 7.4), snake, phase)
}

private val phoneScenes = Level.entries.map { levelScene(it, false) }
private val wideScenes = Level.entries.map { levelScene(it, true) }

/**
 * One level, and one radio button. TalkBack reads the level and its guidance; everything drawn on the
 * card is hidden from it.
 */
@Composable
internal fun LevelCard(level: Level, selected: Boolean, select: () -> Unit, fit: LevelFit, head: ImageBitmap,
    modifier: Modifier = Modifier) {
    val colors = SnakeMathTheme.colors
    val dims = SnakeMathTheme.dimens
    val look = fit.look
    val shape = RoundedCornerShape(dims.modeCardRadius)
    val tag = level.name.lowercase()
    val name = stringResource(level.difficulty.labelResource())
    val guidance = stringResource(level.guidance)
    Box(modifier.testTag("level_card_$tag").cardShadow(shape)
        .background(if (selected) colors.glow else colors.panel, shape)
        .border(dims.levelCardBorder, if (selected) colors.primaryMiddle else colors.border, shape)) {
        Column(Modifier.fillMaxSize().padding(horizontal = look.padSides, vertical = look.padEnds),
            verticalArrangement = Arrangement.spacedBy(look.gap, Alignment.CenterVertically)) {
            TitleRow(level, name, selected, look)
            if (fit.example) ExampleBox(level, selected, fit, head,
                Modifier.weight(1f).fillMaxWidth().testTag("level_example_$tag"))
            SummaryAndSigns(level, fit)
        }
        // Over the card, so that the whole of it can be tapped.
        Box(Modifier.matchParentSize().clip(shape).selectable(selected, role = Role.RadioButton, onClick = select)
            .semantics { this[SemanticsProperties.Text] = listOf(AnnotatedString(name), AnnotatedString(guidance)) })
    }
}

/** Text that is only seen: the card's own words are what TalkBack reads. */
private val silent = Modifier.semantics { hideFromAccessibility() }

/** One line of exactly [height], as wide as its text. */
@Composable
private fun Modifier.textLine(style: TextStyle): Modifier =
    height(with(LocalDensity.current) { style.lineHeight.toDp() }).wrapContentHeight(unbounded = true)

@Composable
private fun TitleRow(level: Level, name: String, selected: Boolean, look: LevelLook) {
    val colors = SnakeMathTheme.colors
    val dims = SnakeMathTheme.dimens
    val ages = SnakeMathTheme.typography.levelAges
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // Large text must not take the name's room.
        val agesWidth = maxWidth * .42f
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Dot(selected, look.dot)
            BasicText(name.uppercase(), silent.weight(1f)
                .lineBox(with(LocalDensity.current) { look.name.lineHeight.toDp() }),
                style = look.name.copy(color = if (selected) colors.lime else colors.cream), maxLines = 1,
                softWrap = false, autoSize = TextAutoSize.StepBased(10.sp, look.name.fontSize, 1.sp))
            Box(Modifier.widthIn(max = agesWidth).background(colors.questionCard, CircleShape)
                .border(dims.border, colors.border, CircleShape)
                .padding(horizontal = look.agesPadSides, vertical = look.agesPadEnds + dims.border)) {
                BasicText(stringResource(level.ages), silent.textLine(ages), style = ages.copy(color = colors.cream),
                    maxLines = 1, softWrap = false, autoSize = TextAutoSize.StepBased(8.sp, ages.fontSize, 1.sp))
            }
        }
    }
}

/** The mark of a radio button. */
@Composable
private fun Dot(selected: Boolean, size: Dp) {
    val colors = SnakeMathTheme.colors
    val face = if (selected) Brush.verticalGradient(listOf(colors.primaryTop, colors.primaryBottom))
        else SolidColor(Color.Transparent)
    Box(Modifier.size(size).background(face, CircleShape)
        .border(SnakeMathTheme.dimens.levelCardBorder, if (selected) colors.primaryTop else colors.secondaryRing,
            CircleShape), contentAlignment = Alignment.Center) {
        if (selected) Canvas(Modifier.size(size * .57f, size * .5f)) {
            val check = Path().apply {
                moveTo(this@Canvas.size.width * .12f, this@Canvas.size.height * .5f)
                lineTo(this@Canvas.size.width * .41f, this@Canvas.size.height * .82f)
                lineTo(this@Canvas.size.width * .88f, this@Canvas.size.height * .18f)
            }
            drawPath(check, colors.onPrimary, style = Stroke(3.6.dp.toPx(), cap = StrokeCap.Round,
                join = StrokeJoin.Round))
        }
    }
}

/** A piece of the board with the example question, and on it the snake when there is room. */
@Composable
private fun ExampleBox(level: Level, selected: Boolean, fit: LevelFit, head: ImageBitmap, modifier: Modifier) {
    val colors = SnakeMathTheme.colors
    val dims = SnakeMathTheme.dimens
    val look = fit.look
    val shape = RoundedCornerShape(dims.modePictureRadius)
    val ask = look.ask.fixedSize()
    Box(modifier.clip(shape).background(colors.boardField)
        .border(dims.border, if (selected) colors.boardFrame else colors.border, shape).padding(dims.border)) {
        if (fit.snake) {
            val scene = (if (look.wide) wideScenes else phoneScenes)[level.ordinal]
            StillBoard(scene, scene, 0f, head, Modifier.fillMaxSize().testTag("level_snake_${level.name.lowercase()}"))
        }
        val place = when {
            !fit.snake -> Modifier.align(Alignment.Center)
            look.wide -> Modifier.align(Alignment.BottomCenter).padding(bottom = dims.levelQuestionBottomWide)
            else -> Modifier.align(Alignment.CenterEnd).padding(end = dims.gutter)
        }
        BasicText(stringResource(R.string.math_prompt, level.example.text()), silent.then(place).textLine(ask),
            style = ask.copy(color = colors.titleCreamBottom), maxLines = 1, softWrap = false)
    }
}

/** The short text and the four signs; the signs the level does not use are faded. */
@Composable
private fun SummaryAndSigns(level: Level, fit: LevelFit) {
    val colors = SnakeMathTheme.colors
    val look = fit.look
    val summary: @Composable (Modifier) -> Unit = { modifier ->
        val style = look.summary.copy(color = colors.cream)
        val line = fit.summaryLine
        if (line == null) BasicText(stringResource(level.summary), modifier.then(silent)
            // Beside the signs the row has the height instead, so that the text stays centred on them.
            .then(if (look.wide) Modifier.heightIn(min = fit.summaryHeight) else Modifier), style = style)
        else BasicText(stringResource(level.summary), modifier.then(silent).lineBox(line), style = style,
            maxLines = 1, softWrap = false, autoSize = TextAutoSize.StepBased(8.sp, style.fontSize, 1.sp))
    }
    val signs: @Composable () -> Unit = {
        Row(horizontalArrangement = Arrangement.spacedBy(look.signGap)) {
            MathOperator.entries.forEach { Sign(it, it in level.signs, look) }
        }
    }
    if (look.wide) Column(verticalArrangement = Arrangement.spacedBy(look.signGap)) {
        summary(Modifier.fillMaxWidth())
        signs()
    } else Row(Modifier.heightIn(min = if (fit.summaryLine == null) fit.summaryHeight else 0.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(look.signGap)) {
        summary(Modifier.weight(1f))
        signs()
    }
}

@Composable
private fun Sign(operator: MathOperator, used: Boolean, look: LevelLook) {
    val colors = SnakeMathTheme.colors
    val style = look.signText.fixedSize()
    val glyph = stringResource(when (operator) {
        MathOperator.ADD -> R.string.math_add
        MathOperator.SUBTRACT -> R.string.math_subtract
        MathOperator.MULTIPLY -> R.string.math_multiply
        MathOperator.DIVIDE -> R.string.math_divide
    })
    Box(Modifier.size(look.sign).background(if (used) colors.secondaryBottom else Color.Transparent, CircleShape)
        .border(SnakeMathTheme.dimens.border, if (used) colors.secondaryRing else colors.border, CircleShape),
        contentAlignment = Alignment.Center) {
        BasicText(glyph, silent.textLine(style), style = style.copy(color = if (used) colors.cream else colors.signOff),
            maxLines = 1, softWrap = false)
    }
}

internal fun MdasDifficulty.labelResource(): Int = when (this) {
    MdasDifficulty.EASY -> R.string.easy
    MdasDifficulty.MEDIUM -> R.string.medium
    MdasDifficulty.HARD -> R.string.hard
}
