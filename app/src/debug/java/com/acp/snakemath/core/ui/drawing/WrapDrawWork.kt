package com.acp.snakemath.core.ui.drawing

import android.os.SystemClock
import android.os.Trace
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf

internal val LocalWrapWorkObserver = staticCompositionLocalOf<((WrapDrawWork) -> Unit)?> { null }
internal val LocalWrapDrawCompletion = staticCompositionLocalOf<((Long, Long) -> Unit)?> { null }

@Composable
internal fun wrapWorkObserver() = LocalWrapWorkObserver.current

@Composable
internal fun wrapDrawCompletion() = LocalWrapDrawCompletion.current

/** Main-thread work attributed to the current enclosing board recording. */
internal class WrapDrawWork(val id: Long) {
    var spotSamples = 0
        private set
    var spotDraws = 0
        private set
    var headPlacements = 0
        private set
    var headDraws = 0
        private set
    var shadows = 0
        private set
    var bases = 0
        private set
    var ribbons = 0
        private set
    private var spotPrepareNanos = 0L
    private var headPrepareNanos = 0L
    private var layerNanos = 0L

    fun spotPrepared(start: Long) {
        spotPrepareNanos += System.nanoTime() - start
        spotSamples++
    }

    fun headPrepared(start: Long) {
        headPrepareNanos += System.nanoTime() - start
        headPlacements++
    }

    fun spotDrawn() { spotDraws++ }
    fun headDrawn() { headDraws++ }
    fun shadowDrawn() { shadows++ }
    fun baseDrawn() { bases++ }
    fun ribbonDrawn() { ribbons++ }
    fun layersRecorded(start: Long) { layerNanos += System.nanoTime() - start }

    fun record() {
        val submissionNanos = layerNanos - spotPrepareNanos - headPrepareNanos
        mark("SM.wrap.work i=$id s=$spotSamples d=$spotDraws h=$headPlacements" +
            " hd=$headDraws sh=$shadows b=$bases r=$ribbons sp=$spotPrepareNanos" +
            " hp=$headPrepareNanos su=$submissionNanos")
    }

    fun recordCompletion(observer: ((Long, Long) -> Unit)?) {
        observer?.invoke(id, SystemClock.elapsedRealtimeNanos())
    }

    companion object {
        private var sequence = 0L

        fun start(session: ClassicRendererSession, tracing: Boolean, observed: Boolean): WrapDrawWork? {
            if (!session.measureWrapWork || (!tracing && !observed)) return null
            val work = WrapDrawWork(++sequence)
            if (tracing) mark("SM.wrap.draw i=${work.id}")
            return work
        }

        private fun mark(name: String) {
            Trace.beginSection(name)
            Trace.endSection()
        }
    }
}
