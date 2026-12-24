package com.acp.snakemath.feature.results

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.acp.snakemath.R
import com.acp.snakemath.core.model.AnsweredQuestion
import com.acp.snakemath.core.model.MdasDifficulty
import com.acp.snakemath.core.ui.components.*
import com.acp.snakemath.core.ui.drawing.Fruit
import com.acp.snakemath.core.ui.theme.SnakeMathTheme
import com.acp.snakemath.feature.modes.labelResource

/** The end of a Math Fruits round, with the question that cost the last life. */
@Composable
fun MdasResultsOverlay(score: Int, best: Int?, beatenBest: Int?, difficulty: MdasDifficulty,
    lastAnswer: AnsweredQuestion?, onRetry: () -> Unit, onHome: () -> Unit, modifier: Modifier = Modifier) {
    ResultsCard(false, score, best, beatenBest, stringResource(R.string.mdas_mode),
        stringResource(difficulty.labelResource()).uppercase(), onRetry, onHome, modifier) { look ->
        if (lastAnswer != null) Mistake(lastAnswer, look)
    }
}

/** The solved question, then the fruit that was eaten beside the right one. */
@Composable
private fun Mistake(answer: AnsweredQuestion, look: RoundCardLook) {
    val colors = SnakeMathTheme.colors
    val dims = SnakeMathTheme.dimens
    val type = SnakeMathTheme.typography
    val question = answer.question
    val shape = RoundedCornerShape(dims.panelRadius)
    Column(Modifier.fillMaxWidth().background(colors.questionCard, shape).border(dims.border, colors.border, shape)
        .padding(horizontal = (if (look.tight) 8.dp else 10.dp) + dims.border,
            vertical = (if (look.tight) 6.dp else 10.dp) + dims.border),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (look.tight) 6.dp else dims.smallGap)) {
        val solved = stringResource(R.string.math_solved, question.expression.text(), question.answer)
        val spoken = stringResource(R.string.math_solved_spoken, question.expression.spoken(), question.answer)
        val result = question.answer.toString()
        CardLine(buildAnnotatedString {
            append(solved.removeSuffix(result))
            withStyle(SpanStyle(color = colors.lime)) { append(result) }
        }, (if (look.tight) type.cardAskTight else type.cardAsk).copy(color = colors.titleCreamBottom),
            Modifier.semantics { contentDescription = spoken })
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val ate = stringResource(R.string.result_you_ate)
            val right = stringResource(R.string.result_right_answer)
            val inside = (if (look.tight) 3.dp else 6.dp) + dims.border
            val label = sharedStyle(listOf(ate, right), type.cardFruitLabel.copy(color = colors.cream),
                (maxWidth - dims.smallGap) / 2 - inside * 2)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(dims.smallGap)) {
                FruitBox(ate, label, "ate", question.fruitOf(answer.chosenValue), answer.chosenValue,
                    colors.heart, inside, Modifier.weight(1f))
                FruitBox(right, label, "right", question.fruitOf(question.answer), question.answer,
                    colors.lime, inside, Modifier.weight(1f))
            }
        }
    }
}

/** [style], small enough for the widest of [texts] to fit [width], so that all of them match. */
@Composable
private fun sharedStyle(texts: List<String>, style: TextStyle, width: Dp): TextStyle {
    val measurer = rememberTextMeasurer()
    val widest = texts.maxOf { measurer.measure(it, style).size.width }
    val room = with(LocalDensity.current) { width.toPx() }
    // Text does not shrink exactly in step with its size, hence the small margin.
    return if (widest <= room) style else style.copy(fontSize = style.fontSize * (room / widest * .97f))
}

/** TalkBack reads the box as "You ate, guava, 16", so the edge's colour is not the only sign. */
@Composable
private fun FruitBox(label: String, labelStyle: TextStyle, tag: String, fruit: Fruit, value: Int, edge: Color,
    inside: Dp, modifier: Modifier) {
    val colors = SnakeMathTheme.colors
    val dims = SnakeMathTheme.dimens
    val type = SnakeMathTheme.typography
    val spoken = stringResource(R.string.result_fruit_spoken, label, stringResource(fruit.nameResource()), value)
    Column(modifier.semantics(mergeDescendants = true) { contentDescription = spoken }
        .border(dims.border, edge, RoundedCornerShape(12.dp))
        .padding(inside),
        horizontalAlignment = Alignment.CenterHorizontally) {
        CardLine(AnnotatedString(label), labelStyle)
        Row(Modifier.fillMaxWidth().height(with(LocalDensity.current) { type.cardFruit.lineHeight.toDp() }),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(dims.choiceGap, Alignment.CenterHorizontally)) {
            FruitIcon(fruit, dims.resultFruit, Modifier.testTag("fruit_${tag}_${fruit.name}"))
            CardValue(value.toString(), type.cardFruit.copy(color = colors.cream))
        }
    }
}
