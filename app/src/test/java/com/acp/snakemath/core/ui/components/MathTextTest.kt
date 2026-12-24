package com.acp.snakemath.core.ui.components

import com.acp.snakemath.core.model.MathExpression
import com.acp.snakemath.core.model.MathOperator
import com.acp.snakemath.core.model.MathQuestion
import com.acp.snakemath.core.ui.drawing.Fruit
import org.junit.Assert.assertEquals
import org.junit.Test

class MathTextTest {
    private val expression = MathExpression(listOf(5, 3, 2), listOf(MathOperator.ADD, MathOperator.MULTIPLY))

    /** The fruit follows the position in the options, not the size of the number or which one is right. */
    @Test fun fruitsFollowTheOrderOfTheOptions() {
        for (options in listOf(listOf(16, 11, 13), listOf(11, 13, 16), listOf(144, 9, 11))) {
            val question = MathQuestion(expression, 11, options)
            assertEquals(listOf(Fruit.ORANGE, Fruit.GUAVA, Fruit.APPLE), options.map(question::fruitOf))
        }
    }
}
