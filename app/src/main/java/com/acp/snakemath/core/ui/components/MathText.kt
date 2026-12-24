package com.acp.snakemath.core.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.acp.snakemath.R
import com.acp.snakemath.core.model.MathExpression
import com.acp.snakemath.core.model.MathOperator
import com.acp.snakemath.core.model.MathQuestion
import com.acp.snakemath.core.ui.drawing.Fruit

/** The expression as it is read on screen: "5 + 3 × 2". */
@Composable
internal fun MathExpression.text(): String = joined(operators.map {
    stringResource(when (it) {
        MathOperator.ADD -> R.string.math_add
        MathOperator.SUBTRACT -> R.string.math_subtract
        MathOperator.MULTIPLY -> R.string.math_multiply
        MathOperator.DIVIDE -> R.string.math_divide
    })
})

/** The expression as TalkBack says it: "5 plus 3 times 2". */
@Composable
internal fun MathExpression.spoken(): String = joined(operators.map {
    stringResource(when (it) {
        MathOperator.ADD -> R.string.math_add_spoken
        MathOperator.SUBTRACT -> R.string.math_subtract_spoken
        MathOperator.MULTIPLY -> R.string.math_multiply_spoken
        MathOperator.DIVIDE -> R.string.math_divide_spoken
    })
})

private fun MathExpression.joined(words: List<String>): String =
    words.foldIndexed(operands.first().toString()) { index, text, word -> "$text $word ${operands[index + 1]}" }

/** The fruit for an answer is its position in [MathQuestion.options]. Used by the card and the board. */
internal fun MathQuestion.fruitOf(value: Int): Fruit = Fruit.entries[options.indexOf(value)]
