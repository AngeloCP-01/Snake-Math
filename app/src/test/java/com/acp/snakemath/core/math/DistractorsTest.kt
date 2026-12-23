package com.acp.snakemath.core.math

import com.acp.snakemath.core.model.MathExpression
import com.acp.snakemath.core.model.MathOperator
import com.acp.snakemath.testutil.ScriptedDraws
import org.junit.Assert.assertEquals
import org.junit.Test

class DistractorsTest {
    @Test fun wrongOrderResultComesFirst() {
        val draws = ScriptedDraws(4)
        assertEquals(listOf(16, 13), Distractors.pick(expression("5 + 3 * 2"), 11, 144, draws))
        draws.assertSpent()
    }

    @Test fun unusableWrongOrderFallsBackToNearMisses() {
        assertNearMisses("19 + 9 * 9", 100, listOf(97, 98)) // 252 is too large
        assertNearMisses("6 / 2 - 2", 1, listOf(0, 2)) // division by zero
        assertNearMisses("2 * 3 - 5", 1, listOf(0, 2)) // negative
        assertNearMisses("5 + 8 / 4", 7, listOf(4, 5)) // fraction
    }

    @Test fun multiplicationOffersTableNeighbors() {
        assertPool("6 * 4", 24, 100, listOf(18, 20, 21, 22, 23, 25, 26, 27, 28, 30))
    }

    @Test fun largeSumsOfferATensMistake() {
        assertPool("35 + 12", 47, 100, listOf(37, 44, 45, 46, 48, 49, 50, 57))
        assertPool("10 + 10", 20, 20, listOf(17, 18, 19))
        assertPool("31 - 10", 21, 100, listOf(11, 18, 19, 20, 22, 23, 24, 31))
    }

    private fun assertNearMisses(text: String, answer: Int, expected: List<Int>) {
        val draws = ScriptedDraws(0, 0)
        assertEquals(text, expected, Distractors.pick(expression(text), answer, 144, draws))
        draws.assertSpent()
    }

    /** Walks every first draw, which visits the whole sorted pool once. */
    private fun assertPool(text: String, answer: Int, maxNumber: Int, expected: List<Int>) {
        val pool = expected.indices.map { wanted ->
            var draw = 0
            Distractors.pick(expression(text), answer, maxNumber) { bound ->
                if (draw++ == 0) {
                    assertEquals(text, expected.size, bound)
                    wanted
                } else 0
            }.first()
        }
        assertEquals(text, expected, pool)
    }

    private fun expression(text: String): MathExpression {
        val tokens = text.split(" ")
        return MathExpression(
            tokens.filterIndexed { index, _ -> index % 2 == 0 }.map(String::toInt),
            tokens.filterIndexed { index, _ -> index % 2 == 1 }.map { MathOperator.entries["+-*/".indexOf(it)] },
        )
    }
}
