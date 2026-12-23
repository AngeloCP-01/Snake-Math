package com.acp.snakemath.core.ui.drawing

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Build
import android.os.Trace
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.semantics

internal const val RENDERER_MODE_EXTRA = "smRendererMode"
internal const val RENDERER_RUN_EXTRA = "smRunId"
internal const val WRAP_WORK_EXTRA = "smWrapWork"
internal const val MESH_WORK_EXTRA = "smMeshWork"
internal val ClassicRendererIdentityKey = SemanticsPropertyKey<String>("ClassicRendererIdentity")
internal val LocalStaticBoardRecordObserver = staticCompositionLocalOf<(() -> Unit)?> { null }

private val LocalRendererSession = staticCompositionLocalOf { ClassicRendererSession() }
private val runIdPattern = Regex("[A-Za-z0-9_-]{1,32}")

internal fun wrapWorkRequested(optIn: Boolean, mode: String?, runId: String?) =
    optIn && mode == "reference" && runId != null && runIdPattern.matches(runId)

internal fun useClassicMesh(mode: String, classic: Boolean, sdk: Int, hardware: Boolean) =
    classic && mode == "canvas_mesh" && sdk >= 29 && hardware

internal fun ClassicRendererOptions.Companion.resolve(mode: String?) = when (mode) {
    "canvas_mesh" -> Reference.copy(mode = mode)
    "flat_clipped" -> Reference.copy(mode = mode, shadeBody = false)
    "flat_unclipped" -> Reference.copy(mode = mode, shadeBody = false, clipBody = false)
    "shaded_unclipped" -> Reference.copy(mode = mode, clipBody = false)
    "flat_unclipped_no_head" -> Reference.copy(mode = mode, shadeBody = false, clipBody = false, drawHead = false)
    "retained_board" -> Reference.copy(mode = mode, retainBoard = true)
    "visible_shading" -> Reference.copy(mode = mode, cullShading = true)
    else -> Reference
}

internal fun rendererLaunchSelection(intent: Intent) = rendererLaunchSelection(
    intent.getStringExtra(RENDERER_MODE_EXTRA), intent.getStringExtra(RENDERER_RUN_EXTRA),
    intent.getBooleanExtra(WRAP_WORK_EXTRA, false),
    intent.getBooleanExtra(MESH_WORK_EXTRA, false),
)

/** Ordinary play uses the mesh from API 29 (DD-039). It has no run ID, which keeps crickets and grass on. */
internal fun ordinaryRendererSession(sdk: Int) =
    if (sdk >= 29) ClassicRendererSession(ClassicRendererOptions.resolve("canvas_mesh")) else ClassicRendererSession()

internal fun rendererLaunchSelection(mode: String?, requestedRunId: String?, wrapWork: Boolean = false,
    meshWork: Boolean = false, sdk: Int = Build.VERSION.SDK_INT): ClassicRendererSession {
    val runId = requestedRunId?.takeIf(runIdPattern::matches)
        ?: return ordinaryRendererSession(sdk).let {
            // Counting what the mesh draws changes nothing on screen, so ordinary play can be checked.
            it.copy(measureMeshWork = meshWork && it.options.mode == "canvas_mesh")
        }
    return ClassicRendererSession(
        ClassicRendererOptions.resolve(mode), runId,
        wrapWorkRequested(wrapWork, mode, runId),
        meshWork && (mode == "reference" || mode == "canvas_mesh"),
    )
}

internal fun createClassicMesh(pose: SnakeRenderPose, head: Bitmap, session: ClassicRendererSession): ClassicMeshLayer? {
    if (!useClassicMesh(session.options.mode, true, Build.VERSION.SDK_INT, true)) return null
    // Only ordinary play draws culled copies. Experiment launches keep their whole copies.
    val ordinary = session.runId == null
    return ClassicMeshDrawing(pose, head, session.options.mode, cullCopies = ordinary)
        .also { it.boundedCopies = ordinary }
}

internal fun effectiveClassicRenderer(session: ClassicRendererSession, mesh: ClassicMeshLayer?, canvas: Canvas) =
    if (session.options.mode == "canvas_mesh" && mesh?.supports(canvas) != true) {
        session.copy(options = ClassicRendererOptions.Reference)
    } else session

@Composable
internal fun WithClassicRendererExperiment(intent: Intent, content: @Composable () -> Unit) {
    val selection = remember(intent) { rendererLaunchSelection(intent) }
    CompositionLocalProvider(LocalRendererSession provides selection) {
        WithBoardVariant(intent, selection, content)
    }
}

@Composable
internal fun classicRendererSession(isClassic: Boolean) =
    if (isClassic) LocalRendererSession.current else ClassicRendererSession()

internal fun recordClassicRendererIdentity(session: ClassicRendererSession, tracing: Boolean) {
    if (!tracing) return
    Trace.beginSection("SM.renderer.identity ${session.identity}")
    Trace.endSection()
}

@Composable
internal fun staticBoardRecordObserver() = LocalStaticBoardRecordObserver.current

internal inline fun recordClassicStaticBoard(isClassic: Boolean, draw: () -> Unit) {
    if (!isClassic || Build.VERSION.SDK_INT < 29 || !Trace.isEnabled()) {
        draw()
        return
    }
    Trace.beginSection("SM.board.static")
    try {
        draw()
    } finally {
        Trace.endSection()
    }
}

@Composable
internal fun ClassicBoardSurface(
    modifier: Modifier,
    session: ClassicRendererSession,
    isClassic: Boolean,
    reference: Modifier,
    static: Modifier,
    moving: Modifier,
) {
    val identified = if (isClassic) modifier.semantics {
        this[ClassicRendererIdentityKey] = session.identity
    } else modifier
    if (session.options.retainBoard) {
        RetainedClassicBoard(identified, static, moving)
    } else {
        Spacer(identified.then(reference))
    }
}

@Composable
private fun RetainedClassicBoard(modifier: Modifier, static: Modifier, moving: Modifier) {
    Box(modifier, propagateMinConstraints = true) {
        Spacer(Modifier.matchParentSize().graphicsLayer().then(static))
        Spacer(moving)
    }
}
