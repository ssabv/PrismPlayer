package com.prism.player.ui.screens

import com.prism.player.core.player.DetailTrackChoice
import com.prism.player.core.player.TrackInfo
import com.prism.player.core.server.MediaItem
import com.prism.player.core.server.MediaServerConfig
import com.prism.player.core.server.MediaStreamDetail
import com.prism.player.core.server.MediaTechSpecs
import com.prism.player.core.server.MediaVersionOption
import com.prism.player.core.server.ServerProtocol
import com.prism.player.core.settings.PortableSettings
import com.prism.player.core.settings.PrismSettings
import com.prism.player.core.settings.TabletMode
import com.prism.player.ui.theme.enabledForWindow
import com.prism.player.ui.theme.prismAdaptiveInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TabletLayoutTest {
    private fun window(
        width: Int,
        height: Int,
        smallest: Int = minOf(width, height),
        mode: TabletMode = TabletMode.AUTO
    ) = prismAdaptiveInfo(width, height, smallest, mode.enabledForWindow(width, height, smallest))

    @Test fun autoModeUsesWindowSizeAndHonorsOverrides() {
        assertFalse(window(900, 412).tabletModeEnabled)
        assertTrue(window(840, 480).useNavigationRail)
        assertTrue(window(760, 480, mode = TabletMode.ON).useSplitPane)
        val disabled = window(1280, 800, mode = TabletMode.OFF)
        assertFalse(disabled.useNavigationRail)
        assertFalse(disabled.useSplitPane)
        assertEquals(1, disabled.detailEpisodeColumns(1f))
        assertEquals(3, disabled.posterColumns())
    }

    @Test fun splitScreenAndLargeFontsKeepEpisodeTitlesReadable() {
        val narrow = window(520, 900, smallest = 800)
        assertFalse(narrow.isTabletActive)
        assertEquals(1, narrow.detailEpisodeColumns(1f))
        assertEquals(3, window(600, 800).detailEpisodeColumns(1f))
        assertEquals(5, window(1024, 479, smallest = 800).detailEpisodeColumns(1f))
        val portrait = window(800, 1280)
        assertEquals(4, portrait.detailEpisodeColumns(1f))
        assertEquals(2, portrait.detailEpisodeColumns(1.5f))
        assertFalse(portrait.useNavigationRail)
        val landscape = window(1280, 800)
        assertEquals(6, landscape.detailEpisodeColumns(1f))
        assertTrue(landscape.useNavigationRail)
        assertTrue(landscape.posterColumns() > portrait.posterColumns())
    }

    @Test fun episodeGroupsUseFilteredPositionsAndKeepAnOddTail() {
        val episodes = (1..41 step 2).map {
            MediaItem(id = it.toString(), name = "Episode $it", type = "Episode", episodeNumber = it)
        }
        assertTrue(buildEpisodeRangeGroups(emptyList()).isEmpty())
        assertTrue(buildEpisodeRangeGroups(episodes.take(10)).isEmpty())
        val groups = buildEpisodeRangeGroups(episodes.reversed())
        assertEquals(listOf("41–23", "21–3", "1"), groups.map { it.label })
        assertEquals(listOf(0, 10, 20), groups.map { it.startListIndex })
        assertEquals(listOf(0, 5, 10), groups.map { it.startRow(2) })
        assertEquals(listOf(0, 10, 20), groups.map { it.startRow(1) })
        assertEquals(listOf(0, 1, 2), groups.map { it.groupIndex })
    }

    @Test fun detailDefaultsArePortable() {
        val settings = PrismSettings()
        assertTrue(settings.tabletWideDetails)
        assertTrue(settings.tabletEpisodeGrid)
        assertFalse(settings.tabletSlideTransitions)
        assertFalse(settings.detailVersionDropdowns)
        assertFalse(settings.squareCastAvatars)
        assertFalse(settings.enableListOverscroll)
        assertTrue(PortableSettings.keys.containsAll(listOf(
            "tabletWideDetails", "tabletEpisodeGrid", "tabletSlideTransitions",
            "detailVersionDropdowns", "squareCastAvatars", "enableListOverscroll"
        )))
    }

    @Test fun dropdownKeepsFileNameAndSpecs() {
        val option = MediaVersionOption(
            id = "a", server = MediaServerConfig("s", "库", ServerProtocol.EMBY, "", "", "", ""),
            item = MediaItem(id = "film", name = "影片", type = "Movie"),
            mediaSourceId = "file", versionName = "备用名称",
            techSpecs = MediaTechSpecs(resolutionLabel = "4K", videoCodecLabel = "HEVC"),
            bitrateMbps = 13.0, sizeBytes = 2_684_354_560L,
            filePath = "movies/影片.2026.Directors.Cut.mkv"
        )
        assertEquals("影片.2026.Directors.Cut.mkv\n4K HEVC / 2.5 GB / 13.0 Mbps", option.fileLabel())
        assertEquals("备用名称", option.copy(filePath = null).fileLabel().substringBefore('\n'))
    }

    @Test fun explicitTracksUseEngineIdsAndRespectLanguage() {
        val stream = MediaStreamDetail(type = "Audio", displayTitle = "English", language = "eng", codec = "AAC")
        val choice = DetailTrackChoice(stream, ordinal = 1)
        val off = TrackInfo("no", "关闭", isOff = true)
        val en = TrackInfo("2_0", "English", language = "en", codec = "audio/mp4a-latm")
        val ja = TrackInfo("4_0", "Japanese", language = "ja")
        assertEquals(en, choice.match(listOf(off, en, ja)))
        assertEquals(null, choice.match(listOf(off, ja, ja)))
        val second = en.copy(id = "7")
        assertEquals(second, choice.match(listOf(off, en, second)))
    }
}
