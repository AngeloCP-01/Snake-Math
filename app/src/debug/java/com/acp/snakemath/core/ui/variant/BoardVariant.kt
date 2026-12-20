@file:Suppress("UNUSED_PARAMETER")

package com.acp.snakemath.core.ui.drawing

import android.content.Intent
import android.graphics.Canvas
import androidx.compose.runtime.Composable
import com.acp.snakemath.core.model.BoardSize

internal const val HAS_BOARD_VARIANT = false

internal fun rememberBoardVariant(board: BoardSize, session: Long, running: Boolean): BoardVariant? = null

internal object BoardVariant {
    fun prepare(mesh: ClassicMeshLayer?, cellPx: Double) = Unit
    fun draw(canvas: Canvas, mesh: ClassicMeshLayer?) = Unit
    fun record(work: ClassicMeshWork, tracing: Boolean) = Unit
}

@Composable
internal fun WithBoardVariant(intent: Intent, selection: ClassicRendererSession, content: @Composable () -> Unit) =
    content()
