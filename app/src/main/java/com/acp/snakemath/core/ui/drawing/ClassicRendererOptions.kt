package com.acp.snakemath.core.ui.drawing

internal data class ClassicRendererOptions(
    val mode: String = "reference",
    val shadeBody: Boolean = true,
    val clipBody: Boolean = true,
    val drawHead: Boolean = true,
    val retainBoard: Boolean = false,
    val cullShading: Boolean = false,
) {
    companion object {
        val Reference = ClassicRendererOptions()
    }
}

internal data class ClassicRendererSession(
    val options: ClassicRendererOptions = ClassicRendererOptions.Reference,
    val runId: String? = null,
    val measureWrapWork: Boolean = false,
    val measureMeshWork: Boolean = false,
) {
    val identity = "run=${runId ?: "-"} mode=${options.mode}"
}
