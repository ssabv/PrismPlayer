package com.prism.player.ui.screens

import org.junit.Assert.*
import org.junit.Test

class ReleaseCheckTest {
    @Test fun startupOffersNewReleaseAndHonorsOnlyMatchingChoices() {
        val tag = "v0.15.118"
        assertTrue(shouldOfferRelease(tag, "0.15.117", false, null, false))
        assertTrue(shouldOfferRelease(tag, "0.15.117", false, "v0.15.116", false))
        assertFalse(shouldOfferRelease(tag, "0.15.117", false, tag, false))
        assertFalse(shouldOfferRelease(tag, "0.15.117", false, null, true))
        assertTrue(shouldOfferRelease(tag, "0.15.117", true, tag, true))
        assertFalse(shouldOfferRelease(tag, "0.15.118", true, null, false))
    }

    @Test fun comparesNumericParts() {
        assertTrue(newerRelease("v0.15.112", "0.15.99"))
        assertTrue(newerRelease("0.16.0", "0.15.112"))
        assertTrue(newerRelease("v1.0.0", "0.15.112"))
        assertFalse(newerRelease("v0.15.112", "0.15.112"))
        assertFalse(newerRelease("v0.15.111", "0.15.112"))
    }

    @Test fun downloadPathOnlyUsesStableTags() {
        assertEquals("https://github.com/wenjiu20/PrismPlayer/releases/download/v0.15.111/PrismPlayer-v0.15.111-arm64-v8a.apk", releaseApk("v0.15.111"))
        assertNull(releaseApk("v0.15.112/../../other"))
    }

    @Test fun rejectsUnexpectedTags() {
        listOf("v0.16.0-rc1", "v0.16", "v1.0.1/x", "v999999999999.0.0", "").forEach {
            assertFalse(newerRelease(it, "0.15.112"))
        }
    }
}
