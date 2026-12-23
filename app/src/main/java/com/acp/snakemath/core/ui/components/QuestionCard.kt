package com.acp.snakemath.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.acp.snakemath.R
import com.acp.snakemath.core.model.MathQuestion
import com.acp.snakemath.core.ui.theme.SnakeMathTheme

/**
 * The question and its lettered choices. [compact] shortens both rows. The rows under [header] have
 * fixed heights, so no question can move the board. The choices are not buttons: the player steers.
 */
@Composable
internal fun QuestionCard(question: MathQuestion, number: Int, compact: Boolean,
    modifier: Modifier = Modifier, header: @Composable () -> Unit) {
    val colors = SnakeMathTheme.colors
    val dims = SnakeMathTheme.dimens
    val type = SnakeMathTheme.typography
    val shape = RoundedCornerShape(dims.questionRadius)
    Column(modifier.fillMaxWidth().background(colors.questionCard, shape).border(dims.border, colors.border, shape)
        .padding(horizontal = dims.questionPaddingSides, vertical = dims.questionPaddingEnds),
        horizontalAlignment = Alignment.CenterHorizontally) {
        header()
        val spoken = stringResource(R.string.mdas_question_spoken, number, question.expression.spoken())
        val expressionHeight = if (compact) dims.expressionHeightCompact else dims.expressionHeight
        val expressionSize = largestSize(type.mathExpression, expressionHeight)
        BasicText(stringResource(R.string.math_prompt, question.expression.text()),
            Modifier.semantics { contentDescription = spoken; liveRegion = LiveRegionMode.Polite }
                .lineBox(expressionHeight),
            style = type.mathExpression.copy(color = colors.titleCreamBottom, textAlign = TextAlign.Center),
            maxLines = 1, softWrap = false,
            autoSize = TextAutoSize.StepBased(16.sp, expressionSize, 1.sp))
        val choiceHeight = if (compact) dims.choiceHeightCompact else dims.choiceHeight
        val choiceSize = largestSize(type.mathChoice, choiceHeight)
        Row(Modifier.fillMaxWidth().height(choiceHeight)) {
            for (value in question.options) {
                val letter = question.letterOf(value)
                val choice = stringResource(R.string.mdas_choice_spoken, letter, value)
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    BasicText(buildAnnotatedString {
                        withStyle(SpanStyle(color = colors.gold)) { append(letter) }
                        append(" $value")
                    }, Modifier.semantics { contentDescription = choice }.lineBox(choiceHeight),
                        style = type.mathChoice.copy(color = colors.cream, textAlign = TextAlign.Center), maxLines = 1, softWrap = false,
                        autoSize = TextAutoSize.StepBased(10.sp, choiceSize, 1.sp))
                }
            }
        }
    }
}

/** The style's size, or less where large system text would make its line taller than [height]. */
@Composable
private fun largestSize(style: TextStyle, height: Dp): TextUnit {
    check(style.lineHeight.isEm) { "The line must follow the text size" }
    val fits = with(LocalDensity.current) { (height / style.lineHeight.value).toSp() }
    return if (fits < style.fontSize) fits else style.fontSize
}
