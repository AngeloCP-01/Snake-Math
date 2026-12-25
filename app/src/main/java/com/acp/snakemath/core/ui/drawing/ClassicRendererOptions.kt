package com.acp.snakemath.core.ui.drawing

import com.acp.snakemath.core.model.SnakeSkin
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Build

internal data class ClassicRendererOptions(
    val mode: String = "reference",
    val shadeBody: Boolean = true,
    val clipBody: Boolean = true,
    val drawHead: Boolean = true,
    val retainBoard: Boolean = false,
    val cullShading: Boolean = false,
) {
    companion object {
        val Reference = ClassicRendererOptions()
    }
}

internal data class ClassicRendererSession(
    val options: ClassicRendererOptions = ClassicRendererOptions.Reference,
    val runId: String? = null,
    val measureWrapWork: Boolean = false,
    val measureMeshWork: Boolean = false,
) {
    val identity = "run=${runId ?: "-"} mode=${options.mode}"
}

/** Ordinary play uses the mesh from API 29, in every build (DD-063). It has no run ID. */
internal fun ordinaryRendererSession(sdk: Int) =
    if (sdk >= 29) ClassicRendererSession(ClassicRendererOptions.Reference.copy(mode = "canvas_mesh"))
    else ClassicRendererSession()

internal fun useClassicMesh(mode: String, classic: Boolean, sdk: Int, hardware: Boolean) =
    classic && mode == "canvas_mesh" && sdk >= 29 && hardware

internal fun createClassicMesh(pose: SnakeRenderPose, head: Bitmap, session: ClassicRendererSession,
    skin: SnakeSkin = SnakeSkin.LEAFY): ClassicMeshLayer? {
    if (!useClassicMesh(session.options.mode, true, Build.VERSION.SDK_INT, true)) return null
    // Only ordinary play draws culled copies. Experiment launches keep their whole copies.
    val ordinary = session.runId == null
    return ClassicMeshDrawing(pose, head, session.options.mode, cullCopies = ordinary, skin = skin)
        .also { it.boundedCopies = ordinary }
}

internal fun effectiveClassicRenderer(session: ClassicRendererSession, mesh: ClassicMeshLayer?, canvas: Canvas) =
    if (session.options.mode == "canvas_mesh" && mesh?.supports(canvas) != true) {
        session.copy(options = ClassicRendererOptions.Reference)
    } else session
