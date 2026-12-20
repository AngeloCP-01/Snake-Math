package com.acp.snakemath.core.ui.drawing

import android.content.Intent
import android.graphics.Canvas
import android.os.Trace
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import com.acp.snakemath.core.model.BoardSize

internal const val HAS_BOARD_VARIANT = true
private val LocalScene = staticCompositionLocalOf<Char?> { null }
private val runId = Regex("T022-[0-9a-f]{16}")

@Composable
internal fun WithBoardVariant(intent: Intent, selection: ClassicRendererSession, content: @Composable () -> Unit) {
    val scene = remember(intent, selection) {
        intent.getStringExtra("smPacingScene")?.singleOrNull()?.takeIf {
            it in 'A'..'E' && selection.runId?.matches(runId) == true &&
                selection.options.mode == (if (it == 'A') "reference" else "canvas_mesh")
        }
    }
    CompositionLocalProvider(LocalScene provides scene, content = content)
}

@Composable
internal fun rememberBoardVariant(board: BoardSize, session: Long, running: Boolean): BoardVariant? {
    val scene = LocalScene.current ?: return null
    val sprites = rememberPacingSprites(scene, board, session, running)
    return remember(scene, sprites) { BoardVariant(scene, sprites) }
}

internal class BoardVariant(private val scene: Char, private val sprites: PacingSprites?) {
    private var effective = 'A'
    private var activeNs = 0L

    fun prepare(mesh: ClassicMeshLayer?, cellPx: Double) {
        mesh?.boundedCopies = scene in 'C'..'E'
        sprites?.prepare(cellPx)
    }

    fun draw(canvas: Canvas, mesh: ClassicMeshLayer?) {
        effective = when {
            mesh == null -> 'A'
            !mesh.boundedCopies -> 'B'
            sprites == null -> 'C'
            else -> scene
        }
        activeNs = if (effective in 'D'..'E') checkNotNull(sprites).draw(canvas) else 0L
    }

    fun record(work: ClassicMeshWork, tracing: Boolean) {
        val extras = sprites.takeIf { effective in 'D'..'E' }
        work.requestedScene = scene
        work.effectiveScene = effective
        work.objectCount = extras?.count ?: 0
        work.movingCount = extras?.movingCount ?: 0
        work.activeNs = activeNs
        if (!tracing) return
        // Reference work stays in SM.mesh. Only mesh submissions populate the four component fields.
        val marker = "SM.t022.scene req=$scene eff=$effective n=${work.objectCount}" +
            " moving=${work.movingCount} ns=$activeNs shadows=${work.shadows} bases=${work.bases}" +
            " spots=${work.spots} heads=${work.heads}"
        Trace.beginSection(marker)
        Trace.endSection()
    }
}
