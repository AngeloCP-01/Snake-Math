package com.acp.snakemath.core.math

import com.acp.snakemath.core.model.MathExpression
import com.acp.snakemath.core.model.MathOperator
import com.acp.snakemath.core.model.MathOperator.ADD
import com.acp.snakemath.core.model.MathOperator.DIVIDE
import com.acp.snakemath.core.model.MathOperator.MULTIPLY
import com.acp.snakemath.core.model.MathOperator.SUBTRACT
import com.acp.snakemath.core.model.MdasDifficulty
import com.acp.snakemath.core.model.MdasDifficulty.EASY
import com.acp.snakemath.core.model.MdasDifficulty.HARD
import com.acp.snakemath.core.model.MdasDifficulty.MEDIUM
import com.acp.snakemath.testutil.ScriptedDraws
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class ExpressionGeneratorTest {
    @Test fun scriptedDrawsBuildThePrdExamples() {
        assertDraws(EASY, "8 + 5", 0, 7, 4)
        assertDraws(EASY, "14 - 6", 1, 5, 7)
        assertDraws(MEDIUM, "35 + 12", 0, 25, 2)
        assertDraws(MEDIUM, "6 * 4", 2, 4, 2)
        assertDraws(MEDIUM, "24 / 6", 3, 4, 2)
        assertDraws(HARD, "5 + 3 * 2", 0, 0, 4, 1, 0)
        assertDraws(HARD, "18 / 3 + 4", 0, 6, 1, 4, 3)
        assertDraws(HARD, "12 * 12", 75, 2, 10, 10)
    }

    @Test fun everyLevelStaysInsideItsLimits() {
        for ((difficulty, maximum) in listOf(EASY to 20, MEDIUM to 100, HARD to 144)) {
            for (expression in manyQuestions(difficulty)) {
                val answer = MathEvaluator.evaluate(expression)
                val limit = if (expression.operators.size == 2) 100 else maximum
                assertTrue("$difficulty $expression", answer != null && answer in 1..limit)
                assertTrue("$difficulty $expression", expression.operands.all { it in 1..limit })
            }
        }
    }

    @Test fun levelsUseOnlyTheirOperators() {
        for (difficulty in MdasDifficulty.entries) {
            val questions = manyQuestions(difficulty)
            val expected = if (difficulty == EASY) setOf(ADD, SUBTRACT) else MathOperator.entries.toSet()
            assertEquals(expected, questions.flatMap { it.operators }.toSet())
            val sizes = if (difficulty == HARD) setOf(1, 2) else setOf(1)
            assertEquals(sizes, questions.map { it.operators.size }.toSet())
        }
    }

    @Test fun hardUsesTwoOperatorsForSeventyFiveOfOneHundredRolls() {
        val twoOperators = (0..99).count { roll ->
            var first = true
            val expression = generate(HARD) { if (first) roll.also { first = false } else 0 }
            expression.operators.size == 2
        }
        assertEquals(75, twoOperators)
    }

    @Test fun everyHardShapeAppears() {
        val expected = listOf(
            ADD to MULTIPLY, SUBTRACT to MULTIPLY, MULTIPLY to ADD, MULTIPLY to SUBTRACT,
            ADD to DIVIDE, SUBTRACT to DIVIDE, DIVIDE to ADD, DIVIDE to SUBTRACT,
            SUBTRACT to ADD, SUBTRACT to SUBTRACT, DIVIDE to MULTIPLY,
        )
        val actual = expected.indices.map { shape ->
            var draw = 0
            val expression = generate(HARD) { if (draw++ == 1) shape else 0 }
            expression.operators[0] to expression.operators[1]
        }
        assertEquals(expected, actual)
    }

    private fun generate(difficulty: MdasDifficulty, chooseIndex: (Int) -> Int): MathExpression =
        ExpressionGenerator.next(DifficultyProfile.of(difficulty), chooseIndex)

    private fun manyQuestions(difficulty: MdasDifficulty): List<MathExpression> {
        val random = Random(25)
        return List(20_000) { generate(difficulty, random::nextInt) }
    }

    private fun assertDraws(difficulty: MdasDifficulty, expected: String, vararg values: Int) {
        val draws = ScriptedDraws(*values)
        val expression = generate(difficulty, draws)
        val text = expression.operators.indices.joinToString("", prefix = "${expression.operands[0]}") {
            " ${"+-*/"[expression.operators[it].ordinal]} ${expression.operands[it + 1]}"
        }
        assertEquals(expected, text)
        draws.assertSpent()
    }
}
