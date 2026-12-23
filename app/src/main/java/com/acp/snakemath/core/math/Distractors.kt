package com.acp.snakemath.core.math

import com.acp.snakemath.core.model.MathExpression
import com.acp.snakemath.core.model.MathOperator

/** Two wrong answers: the wrong order of operations when it works, then near misses. */
internal object Distractors {
    fun pick(expression: MathExpression, answer: Int, maxNumber: Int, chooseIndex: (Int) -> Int): List<Int> {
        val picked = mutableListOf<Int>()
        wrongOrder(expression)?.takeIf { it <= maxNumber && it != answer }?.let(picked::add)
        val pool = nearMisses(expression, answer)
            .filter { it in 0..maxNumber && it != answer && it !in picked }
            .distinct().sorted().toMutableList()
        while (picked.size < WRONG_ANSWERS) picked += pool.removeAt(chooseIndex.draw(pool.size))
        return picked
    }

    /** Groups two operators the way the correct evaluation did not. */
    private fun wrongOrder(expression: MathExpression): Int? {
        if (expression.operators.size != 2) return null
        val (a, b, c) = expression.operands
        val (first, second) = expression.operators
        return if (second.bindsTighter && !first.bindsTighter) {
            MathEvaluator.apply(a, first, b)?.let { MathEvaluator.apply(it, second, c) }
        } else {
            MathEvaluator.apply(b, second, c)?.let { MathEvaluator.apply(a, first, it) }
        }
    }

    private fun nearMisses(expression: MathExpression, answer: Int): List<Int> = buildList {
        for (gap in 1..3) {
            add(answer - gap)
            add(answer + gap)
        }
        when (expression.operators.singleOrNull()) {
            MathOperator.ADD, MathOperator.SUBTRACT -> if (answer > TENS_MISTAKE_ABOVE) {
                add(answer - 10)
                add(answer + 10)
            }
            MathOperator.MULTIPLY -> for (operand in expression.operands) {
                add(answer - operand)
                add(answer + operand)
            }
            MathOperator.DIVIDE, null -> Unit
        }
    }

    private const val WRONG_ANSWERS = 2
    private const val TENS_MISTAKE_ABOVE = 20
}
