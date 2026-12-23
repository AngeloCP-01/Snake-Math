package com.acp.snakemath.core.ui.drawing

import android.os.Trace
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import kotlin.math.roundToInt

internal val LocalClassicMeshObserver = staticCompositionLocalOf<((ClassicMeshWork) -> Unit)?> { null }

@Composable
internal fun classicMeshObserver() = LocalClassicMeshObserver.current

internal class ClassicMeshWork private constructor(val requestedMode: String, val effectiveMode: String) {
    var paths = 0
        private set
    var calls = 0
        private set
    var triangles = 0
        private set
    var headPreparations = 0
        private set
    var spotPreparations = 0
        private set
    var copies = 0
        private set
    var shadows = 0
        private set
    var bases = 0
        private set
    var spots = 0
        private set
    var heads = 0
        private set
    /** Shadow and base draws that submitted a culled outline. */
    var culled = 0
        private set
    var requestedScene: Char? = null
    var effectiveScene: Char? = null
    var objectCount = 0
    var movingCount = 0
    var activeNs = 0L

    fun shadowDrawn() { shadows++ }
    fun baseDrawn() { bases++ }
    fun spotDrawn() { spots++ }
    fun headDrawn() { heads++ }
    fun culledDrawn() { culled++ }

    fun pathDrawn() { paths++ }
    fun meshDrawn(intervals: Int) { calls++; triangles += intervals * 2 }
    fun headPrepared() { headPreparations++ }
    fun spotPrepared() { spotPreparations++ }

    fun finish(phase: Float, copies: Int, tracing: Boolean, observer: ((ClassicMeshWork) -> Unit)?) {
        this.copies = copies
        if (tracing) {
            val position = if (phase.isFinite()) (phase.coerceIn(0f, 1f) * 1_000_000).roundToInt() else 0
            Trace.beginSection("SM.mesh req=$requestedMode eff=$effectiveMode f=$position c=$copies" +
                " p=$paths m=$calls t=$triangles h=$headPreparations s=$spotPreparations")
            Trace.endSection()
        }
        observer?.invoke(this)
    }

    companion object {
        fun start(requested: ClassicRendererSession, effective: ClassicRendererSession,
            tracing: Boolean, observed: Boolean): ClassicMeshWork? =
            if (requested.measureMeshWork && (tracing || observed)) {
                ClassicMeshWork(requested.options.mode, effective.options.mode)
            } else null
    }
}
