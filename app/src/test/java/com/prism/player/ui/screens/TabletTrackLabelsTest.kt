package com.prism.player.ui.screens

import com.prism.player.core.player.InitialTracks
import com.prism.player.core.player.TrackInfo
import com.prism.player.core.server.MediaStreamDetail
import com.prism.player.core.settings.SeriesTrackPreference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TabletTrackLabelsTest {
    private val audio = listOf(
        MediaStreamDetail("Audio", "英语 5.1", language = "eng", isDefault = true),
        MediaStreamDetail("Audio", "AAC 2.0", language = "zho")
    )
    private val subs = listOf(
        MediaStreamDetail("Subtitle", "English", language = "eng", isDefault = true),
        MediaStreamDetail("Subtitle", "繁中", language = "zh-Hant"),
        MediaStreamDetail("Subtitle", "简体", language = "zh-Hans")
    )

    @Test fun labelsUseLanguageEvenWhenTitleContainsOnlyCodec() {
        assertTrue(audio[0].trackLabel().startsWith("英文"))
        assertEquals("中文 · AAC 2.0", audio[1].trackLabel())
        assertEquals("繁体中文", subs[1].languageName())
        assertEquals("简体中文", subs[2].languageName())
        assertEquals("日语", MediaStreamDetail("Audio", "AAC", language = "und", displayLanguage = "Japanese").languageName())
        assertEquals("未标注语言", MediaStreamDetail("Audio", "自动", language = "und").trackLabel())
    }

    @Test fun rememberedAudioTakesPriorityOverPreferredLanguageAndFileDefault() {
        assertEquals(0, audio.preferredTrackIndex(null, "auto", false))
        assertEquals(1, audio.preferredTrackIndex(null, "chi", false))
        val saved = SeriesTrackPreference(audioLang = "eng")
        assertEquals(0, audio.preferredTrackIndex(saved, "chi", false))
    }

    @Test fun subtitleSummaryHonorsOffAndUsesExistingLanguageRanking() {
        assertEquals(2, subs.preferredTrackIndex(null, "chi", true))
        assertEquals(0, subs.preferredTrackIndex(null, "auto", true))
        assertEquals(-1, subs.preferredTrackIndex(SeriesTrackPreference(subOff = true), "chi", true))
        assertEquals(-1, subs.preferredTrackIndex(SeriesTrackPreference(subLang = "eng"), "off", true))
        assertEquals(-1, emptyList<MediaStreamDetail>().preferredTrackIndex(null, "chi", true))
    }

    @Test fun preferredSubtitleReachesPlayerEvenWithoutOpeningMenu() {
        val launch = InitialTracks().withDefaultSubtitle(subs, null, "chi")
        val choice = requireNotNull(launch.subtitle)
        assertEquals(2, choice.position)
        assertEquals(subs.choiceAt(2), choice)
        val playerTracks = listOf(
            TrackInfo("off", "关闭", isOff = true),
            TrackInfo("en", "English", language = "eng", isSelected = true),
            TrackInfo("simp", "简体", language = "zh"),
            TrackInfo("trad", "繁中", language = "zh")
        )
        assertEquals("simp", choice.resolve(playerTracks)?.id)
    }

    @Test fun manualChoicesWinAndResetRestoresSavedSubtitle() {
        val saved = SeriesTrackPreference(subLang = "eng")
        val manual = InitialTracks(audio = audio.choiceAt(1), subtitle = subs.choiceAt(1))
        assertEquals(manual, manual.withDefaultSubtitle(subs, saved, "chi"))
        val reset = manual.copy(subtitle = null).withDefaultSubtitle(subs, saved, "chi")
        assertEquals(subs.choiceAt(0), reset.subtitle)
        assertEquals(manual.audio, reset.audio)
        val off = InitialTracks(subtitlesOff = true)
        assertEquals(off, off.withDefaultSubtitle(subs, saved, "chi"))
        assertEquals(off, InitialTracks().withDefaultSubtitle(subs, saved, "off"))
        assertEquals(off, InitialTracks().withDefaultSubtitle(subs, SeriesTrackPreference(subOff = true), "chi"))
        assertEquals(off, InitialTracks().withDefaultSubtitle(subs.drop(1), null, "auto"))
    }

    @Test fun externalSubtitlesKeepTheirServerIndexAndEmbeddedOrder() {
        val external = subs[2].copy(isExternal = true, serverIndex = 17)
        val streams = listOf(audio[0], external.copy(serverIndex = null), external, subs[0])
        val available = streams.availableSubtitles(embedded = true, external = true)
        val launch = InitialTracks().withDefaultSubtitle(available, null, "chi")
        assertEquals(external.serverIndex, launch.subtitle?.externalIndex)
        assertEquals(0, requireNotNull(launch.subtitle).position)
        val embedded = requireNotNull(InitialTracks().withDefaultSubtitle(available, null, "eng").subtitle)
        assertEquals(1, embedded.position)
        assertEquals(0, embedded.embeddedPosition)
        assertEquals(1, embedded.count)
        assertEquals(listOf(subs[0]), streams.availableSubtitles(embedded = true, external = false))
        assertEquals(listOf(external), streams.availableSubtitles(embedded = false, external = true))
    }

    @Test fun loadingMetadataDoesNotForceSubtitlesOff() {
        val launch = InitialTracks().withDefaultSubtitle(emptyList(), null, "chi")
        assertNull(launch.subtitle)
        assertFalse(launch.subtitlesOff)
    }
}
