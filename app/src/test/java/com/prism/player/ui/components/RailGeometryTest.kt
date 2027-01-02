package com.prism.player.ui.components

import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Test

class RailGeometryTest {
    private val rail = RailGeometry(itemSize = 56, gap = 4, inset = 6, tabCount = 4)

    @Test fun positionTracksTheFingerAndClampsAtTheEnds() {
        assertEquals(0f, rail.positionAt(-100f), 0f)
        assertEquals(0.25f, rail.positionAt(49f), 0f)
        assertEquals(1.5f, rail.positionAt(124f), 0f)
        assertEquals(3f, rail.positionAt(500f), 0f)
        assertEquals(listOf(0, 1, 2, 3, 2, 1, 0),
            listOf(34, 94, 154, 214, 154, 94, 34).map { rail.positionAt(it.toFloat()).roundToInt() })
    }

    @Test fun releaseChoosesTheNearestTabAcrossEachGap() {
        for (index in 0..2) {
            val boundary = 64f + rail.step * index
            assertEquals(index, rail.positionAt(boundary - 0.1f).roundToInt())
            assertEquals(index + 1, rail.positionAt(boundary + 0.1f).roundToInt())
        }
    }

    @Test fun fractionalDensityUsesIndividuallyRoundedLayoutDimensions() {
        val scaled = RailGeometry(itemSize = 147, gap = 11, inset = 16, tabCount = 4)
        assertEquals(158, scaled.step)
        assertEquals(3f, scaled.positionAt(563.5f), 0f)
    }
}
