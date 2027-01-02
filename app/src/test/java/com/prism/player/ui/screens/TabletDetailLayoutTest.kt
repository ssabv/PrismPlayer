package com.prism.player.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TabletDetailLayoutTest {
    @Test fun horizontalCardsFitTheViewportAndLeaveRoomForBothHeroColumns() {
        for (width in 760..2000) {
            val layout = TabletDetailLayout(width)
            val available = width - 2 * layout.margin
            assertTrue(layout.episodeWidth in 244..296)
            assertTrue(layout.episodeWidth * 2 + layout.gap < available)
            assertTrue(layout.personSize in 125..165)
            assertTrue(layout.posterWidth in 144..184)
            assertTrue(available - layout.panelWidth - layout.margin >= 390)
            val centered = layout.margin + layout.episodeCenterOffset + layout.episodeWidth / 2
            assertTrue(kotlin.math.abs(centered - width / 2) <= 1)
        }
        assertEquals(244, TabletDetailLayout(760).episodeWidth)
        assertEquals(296, TabletDetailLayout(1600).episodeWidth)
    }

    @Test fun episodeMarkersStayTogetherInFilenames() {
        val marker = "第\u20601\u20602\u2060集"
        assertEquals("$marker 归来", keepEpisodeNumberTogether("第 12 集 归来"))
        assertEquals("剧名.$marker.1080p.mkv", keepEpisodeNumberTogether("剧名.第12集.1080p.mkv"))
        assertEquals("S01E12.mkv", keepEpisodeNumberTogether("S01E12.mkv"))
    }

    @Test fun filenameDecodesChineseWithoutTreatingPlusAsASpace() {
        assertEquals("中文 + 4K.mkv", versionFileName("/media/%E4%B8%AD%E6%96%87%20+%204K.mkv?x=1", ""))
        assertEquals("中文+100%.mp4", versionFileName("D:\\series\\中文%2B100%.mp4", ""))
        assertEquals("中文.mkv", versionFileName(null, "%E4%B8%AD%E6%96%87.mkv"))
        assertEquals("默认版本", versionFileName(null, ""))
    }
}
