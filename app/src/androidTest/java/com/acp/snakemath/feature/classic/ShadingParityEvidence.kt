package com.acp.snakemath.feature.classic

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.os.Build
import com.acp.snakemath.core.ui.drawing.BandBounds
import com.acp.snakemath.core.ui.drawing.BoardRect
import com.acp.snakemath.core.ui.drawing.RestoreGroup
import com.acp.snakemath.core.ui.drawing.RoutePoint
import com.acp.snakemath.core.ui.drawing.ShadingDraw
import com.acp.snakemath.core.ui.drawing.SnakeRenderPose
import java.io.File
import java.security.MessageDigest
import org.json.JSONObject

internal data class BoardDifference(
    val sameAs: Boolean, val count: Int = -1, val bounds: List<Int>? = null,
    val first: List<Int>? = null, val mask: Bitmap? = null, val problem: String? = null,
) {
    val comparable get() = problem == null && count >= 0 && sameAs == (count == 0)
    val equal get() = comparable && sameAs
}

private fun Bitmap.pixels() = IntArray(width * height).also { getPixels(it, 0, width, 0, 0, width, height) }

internal fun compareBoards(reference: Bitmap, candidate: Bitmap): BoardDifference {
    val same = reference.sameAs(candidate)
    val w = reference.width
    val h = reference.height
    if (w != candidate.width || h != candidate.height) return BoardDifference(same, problem = "size")
    if (reference.config != Bitmap.Config.ARGB_8888 || reference.config != candidate.config ||
        (Build.VERSION.SDK_INT >= 26 && (reference.colorSpace != candidate.colorSpace ||
            reference.colorSpace?.isSrgb != true))) return BoardDifference(same, problem = "format")
    val a = reference.pixels()
    val b = candidate.pixels()
    if (a.all { it == a[0] } || b.all { it == b[0] }) return BoardDifference(same, problem = "blank")
    var count = 0
    var first: List<Int>? = null
    var left = w
    var right = -1
    var top = h
    var bottom = -1
    for (i in a.indices) {
        val changed = a[i] != b[i]
        if (changed) {
            val x = i % w
            val y = i / w
            if (count++ == 0) first = listOf(x, y, a[i], b[i])
            left = minOf(left, x)
            right = maxOf(right, x)
            top = minOf(top, y)
            bottom = y
        }
        a[i] = if (changed) Color.MAGENTA else Color.TRANSPARENT
    }
    return BoardDifference(same, count, first?.let { listOf(left, top, right, bottom) }, first,
        Bitmap.createBitmap(a, w, h, Bitmap.Config.ARGB_8888),
        if (same != (count == 0)) "sameAs disagrees with ARGB enumeration" else null)
}

internal fun validCapture(image: Bitmap, previous: Bitmap?, expected: String, actual: String?,
    ids: List<Int>, seen: MutableSet<Int>): Boolean {
    val fresh = ids.map { it > 0 && seen.add(it) }
    return fresh.singleOrNull() == true && expected == actual && (previous == null || !image.sameAs(previous)) &&
        image.config == Bitmap.Config.ARGB_8888 && image.pixels().let { pixels -> pixels.any { it != pixels[0] } }
}

internal fun stableDifference(refs: List<Bitmap>, candidates: List<Bitmap>) =
    refs.size == 4 && candidates.size == 4 &&
        refs.all { it.sameAs(refs.first()) } && candidates.all { it.sameAs(candidates.first()) } &&
        compareBoards(refs.first(), candidates.first()).let { it.comparable && !it.sameAs }

internal fun recoveredTwice(reference: Bitmap, candidate: Bitmap, cycles: List<Pair<Bitmap, Bitmap>>) =
    cycles.size == 2 && !reference.sameAs(candidate) && cycles.all { (restored, skipped) ->
        compareBoards(reference, restored).equal && compareBoards(candidate, skipped).equal
    }

private fun RoutePoint.xy() = listOf(x, y)
private fun BoardRect.edges() = listOf(left, top, right, bottom)
private fun BandBounds.record() = listOf(middle?.edges(), head?.edges(), tail?.edges())

internal fun SnakeRenderPose.location(ordinal: Long): List<Int> {
    val p = history.visits.single { it.ordinal == ordinal }.point
    return listOf(Math.floorMod(kotlin.math.floor(p.x).toInt(), history.board.columns),
        Math.floorMod(kotlin.math.floor(p.y).toInt(), history.board.rows))
}

