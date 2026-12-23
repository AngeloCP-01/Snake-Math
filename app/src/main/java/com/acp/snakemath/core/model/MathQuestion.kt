package com.acp.snakemath.core.model

/** Options are shuffled, so their order says nothing about which is correct. */
data class MathQuestion(val expression: MathExpression, val answer: Int, val options: List<Int>) {
    init {
        require(options.size == 3 && options.toSet().size == 3 && options.all { it >= 0 }) {
            "A question needs three distinct options that are not negative"
        }
        require(answer in options) { "The options must include the answer" }
    }
}
