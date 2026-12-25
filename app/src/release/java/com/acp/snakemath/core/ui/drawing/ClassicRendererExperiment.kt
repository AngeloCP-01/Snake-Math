@file:Suppress("UNUSED_PARAMETER")

package com.acp.snakemath.core.ui.drawing

import android.content.Intent
import android.os.Build
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

private val stillSession = ClassicRendererSession()
private val liveSession = ordinaryRendererSession(Build.VERSION.SDK_INT)

/** Nothing in the intent is read: a release build has no renderer experiments. */
@Composable
internal fun WithClassicRendererExperiment(intent: Intent, content: @Composable () -> Unit) = content()

@Composable
internal fun classicRendererSession(isClassic: Boolean) = if (isClassic) liveSession else stillSession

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
