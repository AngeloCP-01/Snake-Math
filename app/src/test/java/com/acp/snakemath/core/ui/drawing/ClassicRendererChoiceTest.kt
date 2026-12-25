package com.acp.snakemath.core.ui.drawing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The choice every build makes for a live round (DD-063). */
class ClassicRendererChoiceTest {
    @Test fun ordinaryPlayUsesTheMeshFromApi29() {
        val mesh = ordinaryRendererSession(29)
        assertEquals("canvas_mesh", mesh.options.mode)
        assertEquals(ClassicRendererOptions.Reference.copy(mode = "canvas_mesh"), mesh.options)
        assertNull(mesh.runId)
    }

    @Test fun android9AndOlderKeepTheReferenceRenderer() {
        for (sdk in listOf(23, 28)) assertEquals(ClassicRendererSession(), ordinaryRendererSession(sdk))
        assertEquals("reference", ordinaryRendererSession(28).options.mode)
    }

    @Test fun meshNeedsApi29AndAHardwareCanvas() {
        assertTrue(useClassicMesh("canvas_mesh", true, 29, true))
        assertFalse(useClassicMesh("canvas_mesh", true, 28, true))
        assertFalse(useClassicMesh("canvas_mesh", true, 34, false))
        assertFalse(useClassicMesh("canvas_mesh", false, 34, true))
        assertFalse(useClassicMesh("reference", true, 34, true))
    }
}
