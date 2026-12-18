@file:Suppress("UNUSED_PARAMETER")

package com.acp.snakemath.core.ui.drawing

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

private val referenceSession = ClassicRendererSession()

@Composable
internal fun WithClassicRendererExperiment(intent: Intent, content: @Composable () -> Unit) = content()

@Composable
internal fun classicRendererSession(isClassic: Boolean) = referenceSession

internal fun createClassicMesh(pose: SnakeRenderPose, head: Bitmap, session: ClassicRendererSession): ClassicMeshLayer? = null

internal fun effectiveClassicRenderer(session: ClassicRendererSession, mesh: ClassicMeshLayer?, canvas: Canvas) = session

internal fun recordClassicRendererIdentity(session: ClassicRendererSession, tracing: Boolean) = Unit

@Composable
internal fun staticBoardRecordObserver(): (() -> Unit)? = null

internal inline fun recordClassicStaticBoard(isClassic: Boolean, draw: () -> Unit) = draw()

@Composable
internal fun ClassicBoardSurface(
    modifier: Modifier,
    session: ClassicRendererSession,
    isClassic: Boolean,
    reference: Modifier,
    static: Modifier,
    moving: Modifier,
) = Spacer(modifier.then(reference))
