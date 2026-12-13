package com.acp.snakemath.core.ui.drawing

import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.staticCompositionLocalOf

internal typealias BoardProbe = ShadingParityProbe
internal val LocalShadingParityProbe = staticCompositionLocalOf<ShadingParityProbe?> { null }

@Composable
internal fun boardProbe() = LocalShadingParityProbe.current

internal data class RestoreGroup(val offset: RoutePoint?, val bits: Int) {
    init { require(if (offset == null) bits == 3 else bits == 1 || bits == 2) }
}

internal data class BandBounds(val middle: BoardRect?, val head: BoardRect?, val tail: BoardRect?) {
    fun translated(by: RoutePoint): BandBounds {
        fun BoardRect.shift() = BoardRect(left + by.x, top + by.y, right + by.x, bottom + by.y)
        return BandBounds(middle?.shift(), head?.shift(), tail?.shift())
    }
}

internal data class CopyDecision(
    val offset: RoutePoint, val original: Int, val returned: Int, val cellPx: Double,
    val bounds: BandBounds, val translated: BandBounds,
)

internal data class ShadingDraw(
    val id: Int, val sample: String, val identity: String, val pose: SnakeRenderPose,
    val apples: List<RenderApple>, val width: Int, val height: Int, val layout: BoardLayout,
    val phase: Float, val translations: List<RoutePoint>, val decisions: List<CopyDecision>,
    val observed: Triple<Int, Int, Int>?,
) {
    fun countsMatch() = translations.isNotEmpty() && translations == decisions.map { it.offset } &&
        observed == Triple(translations.size, 28 * decisions.count { it.returned and 1 != 0 },
            28 * decisions.count { it.returned and 2 != 0 })
}

/** Owned by one instrumented fixture. All accesses run on the UI thread. */
internal class ShadingParityProbe {
    private var sequence = 0
    private val requested = mutableStateOf<Pair<String, RestoreGroup?>>("" to null)
    private var active = ""
    private var observed: Triple<Int, Int, Int>? = null
    val draws = mutableListOf<ShadingDraw>()
    var restore: RestoreGroup? = null
    val copies = mutableListOf<CopyDecision>()

    fun request(name: String, group: RestoreGroup?) {
        requested.value = name to group
    }

    // Read the request during composition, alongside mode, pose and size. Reading it
    // in begin() also invalidates the previous board before recomposition completes.
    fun phaseProvider(phase: Float): () -> Float {
        val (name, group) = requested.value
        return {
            active = name
            restore = group
            phase
        }
    }

    fun begin() {
        sequence++
        copies.clear()
        observed = null
    }

    fun observe(count: Int, fixed: Int, moving: Int) {
        observed = Triple(count, fixed, moving)
    }

    fun finish(session: ClassicRendererSession, pose: SnakeRenderPose, apples: List<RenderApple>,
        width: Float, height: Float, layout: BoardLayout, phase: Float, translations: List<RoutePoint>) {
        draws += ShadingDraw(sequence, active, session.identity, pose, apples, width.toInt(), height.toInt(),
            layout, phase, translations.toList(), copies.toList(), observed)
    }

    fun decide(offset: RoutePoint, original: Int, cellPx: Double, bounds: BandBounds): Int {
        val extra = restore?.takeIf { it.offset == null || it.offset == offset }?.bits ?: 0
        val returned = original or extra
        copies += CopyDecision(offset, original, returned, cellPx, bounds, bounds.translated(offset))
        return returned
    }
}
