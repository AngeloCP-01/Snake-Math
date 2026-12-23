package com.acp.snakemath.core.model

enum class MathOperator { ADD, SUBTRACT, MULTIPLY, DIVIDE }

/** Unevaluated tokens in reading order. The UI turns operators into symbols and speech. */
data class MathExpression(val operands: List<Int>, val operators: List<MathOperator>) {
    init {
        require(operators.isNotEmpty() && operands.size == operators.size + 1) {
            "An expression needs one more operand than operators"
        }
    }
}
