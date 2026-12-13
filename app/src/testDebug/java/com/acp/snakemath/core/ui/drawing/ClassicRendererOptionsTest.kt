package com.acp.snakemath.core.ui.drawing

import org.junit.Assert.assertEquals
import org.junit.Test

class ClassicRendererOptionsTest {
    @Test fun visibleShadingKeepsBothClipsAndAllArt() {
        assertEquals("visible_shading", ClassicRendererOptions.resolve("visible_shading").mode)
        assertEquals(
            ClassicRendererOptions.Reference.copy(mode = "visible_shading", cullShading = true),
            ClassicRendererOptions.resolve("visible_shading"),
        )
    }

    @Test fun missingAndUnknownModesResolveToReference() {
        val reference = ClassicRendererOptions("reference", true, true, true, false)
        for (requested in listOf(null, "", "unknown", "REFERENCE", "flat_clipped ")) {
            assertEquals(reference, ClassicRendererOptions.resolve(requested))
        }
    }

    @Test fun eachModeSelectsOnlyItsApprovedDrawChanges() {
        val options = listOf(
            ClassicRendererOptions("reference", true, true, true, false),
            ClassicRendererOptions("flat_clipped", false, true, true, false),
            ClassicRendererOptions("flat_unclipped", false, false, true, false),
            ClassicRendererOptions("shaded_unclipped", true, false, true, false),
            ClassicRendererOptions("flat_unclipped_no_head", false, false, false, false),
            ClassicRendererOptions("retained_board", true, true, true, true),
        )
        for (expected in options) {
            assertEquals(expected.mode, expected, ClassicRendererOptions.resolve(expected.mode))
        }
    }
}
