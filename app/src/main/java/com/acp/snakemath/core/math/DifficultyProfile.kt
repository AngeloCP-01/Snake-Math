package com.acp.snakemath.core.math

import com.acp.snakemath.core.model.MdasDifficulty

/** The number limits of one level, as set by DD-040. */
internal data class DifficultyProfile(
    val addends: IntRange,
    val subtrahends: IntRange,
    val differences: IntRange,
    val factors: IntRange?,
    val mixed: MixedRanges?,
    val maxNumber: Int,
) {
    companion object {
        fun of(difficulty: MdasDifficulty): DifficultyProfile = when (difficulty) {
            MdasDifficulty.EASY -> DifficultyProfile(
                addends = 1..10, subtrahends = 1..10, differences = 1..10,
                factors = null, mixed = null, maxNumber = 20,
            )
            MdasDifficulty.MEDIUM -> DifficultyProfile(
                addends = 10..50, subtrahends = 10..50, differences = 1..50,
                factors = 2..10, mixed = null, maxNumber = 100,
            )
            MdasDifficulty.HARD -> DifficultyProfile(
                addends = 10..50, subtrahends = 10..50, differences = 1..50,
                factors = 2..12, mixed = MixedRanges(percent = 75, terms = 1..19, factors = 2..9), maxNumber = 144,
            )
        }
    }
}

/** How often a question has two operators, and the smaller numbers it then uses. */
internal data class MixedRanges(val percent: Int, val terms: IntRange, val factors: IntRange)
