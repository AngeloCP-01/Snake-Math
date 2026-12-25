@file:Suppress("UNUSED_PARAMETER")

package com.acp.snakemath.core.ui.drawing

internal fun classicMeshObserver(): ((ClassicMeshWork) -> Unit)? = null

internal class ClassicMeshWork private constructor() {
    fun shadowDrawn() = Unit
    fun baseDrawn() = Unit
    fun spotDrawn() = Unit
    fun headDrawn() = Unit
    fun culledDrawn() = Unit
    fun pathDrawn() = Unit
    fun meshDrawn(intervals: Int) = Unit
    fun headPrepared() = Unit
    fun spotPrepared() = Unit
    fun finish(phase: Float, copies: Int, tracing: Boolean, observer: ((ClassicMeshWork) -> Unit)?) = Unit

    companion object {
        fun start(requested: ClassicRendererSession, effective: ClassicRendererSession,
            tracing: Boolean, observed: Boolean): ClassicMeshWork? = null
    }
}
