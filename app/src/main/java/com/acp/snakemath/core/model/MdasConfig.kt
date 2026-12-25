package com.acp.snakemath.core.model

/** Fixed MDAS round configuration: its board, the starting snake, the level and the lives. */
class MdasConfig(val start: ClassicConfig, val difficulty: MdasDifficulty, val startingLives: Int = 5) {
    val board: BoardSize get() = start.board

    init {
        require(startingLives >= 1) { "A round needs at least one life" }
        require(board.columns * board.rows >= 5) { "Board needs room for the head, next cell and three apples" }
    }

    companion object {
        // Math Fruits has board sizes of its own: a change to Classic's does not reach them (DD-065).
        fun phone(difficulty: MdasDifficulty): MdasConfig =
            MdasConfig(ClassicConfig.across(BoardSize(12, 16), headX = 7), difficulty)
        fun tablet(difficulty: MdasDifficulty): MdasConfig =
            MdasConfig(ClassicConfig.across(BoardSize(20, 16), headX = 11), difficulty)
    }
}
