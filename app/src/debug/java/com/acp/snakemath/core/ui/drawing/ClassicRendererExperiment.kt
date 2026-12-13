package com.acp.snakemath.core.ui.drawing

import android.content.Intent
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
internal val ClassicRendererIdentityKey = SemanticsPropertyKey<String>("ClassicRendererIdentity")
internal val LocalStaticBoardRecordObserver = staticCompositionLocalOf<(() -> Unit)?> { null }

private val LocalRendererSession = staticCompositionLocalOf { ClassicRendererSession() }
private val runIdPattern = Regex("[A-Za-z0-9_-]{1,32}")

internal fun ClassicRendererOptions.Companion.resolve(mode: String?) = when (mode) {
    "flat_clipped" -> Reference.copy(mode = mode, shadeBody = false)
    "flat_unclipped" -> Reference.copy(mode = mode, shadeBody = false, clipBody = false)
    "shaded_unclipped" -> Reference.copy(mode = mode, clipBody = false)
    "flat_unclipped_no_head" -> Reference.copy(mode = mode, shadeBody = false, clipBody = false, drawHead = false)
    "retained_board" -> Reference.copy(mode = mode, retainBoard = true)
    "visible_shading" -> Reference.copy(mode = mode, cullShading = true)
    else -> Reference
}

internal fun rendererLaunchSelection(intent: Intent): ClassicRendererSession {
    val runId = intent.getStringExtra(RENDERER_RUN_EXTRA)?.takeIf(runIdPattern::matches)
        ?: return ClassicRendererSession()
    return ClassicRendererSession(
        ClassicRendererOptions.resolve(intent.getStringExtra(RENDERER_MODE_EXTRA)), runId,
    )
}

@Composable
internal fun WithClassicRendererExperiment(intent: Intent, content: @Composable () -> Unit) {
    val selection = remember(intent) { rendererLaunchSelection(intent) }
    CompositionLocalProvider(LocalRendererSession provides selection, content = content)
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
