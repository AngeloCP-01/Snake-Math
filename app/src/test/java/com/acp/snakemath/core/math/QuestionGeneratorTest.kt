package com.acp.snakemath.core.math

import com.acp.snakemath.core.model.MathExpression
import com.acp.snakemath.core.model.MathOperator.ADD
import com.acp.snakemath.core.model.MathQuestion
import com.acp.snakemath.core.model.MdasDifficulty
import com.acp.snakemath.core.model.MdasDifficulty.EASY
import com.acp.snakemath.core.model.MdasDifficulty.HARD
import com.acp.snakemath.core.model.MdasDifficulty.MEDIUM
import com.acp.snakemath.testutil.ScriptedDraws
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class QuestionGeneratorTest {
    @Test fun shuffleFollowsTheDraws() {
        val draws = ScriptedDraws(0, 0, 4, 1, 0, 4, 2, 0)
        val question = QuestionGenerator.next(HARD, previous = null, draws)
        assertEquals(11, question.answer)
        assertEquals(listOf(16, 11, 13), question.options)
        draws.assertSpent()
    }

    @Test fun repeatIsRedrawn() {
        val previous = MathExpression(listOf(8, 5), listOf(ADD))
        val draws = ScriptedDraws(0, 7, 4, 0, 7, 5, 0, 0, 2, 1)
        val question = QuestionGenerator.next(EASY, previous, draws)
        assertEquals(MathExpression(listOf(8, 6), listOf(ADD)), question.expression)
        assertEquals(listOf(14, 11, 12), question.options)
        draws.assertSpent()
    }

    @Test fun constantChooserCannotHang() {
        val previous = MathExpression(listOf(1, 1), listOf(ADD))
        val question = QuestionGenerator.next(EASY, previous) { 0 }
        assertEquals(previous, question.expression)
        assertEquals(listOf(0, 1, 2), question.options)
    }

    @Test fun everyQuestionHasOneRightAndTwoWrongAnswers() {
        for ((difficulty, maximum) in listOf(EASY to 20, MEDIUM to 100, HARD to 144)) {
            var previous: MathExpression? = null
            for (question in manyQuestions(difficulty, 20_000)) {
                assertEquals(MathEvaluator.evaluate(question.expression), question.answer)
                assertTrue("$question", question.answer in question.options)
                assertEquals("$question", 3, question.options.toSet().size)
                assertTrue("$question", question.options.all { it in 0..maximum })
                assertNotEquals(previous, question.expression)
                previous = question.expression
            }
        }
    }

    @Test fun correctAnswerMovesBetweenPositions() {
        val counts = IntArray(3)
        for (question in manyQuestions(MEDIUM, 30_000)) counts[question.options.indexOf(question.answer)]++
        assertTrue(counts.joinToString(), counts.all { it in 9_000..11_000 })
    }

    private fun manyQuestions(difficulty: MdasDifficulty, count: Int): List<MathQuestion> {
        val random = Random(25)
        var previous: MathExpression? = null
        return List(count) {
            QuestionGenerator.next(difficulty, previous, random::nextInt).also { previous = it.expression }
        }
    }
}
