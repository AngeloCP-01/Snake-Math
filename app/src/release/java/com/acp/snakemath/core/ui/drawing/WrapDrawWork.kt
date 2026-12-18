@file:Suppress("UNUSED_PARAMETER")

package com.acp.snakemath.core.ui.drawing

import androidx.compose.runtime.Composable

@Composable
internal fun wrapWorkObserver(): ((WrapDrawWork) -> Unit)? = null

@Composable
internal fun wrapDrawCompletion(): ((Long, Long) -> Unit)? = null

internal class WrapDrawWork private constructor() {
    fun spotPrepared(start: Long) = Unit
    fun headPrepared(start: Long) = Unit
    fun spotDrawn() = Unit
    fun headDrawn() = Unit
    fun shadowDrawn() = Unit
    fun baseDrawn() = Unit
    fun ribbonDrawn() = Unit
    fun layersRecorded(start: Long) = Unit
    fun record() = Unit
    fun recordCompletion(observer: ((Long, Long) -> Unit)?) = Unit

    companion object {
        inline fun start(session: ClassicRendererSession, tracing: Boolean, observed: Boolean): WrapDrawWork? = null
    }
}
