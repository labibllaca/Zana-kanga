package com.labix.navirom.ui.components

internal enum class ArtworkProgressShape {
    CIRCULAR,
    ROUNDED_RECTANGLE
}

internal object ArtworkProgressShapePolicy {
    fun shape(vinylEnabled: Boolean): ArtworkProgressShape =
        if (vinylEnabled) ArtworkProgressShape.CIRCULAR else ArtworkProgressShape.ROUNDED_RECTANGLE

    fun segmentLength(progress: Float, pathLength: Float): Float =
        pathLength * progress.coerceIn(0f, 1f)
}
