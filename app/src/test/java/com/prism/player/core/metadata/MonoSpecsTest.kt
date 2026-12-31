package com.prism.player.core.metadata

import org.junit.Assert.assertEquals
import org.junit.Test

class MonoSpecsTest {
    @Test fun everyPreviewSlotIsDistinctAndRoundTrips() {
        assertEquals(64, MonoSpecs.marks.size)
        for (name in MonoSpecs.marks.keys) assertEquals(name, MonoSpecs.label(name))
    }

    @Test fun resolvesServerTagsWithoutConfusingDvdWithDolbyVision() {
        mapOf(
            "DV(P5)" to "VISION", "Dolby Vision" to "VISION", "DVDRip" to "DVDRip",
            "2160p" to "4K", "1080P" to "FHD", "720P" to "720P", "H.265" to "HEVC",
            "DTS-HD MA 7.1" to "DTS-HD MA", "E-AC-3 5.1" to "DD+",
            "TrueHD Atmos 7.1" to "ATMOS", "PCM_S24LE" to "PCM", "AV01" to "AV1",
            "Dolby Digital Plus" to "DD+", "HDR10+" to "HDR10+", "DTS:X" to "DTS:X"
        ).forEach { (raw, label) -> assertEquals(raw, label, MonoSpecs.label(raw)) }
    }
}
