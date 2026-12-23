package com.acp.snakemath.core.math

import com.acp.snakemath.core.model.MathExpression
import com.acp.snakemath.core.model.MathOperator

internal val MathOperator.bindsTighter: Boolean
    get() = this == MathOperator.MULTIPLY || this == MathOperator.DIVIDE

internal object MathEvaluator {
    /** Null when any step is negative, fractional or divides by zero. */
    fun evaluate(expression: MathExpression): Int? {
        // × and ÷ run first, which leaves the + and − terms for the second pass.
        val terms = mutableListOf(expression.operands.first())
        val sums = mutableListOf<MathOperator>()
        expression.operators.forEachIndexed { index, operator ->
            val next = expression.operands[index + 1]
            if (operator.bindsTighter) {
                terms[terms.lastIndex] = apply(terms.last(), operator, next) ?: return null
            } else {
                terms += next
                sums += operator
            }
        }
        var total = terms.first()
        sums.forEachIndexed { index, operator -> total = apply(total, operator, terms[index + 1]) ?: return null }
        return total
    }

    fun apply(left: Int, operator: MathOperator, right: Int): Int? = when (operator) {
        MathOperator.ADD -> left + right
        MathOperator.SUBTRACT -> left - right
        MathOperator.MULTIPLY -> left * right
        MathOperator.DIVIDE -> if (right != 0 && left % right == 0) left / right else null
    }?.takeIf { it >= 0 }
}
