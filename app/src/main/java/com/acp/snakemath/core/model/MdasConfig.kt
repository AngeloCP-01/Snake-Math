package com.acp.snakemath.core.model

/** Fixed MDAS round configuration, on the same board and starting snake as Classic. */
class MdasConfig(val start: ClassicConfig, val difficulty: MdasDifficulty, val startingLives: Int = 5) {
    val board: BoardSize get() = start.board

    init {
        require(startingLives >= 1) { "A round needs at least one life" }
        require(board.columns * board.rows >= 5) { "Board needs room for the head, next cell and three apples" }
    }

    companion object {
        fun phone(difficulty: MdasDifficulty): MdasConfig = MdasConfig(ClassicConfig.phone(), difficulty)
        fun tablet(difficulty: MdasDifficulty): MdasConfig = MdasConfig(ClassicConfig.tablet(), difficulty)
    }
}