private fun ShadingDraw.record() = mapOf(
    "id" to id, "sample" to sample, "identity" to identity, "phase" to phase,
    "size" to listOf(width, height), "playable" to layout.playable.edges(), "cellPx" to layout.cellPx,
    "grid" to listOf(pose.history.board.columns, pose.history.board.rows),
    "head" to pose.history.headOrdinal, "tail" to pose.history.tailOrdinal,
    "visits" to pose.history.visits.map { listOf(it.ordinal, it.point.x, it.point.y) },
    "heading" to pose.committedHeading.name, "move" to pose.plannedMove?.toString(),
    "firstInterval" to pose.firstInterval, "apples" to apples.map { listOf(it.cell.x, it.cell.y) },
    "translations" to translations.map { it.xy() }, "countsMatch" to countsMatch(),
    "observed" to observed?.let { listOf(it.first, it.second, it.third) },
    "copies" to decisions.map {
        mapOf("offset" to it.offset.xy(), "original" to it.original, "returned" to it.returned,
            "cellPx" to it.cellPx, "bounds" to it.bounds.record(), "translated" to it.translated.record())
    },
)

internal data class Sample(val name: String, val image: Bitmap, val draws: List<ShadingDraw>, val valid: Boolean) {
    val decisions get() = draws.singleOrNull()?.decisions.orEmpty()
    fun skipped() = decisions.flatMap { copy ->
        listOf(1, 2).filter { copy.original and it == 0 }.map { RestoreGroup(copy.offset, it) }
    }

    fun changedOnly(group: RestoreGroup?, baseline: Sample): Boolean =
        valid && baseline.valid && decisions.isNotEmpty() && decisions == baseline.decisions.map {
            val bits = group?.takeIf { g -> g.offset == null || g.offset == it.offset }?.bits ?: 0
            it.copy(returned = it.original or bits)
        }
}

/** All I/O and comparisons happen on the instrumentation thread after capture. */
internal class ParityEvidence(private val dir: File) {
    private val seen = mutableSetOf<Int>()
    private val samples = mutableListOf<Map<String, Any?>>()
    private val comparisons = mutableListOf<Map<String, Any?>>()
    private val files = mutableMapOf<String, String>()
    val outcomes = mutableMapOf<String, String>()

    private fun save(name: String, image: Bitmap): String {
        val file = File(dir, "$name.png")
        check(file.createNewFile())
        file.outputStream().use { check(image.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        val decoded = checkNotNull(BitmapFactory.decodeFile(file.path))
        check(decoded.width == image.width && decoded.height == image.height &&
            decoded.pixels().contentEquals(image.pixels())) { "PNG round trip failed for $name" }
        decoded.recycle()
        files[file.name] = MessageDigest.getInstance("SHA-256").digest(file.readBytes())
            .joinToString("") { "%02x".format(it) }
        return file.name
    }

    fun capture(name: String, mode: String, pose: SnakeRenderPose, phase: Float, widthDp: Int,
        group: RestoreGroup?, image: Bitmap, draws: List<ShadingDraw>, previous: Sample?): Sample {
        val actual = draws.singleOrNull()
        val identity = "run=test-shading mode=$mode"
        val valid = validCapture(image, previous?.image, identity, actual?.identity, draws.map { it.id }, seen) &&
            actual != null && actual.sample == name && actual.pose == pose && actual.phase == phase &&
            actual.width == image.width && actual.height == image.height && actual.countsMatch() &&
            actual.apples.singleOrNull()?.cell == ClassicRendererReplayCourse.TWO_AXIS_WRAP.apple &&
            actual.decisions.all {
                val bits = group?.takeIf { g -> g.offset == null || g.offset == it.offset }?.bits ?: 0
                it.returned == (it.original or bits) && (mode != "reference" || it.original == 3)
            }
        samples += mapOf("name" to name, "mode" to mode, "widthDp" to widthDp, "phase" to phase,
            "ordinal" to pose.history.headOrdinal, "valid" to valid, "previous" to previous?.name,
            "repeatedPrevious" to (previous != null && image.sameAs(previous.image)),
            "size" to listOf(image.width, image.height), "config" to image.config.toString(),
            "colorSpace" to if (Build.VERSION.SDK_INT >= 26) image.colorSpace?.toString() else "unavailable",
            "restore" to group?.let { listOf(it.offset?.xy(), it.bits) },
            "draws" to draws.map { it.record() }, "png" to save(name, image))
        return Sample(name, image, draws, valid)
    }

    fun compare(a: Sample, b: Sample): Boolean {
        val diff = compareBoards(a.image, b.image)
        val mask = diff.mask?.let { save("diff${comparisons.size}", it) }
        comparisons += mapOf("a" to a.name, "b" to b.name, "sameAs" to diff.sameAs,
            "comparable" to diff.comparable, "problem" to diff.problem, "count" to diff.count,
            "bounds" to diff.bounds, "first" to diff.first, "mask" to mask)
        diff.mask?.recycle()
        return diff.equal
    }

    fun finish() {
        File(dir, "manifest.json").writeText(JSONObject(mapOf("runId" to dir.name, "samples" to samples,
            "comparisons" to comparisons, "sha256" to files, "outcomes" to outcomes)).toString())
    }
}
