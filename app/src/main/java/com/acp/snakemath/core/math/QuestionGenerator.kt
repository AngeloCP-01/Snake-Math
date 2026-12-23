package com.acp.snakemath.core.math

import com.acp.snakemath.core.model.MathExpression
import com.acp.snakemath.core.model.MathQuestion
import com.acp.snakemath.core.model.MdasDifficulty
import java.util.Collections

internal object QuestionGenerator {
    fun next(difficulty: MdasDifficulty, previous: MathExpression?, chooseIndex: (Int) -> Int): MathQuestion {
        val profile = DifficultyProfile.of(difficulty)
        var expression = ExpressionGenerator.next(profile, chooseIndex)
        // A bounded redraw, so that a chooser that never varies cannot hang the round.
        repeat(MAX_EXPRESSION_DRAWS - 1) {
            if (expression == previous) expression = ExpressionGenerator.next(profile, chooseIndex)
        }
        val answer = checkNotNull(MathEvaluator.evaluate(expression))
        val options = mutableListOf(answer)
        options += Distractors.pick(expression, answer, profile.maxNumber, chooseIndex)
        for (index in options.lastIndex downTo 1) Collections.swap(options, index, chooseIndex.draw(index + 1))
        return MathQuestion(expression, answer, options)
    }

    private const val MAX_EXPRESSION_DRAWS = 10
}
