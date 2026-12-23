package com.acp.snakemath.core.math

import com.acp.snakemath.core.model.MathExpression
import com.acp.snakemath.core.model.MathOperator
import com.acp.snakemath.core.model.MathOperator.ADD
import com.acp.snakemath.core.model.MathOperator.DIVIDE
import com.acp.snakemath.core.model.MathOperator.MULTIPLY
import com.acp.snakemath.core.model.MathOperator.SUBTRACT

/** A checked chooser draw from 0 until [bound]. */
internal fun ((Int) -> Int).draw(bound: Int): Int {
    val value = invoke(bound)
    require(value in 0 until bound) { "Choice must be at least zero and below its bound" }
    return value
}

private fun ((Int) -> Int).draw(range: IntRange): Int = range.first + draw(range.last - range.first + 1)

/** Builds each question from ranges that always give whole, non-negative steps. */
internal object ExpressionGenerator {
    fun next(profile: DifficultyProfile, chooseIndex: (Int) -> Int): MathExpression {
        val mixed = profile.mixed
        return if (mixed != null && chooseIndex.draw(100) < mixed.percent) twoOperators(mixed, chooseIndex)
        else oneOperator(profile, chooseIndex)
    }

    private fun oneOperator(profile: DifficultyProfile, chooseIndex: (Int) -> Int): MathExpression {
        val operators = if (profile.factors == null) listOf(ADD, SUBTRACT) else MathOperator.entries
        fun of(left: Int, operator: MathOperator, right: Int) =
            MathExpression(listOf(left, right), listOf(operator))
        fun factor() = chooseIndex.draw(checkNotNull(profile.factors))

        return when (operators[chooseIndex.draw(operators.size)]) {
            ADD -> of(chooseIndex.draw(profile.addends), ADD, chooseIndex.draw(profile.addends))
            SUBTRACT -> {
                val b = chooseIndex.draw(profile.subtrahends)
                of(b + chooseIndex.draw(profile.differences), SUBTRACT, b)
            }
            MULTIPLY -> of(factor(), MULTIPLY, factor())
            DIVIDE -> {
                val b = factor()
                of(b * factor(), DIVIDE, b)
            }
        }
    }

    /** `t` draws a term and `f` a factor. Draw order is part of the contract. */
    private fun twoOperators(ranges: MixedRanges, chooseIndex: (Int) -> Int): MathExpression {
        fun t() = chooseIndex.draw(ranges.terms)
        fun f() = chooseIndex.draw(ranges.factors)
        fun upTo(limit: Int) = chooseIndex.draw(ranges.terms.first..minOf(ranges.terms.last, limit))
        fun of(a: Int, first: MathOperator, b: Int, second: MathOperator, c: Int) =
            MathExpression(listOf(a, b, c), listOf(first, second))

        return when (chooseIndex.draw(SHAPE_COUNT)) {
            0 -> { val a = t(); val b = f(); of(a, ADD, b, MULTIPLY, f()) }
            1 -> { val b = f(); val c = f(); of(b * c + t(), SUBTRACT, b, MULTIPLY, c) }
            2 -> { val a = f(); val b = f(); of(a, MULTIPLY, b, ADD, t()) }
            3 -> { val a = f(); val b = f(); of(a, MULTIPLY, b, SUBTRACT, upTo(a * b - 1)) }
            4 -> { val a = t(); val c = f(); val q = f(); of(a, ADD, c * q, DIVIDE, c) }
            5 -> { val c = f(); val q = f(); of(q + t(), SUBTRACT, c * q, DIVIDE, c) }
            6 -> { val b = f(); val q = f(); of(b * q, DIVIDE, b, ADD, t()) }
            7 -> { val b = f(); val q = f(); of(b * q, DIVIDE, b, SUBTRACT, upTo(q - 1)) }
            8 -> { val b = t(); val d = t(); of(b + d, SUBTRACT, b, ADD, t()) }
            9 -> { val b = t(); val c = t(); of(b + c + t(), SUBTRACT, b, SUBTRACT, c) }
            else -> { val b = f(); val q = f(); of(b * q, DIVIDE, b, MULTIPLY, f()) }
        }
    }

    private const val SHAPE_COUNT = 11
}
