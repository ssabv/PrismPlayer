package com.prism.player.core.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackRegressionTest {
    @Test fun portableBackupExcludesConnectionAndIdentityData() {
        val keys = com.prism.player.core.settings.PortableSettings.keys
        assertTrue(keys.containsAll(listOf("themeMode", "dolbyOutputPolicy", "mpvPreferHdrBase")))
        assertTrue(keys.none { it.contains(Regex("(?i)key|token|cookie|account|url|sources|server|header|history|password|device")) })
    }

    @Test fun sessionOnlyPushesOnChangeDriftOrHeartbeat() {
        fun update(ms: Long, pos: Long, playing: Boolean = true) =
            PlaybackMediaSessionLogic.shouldPushPlaybackStateUpdate(
                true, false, 1f, "a", false, false, 0, 0,
                playing, false, 1f, "a", false, false, pos, ms)
        assertTrue(!update(500, 500))
        assertTrue(update(500, 500, false))
        assertTrue(update(1000, 30000))
        assertTrue(update(16000, 16000))
    }

    @Test fun hdrPreferenceProtectsP5AndUnknownProfiles() {
        val base = DolbyOutputPolicy.HDR_BASE_FALLBACK
        for (profile in listOf(DvProfile.PROFILE_5, DvProfile.NONE, DvProfile.OTHER_DV)) {
            assertEquals(DolbyOutputPolicy.AUTO, DolbyVisionPolicyLogic.effectivePolicy(base, profile))
        }
        assertEquals(DvDecoderDecision.NATIVE_DV_ONLY,
            DolbyVisionPolicyLogic.selectDecoderStrategy(DvProfile.PROFILE_5, base, true, true))
        assertEquals(DvDecoderDecision.REJECT_UNSUPPORTED_P5,
            DolbyVisionPolicyLogic.selectDecoderStrategy(DvProfile.PROFILE_5, base, false, true))
    }

    @Test fun hdrPreferenceChoosesBaseOnlyOnCompatibleProfiles() {
        for (profile in listOf(DvProfile.PROFILE_7, DvProfile.PROFILE_8)) {
            assertEquals(DvDecoderDecision.HEVC_BASE_ONLY, DolbyVisionPolicyLogic.selectDecoderStrategy(
                profile, DolbyOutputPolicy.HDR_BASE_FALLBACK, true, true))
            assertEquals(DvDecoderDecision.NATIVE_DV_ONLY, DolbyVisionPolicyLogic.selectDecoderStrategy(
                profile, DolbyOutputPolicy.HDR_BASE_FALLBACK, true, false))
        }
    }

    @Test fun mpvBaseFilterRequiresPositiveProfileAndOptIn() {
        for (profile in listOf(null, 0, 5, 7, 8, 9)) {
            assertEquals(profile == 7 || profile == 8, DolbyVisionPolicyLogic.useMpvBase(true, profile, false))
            assertTrue(!DolbyVisionPolicyLogic.useMpvBase(true, profile, true))
            assertTrue(!DolbyVisionPolicyLogic.useMpvBase(false, profile, false))
        }
    }

    @Test fun seekUsesExtractorCursorForVariableBitrate() {
        val state = DiskPrefetchLogic.computeMedia3DiskCacheState(
            positionMs = 30_000, durationMs = 100_000, ramBufferedMs = 40_000,
            spans = listOf(0L to 100L, 700L to 800L, 750L to 850L),
            totalContentBytes = 1_000, bitrateBps = 0, readEndBytes = 700
        )
        assertEquals(70_000L, state.contiguousEndMs)
        assertEquals(150L, state.contiguousForwardBytes)
        assertEquals(250L, state.totalCachedBytes)
        assertEquals(0.4f, state.normalizedRanges.last().first, 0.00001f)
    }

    @Test fun distantDataDoesNotBridgeAnUncachedHole() {
        val state = DiskPrefetchLogic.computeMedia3DiskCacheState(
            10_000, 100_000, 20_000, listOf(0L to 99L, 101L to 200L), 500, 0, 100
        )
        assertEquals(20_000L, state.contiguousEndMs)
        assertEquals(0L, state.contiguousForwardBytes)
        assertEquals(2, state.normalizedRanges.size)
    }

    @Test fun unknownLengthDoesNotTreatBudgetAsFileSize() {
        val state = DiskPrefetchLogic.computeMedia3DiskCacheState(
            50_000, 100_000, 55_000, listOf(60_000_000L to 62_000_000L), -1, 8_000_000, 60_000_000
        )
        assertEquals(57_000L, state.contiguousEndMs)
    }

    @Test fun ramAlwaysPrecedesDisk() {
        assertEquals(Triple(.5f, .6f, .6f), SeekBarBufferLogic.computeBarFractions(50, 100, 60, 20, true))
        assertEquals(Triple(0f, 0f, 0f), SeekBarBufferLogic.computeBarFractions(50, 0, 60, 70, true))
    }

    @Test fun mpvKeepsDistinctSeekableRanges() {
        val ranges = DiskPrefetchLogic.parseMpvSeekableRanges(
            """[{"start":0,"end":10},{"start":11,"end":20}]""", 100_000
        )
        assertEquals(listOf(0f to .1f, .11f to .2f), ranges)
    }

    @Test fun detailRevealNeverFlashesBackwards() {
        val alpha = (0..1000).map { HeroTransitionMath.detailHeroAlpha(it / 1000f) }
        assertTrue(alpha.zipWithNext().all { (a, b) -> a <= b })
        assertEquals(0f, alpha.first(), 0f)
        assertEquals(1f, alpha.last(), 0f)
    }

    @Test fun dolbyTargetsMatchShaderModes() {
        for (avg in listOf(-1f, 10f, 40f, 100f)) {
            assertEquals(203f, DvToneMapLogic.targetNits(ExoDvToneMapMode.BT2446A, avg, 1000f), 0f)
            assertTrue(DvToneMapLogic.targetNits(ExoDvToneMapMode.BT2390_ADAPTIVE, avg, 1000f) in 115f..175f)
        }
    }

    @Test fun posterQualityUpgradesLegacyEmbyPrimaryAndPreservesLogoAndFeiniu() {
        val oldPrimary = "https://emby.example/Items/abc/Images/Primary?maxWidth=360&quality=82&format=webp&tag=t1&api_key=k"
        val upgraded = PosterQualityLogic.resolveHeroPrimaryUrl("", oldPrimary)
        assertTrue(upgraded.contains("maxWidth=1200"))
        assertTrue(upgraded.contains("quality=92"))
        assertTrue(!upgraded.contains("format=webp"))
        assertTrue(upgraded.contains("tag=t1"))
        assertTrue(upgraded.contains("api_key=k"))

        val logo = "https://emby.example/Items/abc/Images/Logo?maxWidth=720&quality=88&format=webp&tag=l1"
        val logoAfter = PosterQualityLogic.upgradeEmbyImageUrl(logo, 720, 90)
        assertTrue(logoAfter.contains("format=webp"))
        assertTrue(logoAfter.contains("quality=90"))

        val feiniu = "https://fn.example/v/api/v1/sys/img/poster.jpg"
        assertEquals(feiniu, PosterQualityLogic.resolveHeroPrimaryUrl("", feiniu))
    }

    @Test fun calendarExcludesMoviesAndOldUnsubscribedShowsAndSortsByAirDate() {
        val candidates = listOf(
            CalendarFilterLogic.CalendarShowCandidate("old_movie", "Movie", false, false, false, true, null, null),
            CalendarFilterLogic.CalendarShowCandidate("old_series", "Series", false, false, false, true, null, null),
            CalendarFilterLogic.CalendarShowCandidate("ended_sub", "Series", true, true, false, true, "2026-12-31", null),
            CalendarFilterLogic.CalendarShowCandidate("continuing_idle", "Series", false, false, true, true, null, null),
            CalendarFilterLogic.CalendarShowCandidate("sub_idle", "Series", false, true, false, false, null, null),
            CalendarFilterLogic.CalendarShowCandidate("past_older", "Series", false, false, true, true, null, "2026-12-20"),
            CalendarFilterLogic.CalendarShowCandidate("past_newer", "Series", false, false, true, true, null, "2026-12-28"),
            CalendarFilterLogic.CalendarShowCandidate("upcoming_later", "Series", false, false, true, true, "2027-01-05", null),
            CalendarFilterLogic.CalendarShowCandidate("upcoming_soon", "Series", false, false, true, true, "2027-01-01", null)
        )
        assertEquals(
            listOf("upcoming_soon", "upcoming_later", "past_newer", "past_older", "sub_idle", "continuing_idle"),
            CalendarFilterLogic.selectAndSortShowIds(candidates, filterMode = 0)
        )
        assertEquals(
            listOf("sub_idle"),
            CalendarFilterLogic.selectAndSortShowIds(candidates, filterMode = 1)
        )
        assertEquals(
            listOf("upcoming_soon", "upcoming_later", "past_newer", "past_older", "continuing_idle"),
            CalendarFilterLogic.selectAndSortShowIds(candidates, filterMode = 2)
        )
    }

    @Test fun heroBatchRefreshRespectsTenMinuteIntervalInteractionAndUnseenPriority() {
        val interval = HeroBatchRefreshLogic.DEFAULT_AUTO_REFRESH_INTERVAL_MS
        assertEquals(10L * 60L * 1000L, interval)
        val t0 = 5_000L
        assertEquals(
            false,
            HeroBatchRefreshLogic.shouldAutoRefresh(
                lastRefreshElapsedMs = t0,
                nowElapsedMs = t0 + interval - 1_000L,
                isHeroVisible = true,
                isUserInteracting = false,
                hasActiveServer = true
            )
        )
        assertEquals(
            true,
            HeroBatchRefreshLogic.shouldAutoRefresh(
                lastRefreshElapsedMs = t0,
                nowElapsedMs = t0 + interval,
                isHeroVisible = true,
                isUserInteracting = false,
                hasActiveServer = true
            )
        )
        assertEquals(
            false,
            HeroBatchRefreshLogic.shouldAutoRefresh(
                lastRefreshElapsedMs = t0,
                nowElapsedMs = t0 + interval,
                isHeroVisible = true,
                isUserInteracting = true,
                hasActiveServer = true
            )
        )
        assertEquals(
            false,
            HeroBatchRefreshLogic.shouldAutoRefresh(
                lastRefreshElapsedMs = t0,
                nowElapsedMs = t0 + interval,
                isHeroVisible = false,
                isUserInteracting = false,
                hasActiveServer = true
            )
        )
        assertEquals(
            false,
            HeroBatchRefreshLogic.shouldAutoRefresh(
                lastRefreshElapsedMs = 0L,
                nowElapsedMs = t0 + interval,
                isHeroVisible = true,
                isUserInteracting = false,
                hasActiveServer = true
            )
        )
        assertEquals(1_000L, HeroBatchRefreshLogic.remainingDelayMs(t0, t0 + interval - 1_000L))
        assertEquals(0L, HeroBatchRefreshLogic.remainingDelayMs(t0, t0 + interval + 5_000L))

        val picked = HeroBatchRefreshLogic.selectNextBatch(
            candidates = listOf("a", "b", "c", "d", "a"),
            idOf = { it },
            excludeIds = setOf("a", "b"),
            targetSize = 3
        )
        assertEquals(listOf("c", "d", "a"), picked)
    }

    @Test fun doubanPublicParserRanksCandidatesAndExtractsAbstractRate() {
        assertEquals(
            7.7,
            DoubanPublicLogic.parseSubjectAbstractRate("""{"r":0,"subject":{"id":"3001114","rate":"7.7"}}""") ?: -1.0,
            0.001
        )
        assertEquals(null, DoubanPublicLogic.parseSubjectAbstractRate("""{"r":0,"subject":{"rate":""}}"""))
        assertEquals(null, DoubanPublicLogic.parseSubjectAbstractRate("not json"))

        val imdbCandidates = listOf(
            DoubanPublicLogic.DoubanSearchCandidate("999", "沙丘", 2021, "book", "图书", 9.0),
            DoubanPublicLogic.DoubanSearchCandidate("3001114", "沙丘", 2021, "movie", "电影", 7.7)
        )
        assertEquals(
            "3001114",
            DoubanPublicLogic.selectBestCandidate(imdbCandidates, "tt1160419", 2021, preferTv = false)?.id
        )

        val titleCandidates = listOf(
            DoubanPublicLogic.DoubanSearchCandidate("101", "庆余年", 2019, "movie", "电影", 6.5),
            DoubanPublicLogic.DoubanSearchCandidate("102", "庆余年", 2019, "movie", "电视剧", 7.9),
            DoubanPublicLogic.DoubanSearchCandidate("103", "庆余年", 2024, "movie", "电视剧", 7.3),
            DoubanPublicLogic.DoubanSearchCandidate("104", "庆余年", 2019, "book", "图书", 8.8)
        )
        assertEquals(
            "102",
            DoubanPublicLogic.selectBestCandidate(titleCandidates, "庆余年", 2019, preferTv = true)?.id
        )
    }
}
