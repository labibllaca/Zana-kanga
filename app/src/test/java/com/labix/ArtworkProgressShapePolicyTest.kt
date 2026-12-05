package com.labix

import com.labix.navirom.ui.components.ArtworkProgressShape
import com.labix.navirom.ui.components.ArtworkProgressShapePolicy
import org.junit.Assert.assertEquals
import org.junit.Test

class ArtworkProgressShapePolicyTest {
    @Test
    fun vinylModeUsesCircularProgress() {
        assertEquals(ArtworkProgressShape.CIRCULAR, ArtworkProgressShapePolicy.shape(vinylEnabled = true))
    }

    @Test
    fun squareArtworkUsesRoundedRectangleProgress() {
        assertEquals(ArtworkProgressShape.ROUNDED_RECTANGLE, ArtworkProgressShapePolicy.shape(vinylEnabled = false))
    }

    @Test
    fun zeroProgressProducesEmptySegment() {
        assertEquals(0f, ArtworkProgressShapePolicy.segmentLength(progress = 0f, pathLength = 100f))
    }

    @Test
    fun progressSegmentIsClampedToPathLength() {
        assertEquals(0f, ArtworkProgressShapePolicy.segmentLength(progress = -0.25f, pathLength = 100f))
        assertEquals(100f, ArtworkProgressShapePolicy.segmentLength(progress = 1f, pathLength = 100f))
        assertEquals(100f, ArtworkProgressShapePolicy.segmentLength(progress = 1.25f, pathLength = 100f))
    }
}
