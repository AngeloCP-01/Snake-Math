package com.acp.snakemath.testutil

import android.content.Intent
import com.acp.snakemath.core.ui.drawing.ClassicMeshWork
import com.acp.snakemath.core.ui.drawing.MESH_WORK_EXTRA
import com.acp.snakemath.core.ui.drawing.RENDERER_MODE_EXTRA
import com.acp.snakemath.core.ui.drawing.RENDERER_RUN_EXTRA
import java.util.TreeMap

// Shared by the opt-in Classic and MDAS length playbacks.

/**
 * "default" is an ordinary launch: no renderer mode and no run ID. The work flag, sent for every mode,
 * only allows frames to be counted once the fixture watches them.
 */
internal fun rendererIntent(mode: String): Intent {
    val intent = Intent().putExtra(MESH_WORK_EXTRA, true)
    if (mode == "default") return intent
    return if (mode == "mesh_bounded") {
        // The pacing build's scene C is the mesh that skips off-board copies. Launch switch only.
        intent.putExtra(RENDERER_MODE_EXTRA, "canvas_mesh").putExtra(RENDERER_RUN_EXTRA, BOUNDED_RUN_ID)
            .putExtra("smPacingScene", "C")
    } else intent.putExtra(RENDERER_MODE_EXTRA, mode).putExtra(RENDERER_RUN_EXTRA, "T024-length")
}

/** What the observed frames actually drew: renderer, pacing scene and translated copies. */
internal class FrameFacts {
    private val renderers = TreeMap<String, Int>()
    private val copies = TreeMap<Int, Int>()

    fun add(work: ClassicMeshWork) {
        val culled = when (work.culled) {
            0 -> "none"
            work.shadows + work.bases -> "all"
            else -> "partial"
        }
        val renderer = "effective=${work.effectiveMode} scene=${work.effectiveScene} culled=$culled"
        renderers[renderer] = (renderers[renderer] ?: 0) + 1
        copies[work.copies] = (copies[work.copies] ?: 0) + 1
    }

    fun any() = renderers.isNotEmpty()

    fun summary(): String {
        val only = renderers.keys.singleOrNull() ?: return "effective=mixed $renderers"
        return "$only frames=${copies.values.sum()} copiesToFrames=" +
            copies.entries.joinToString("/") { "${it.key}:${it.value}" }
    }
}

private const val BOUNDED_RUN_ID = "T022-0000000000000024"
