package com.acp.snakemath.feature.classic

import android.graphics.Bitmap
import android.graphics.Color
import org.junit.Assert.*
import org.junit.Test

class ShadingParityEvidenceTest {
    private fun board() = Bitmap.createBitmap(3, 2, Bitmap.Config.ARGB_8888).apply {
        eraseColor(Color.BLACK)
        setPixel(0, 0, Color.GREEN)
    }

    @Test fun compareOriginalPixelsAndHighlightOnlyDifferences() {
        val ref = board()
        val other = board()
        assertTrue(compareBoards(ref, other).equal)
        other.setPixel(2, 0, Color.BLUE)
        other.setPixel(0, 1, Color.RED)
        val diff = compareBoards(ref, other)
        assertFalse(diff.sameAs)
        assertTrue(diff.comparable)
        assertEquals(2, diff.count)
        assertEquals(listOf(0, 0, 2, 1), diff.bounds)
        assertEquals(listOf(2, 0, Color.BLACK, Color.BLUE), diff.first)
        val mask = checkNotNull(diff.mask)
        for (i in 0..5) assertEquals(if (i in 2..3) Color.MAGENTA else 0, mask.getPixel(i % 3, i / 3))
    }

    @Test fun unusableCapturesBlockAttribution() {
        val ref = board()
        assertFalse(compareBoards(ref, Bitmap.createBitmap(2, 3, Bitmap.Config.ARGB_8888)).comparable)
        assertFalse(compareBoards(ref, Bitmap.createBitmap(3, 2, Bitmap.Config.RGB_565)).comparable)
        assertFalse(compareBoards(ref, Bitmap.createBitmap(3, 2, Bitmap.Config.ARGB_8888)).comparable)
        assertFalse(compareBoards(ref, ref).copy(sameAs = false).comparable)
        val seen = mutableSetOf<Int>()
        fun valid(ids: List<Int>, mode: String = "reference", previous: Bitmap? = null) =
            validCapture(ref, previous, "reference", mode, ids, seen)
        assertTrue(valid(listOf(1)))
        assertFalse(valid(listOf(1)))
        assertFalse(valid(emptyList()))
        assertFalse(valid(listOf(2, 3)))
        assertFalse(valid(listOf(4), "visible_shading"))
        assertFalse(valid(listOf(5), previous = board()))
    }

    @Test fun unstableControlsOrFailedReinstatementBlockAttribution() {
        val ref = board()
        val candidate = board().apply { setPixel(1, 1, Color.BLUE) }
        val refs = List(4) { ref }
        val candidates = List(4) { candidate }
        assertTrue(stableDifference(refs, candidates))
        assertFalse(stableDifference(refs, candidates.drop(1) + ref))
        assertFalse(stableDifference(refs, refs))
        assertFalse(stableDifference(refs.take(2), candidates.take(2)))
        val good = ref to candidate
        assertTrue(recoveredTwice(ref, candidate, listOf(good, good)))
        assertFalse(recoveredTwice(ref, candidate, listOf(good)))
        assertFalse(recoveredTwice(ref, candidate, listOf(good, ref to ref)))
    }
}
