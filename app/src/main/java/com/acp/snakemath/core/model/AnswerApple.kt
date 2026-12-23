package com.acp.snakemath.core.model

/** Answer values are distinct within a question, so the value also identifies the apple. */
data class AnswerApple(val value: Int, val cell: GridPoint)
