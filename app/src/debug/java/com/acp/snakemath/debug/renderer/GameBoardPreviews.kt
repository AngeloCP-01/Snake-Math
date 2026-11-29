package com.acp.snakemath.debug.renderer

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.acp.snakemath.core.model.BoardSize
import com.acp.snakemath.core.ui.drawing.GameBoard
import com.acp.snakemath.core.ui.theme.SnakeMathTheme

@Preview(widthDp = 300, heightDp = 400, showBackground = true, backgroundColor = 0xFF023E21)
@Composable
private fun PhoneTurnPreview() { BoardPreview(BoardSize(12, 16), "clockwise", 7) }

@Preview(widthDp = 600, heightDp = 480, showBackground = true, backgroundColor = 0xFF023E21)
@Composable
private fun TabletCrossingPreview() { BoardPreview(BoardSize(20, 16), "crossing-labels", 0) }

@Composable
private fun BoardPreview(board: BoardSize, id: String, interval: Int) {
    val scene = inspectionScenes(board).first { it.id == id }
    val frame = frameAt(scene, interval)
    SnakeMathTheme { GameBoard(frame.pose, frame.apples, { .5f }, Modifier.size(600.dp, 480.dp)) }
}
