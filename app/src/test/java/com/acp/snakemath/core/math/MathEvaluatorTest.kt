package com.acp.snakemath.core.math

import com.acp.snakemath.core.model.MathExpression
import com.acp.snakemath.core.model.MathOperator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class MathEvaluatorTest {
    @Test fun multipliesAndDividesFirst() {
        assertEquals(11, evaluate("5 + 3 * 2"))
        assertEquals(10, evaluate("18 / 3 + 4"))
        assertEquals(8, evaluate("20 - 2 * 6"))
    }

    @Test fun equalPrecedenceRunsLeftToRight() {
        assertEquals(9, evaluate("10 - 4 + 3"))
        assertEquals(3, evaluate("10 - 4 - 3"))
        assertEquals(8, evaluate("12 / 3 * 2"))
    }

    @Test fun invalidStepsHaveNoAnswer() {
        for (text in listOf("7 / 2", "4 / 0", "3 - 5", "2 - 5 + 9")) assertNull(text, evaluate(text))
    }

    @Test fun operandAndOperatorCountsMustMatch() {
        assertThrows(IllegalArgumentException::class.java) { MathExpression(listOf(1), emptyList()) }
        assertThrows(IllegalArgumentException::class.java) {
            MathExpression(listOf(1, 2), listOf(MathOperator.ADD, MathOperator.ADD))
        }
    }

    private fun evaluate(text: String): Int? {
        val tokens = text.split(" ")
        return MathEvaluator.evaluate(MathExpression(
            tokens.filterIndexed { index, _ -> index % 2 == 0 }.map(String::toInt),
            tokens.filterIndexed { index, _ -> index % 2 == 1 }.map { MathOperator.entries["+-*/".indexOf(it)] },
        ))
    }
}
