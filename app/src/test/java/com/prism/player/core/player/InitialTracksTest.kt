package com.prism.player.core.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class InitialTracksTest {
    private val off = TrackInfo("no", "关闭", isOff = true)
    private val original = TrackInfo("a", "原声", language = "eng")
    private val dub = TrackInfo("b", "配音", language = "zh")

    @Test fun matchesLanguageEvenWhenEngineReordersTracks() {
        val selected = TrackChoice("zho", "配音", "", position = 0, count = 2)
        assertEquals(dub, selected.resolve(listOf(off, original, dub)))
        assertNull(selected.resolve(listOf(off, original)))
    }

    @Test fun usesPositionOnlyForCompatibleCompleteTrackLists() {
        val second = original.copy(id = "c")
        val selected = TrackChoice("en", "原声", "", position = 1, count = 2)
        assertEquals(second, selected.resolve(listOf(off, original, second)))
        assertNull(selected.copy(count = 3).resolve(listOf(off, original, second)))
        assertNull(selected.copy(language = "ja").resolve(listOf(off, original, second)))
        assertNull(selected.copy(externalIndex = 5).resolve(listOf(off, original, second)))
    }
}
