package com.acp.snakemath.core.ui.drawing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ClassicRendererOptionsTest {
    @Test fun meshRequiresSupportedClassicDraw() {
        assertFalse(useClassicMesh("canvas_mesh", true, 28, true))
        assertFalse(useClassicMesh("canvas_mesh", true, 34, false))
        assertFalse(useClassicMesh("canvas_mesh", false, 34, true))
        assertFalse(useClassicMesh("reference", true, 34, true))
        assertTrue(useClassicMesh("canvas_mesh", true, 29, true))

        assertEquals("canvas_mesh", rendererLaunchSelection("canvas_mesh", "T020-run").options.mode)
        assertEquals("reference", rendererLaunchSelection("unknown", "T020-run").options.mode)
        for (id in listOf(null, "", "bad id", "a".repeat(33))) {
            // The requested mode is ignored: a launch without a valid run ID is ordinary play.
            assertEquals(ordinaryRendererSession(29), rendererLaunchSelection("flat_clipped", id, sdk = 29))
            assertEquals(ClassicRendererSession(), rendererLaunchSelection("canvas_mesh", id, sdk = 28))
        }
    }

    @Test fun ordinaryPlayUsesTheMeshFromApi29() {
        assertEquals(ClassicRendererSession(), ordinaryRendererSession(28))
        val mesh = ordinaryRendererSession(29)
        assertEquals("canvas_mesh", mesh.options.mode)
        assertNull(mesh.runId)
        assertNull(ordinaryRendererSession(28).runId)
        assertEquals(mesh, rendererLaunchSelection(null, null, sdk = 29))
    }

    @Test fun explicitReferenceLaunchStaysReference() {
        val explicit = rendererLaunchSelection("reference", "T024-run", sdk = 29)
        assertEquals("reference", explicit.options.mode)
        assertEquals("T024-run", explicit.runId)
    }

    @Test fun ordinaryPlayCanCountMeshWorkFromApi29() {
        assertTrue(rendererLaunchSelection(null, null, meshWork = true, sdk = 29).measureMeshWork)
        assertFalse(rendererLaunchSelection(null, null, sdk = 29).measureMeshWork)
        assertFalse(rendererLaunchSelection(null, null, meshWork = true, sdk = 28).measureMeshWork)
    }

    @Test fun repeatWorkRequiresExplicitReferenceOptInAndValidRunId() {
        assertTrue(wrapWorkRequested(true, "reference", "T018-run"))
        assertFalse(wrapWorkRequested(false, "reference", "T018-run"))
        for (mode in listOf(null, "unknown", "visible_shading", "wrap_candidate")) {
            assertFalse(wrapWorkRequested(true, mode, "T018-run"))
        }
        for (id in listOf(null, "", "bad id", "a".repeat(33))) {
            assertFalse(wrapWorkRequested(true, "reference", id))
        }
    }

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
