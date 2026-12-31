package com.prism.player.core.server

import java.util.Locale

/**
 * Pure Kotlin media specification parser (zero android.* / org.json.* dependencies)
 * shared by both Emby/Jellyfin MediaSource parsing and JVM unit tests.
 */
object MediaSpecsParser {
    private val DV_PROFILE_REGEX = Regex(
        """(?i)(?:dvhe|dvh1|dvav|dva1)\.0?([45789])|(?:^|[.\s_\-\[\(])(?:profile|p)[ ._-]*0?([45789])(?![0-9])"""
    )
    private val DV_WORD_REGEX = Regex("""\bDV\b""")
    private val PATH_DV_REGEX = Regex(
        """(?i)(?:^|[.\s_\-\[\(])(DOVI|DOLBY[.\s_-]*VISION|DV)(?=$|[.\s_\-\]\)])"""
    )
    private val PATH_HDR10_PLUS_REGEX = Regex("""(?i)(?:^|[.\s_\-\[\(])HDR10(?:\+|PLUS)(?=$|[.\s_\-\]\)])""")
    private val PATH_HDR10_REGEX = Regex("""(?i)(?:^|[.\s_\-\[\(])HDR10(?=$|[.\s_\-\]\)])""")
    private val PATH_HLG_REGEX = Regex("""(?i)(?:^|[.\s_\-\[\(])HLG(?=$|[.\s_\-\]\)])""")
    private val PATH_HDR_REGEX = Regex("""(?i)(?:^|[.\s_\-\[\(])HDR(?=$|[.\s_\-\]\)])""")

    fun parseVideoHdrLabel(
        videoRangeType: String = "",
        videoRange: String = "",
        videoDoViTitle: String = "",
        displayTitle: String = "",
        title: String = "",
        codecTag: String = "",
        colorTransfer: String = "",
        dvProfileRaw: Int = -1,
        pathOrName: String = "",
        width: Int = 0,
        height: Int = 0
    ): String? {
        val streamJoined = listOf(videoRangeType, videoRange, videoDoViTitle, displayTitle, title, codecTag)
            .joinToString(" ")
        val streamUpper = streamJoined.uppercase(Locale.US)
        val transferUpper = colorTransfer.uppercase(Locale.US)

        val extractedProfile: Int = if (dvProfileRaw > 0) {
            dvProfileRaw
        } else {
            val match = listOf(videoDoViTitle, codecTag, displayTitle, videoRangeType, videoRange)
                .firstNotNullOfOrNull { field ->
                    val m = DV_PROFILE_REGEX.find(field)
                    m?.groups?.get(1)?.value?.toIntOrNull()
                        ?: m?.groups?.get(2)?.value?.toIntOrNull()
                }
            match ?: -1
        }

        if (extractedProfile > 0) return "DV(P$extractedProfile)"

        if (streamUpper.contains("DOVI") ||
            streamUpper.contains("DOLBY VISION") ||
            streamUpper.contains("DOLBYVISION") ||
            streamUpper.contains("DVHE") ||
            streamUpper.contains("DVH1") ||
            streamUpper.contains("DVA1") ||
            streamUpper.contains("DVAV") ||
            DV_WORD_REGEX.containsMatchIn(streamUpper)
        ) {
            return "DV"
        }
        if (streamUpper.contains("HDR10PLUS") || streamUpper.contains("HDR10+")) {
            return "HDR10+"
        }
        if (streamUpper.contains("HDR10") ||
            transferUpper.contains("SMPTE2084") ||
            transferUpper.contains("ST2084") ||
            transferUpper.contains("PQ")
        ) {
            return "HDR10"
        }
        if (streamUpper.contains("HLG") ||
            transferUpper.contains("ARIB-STD-B67") ||
            transferUpper.contains("HLG")
        ) {
            return "HLG"
        }
        if (streamUpper.contains("HDR")) {
            return "HDR"
        }

        if (pathOrName.isNotBlank()) {
            val pathMatch = PATH_DV_REGEX.find(pathOrName)
            if (pathMatch != null) {
                val pMatch = DV_PROFILE_REGEX.find(pathOrName)
                val p = pMatch?.groups?.get(1)?.value?.toIntOrNull()
                    ?: pMatch?.groups?.get(2)?.value?.toIntOrNull()
                    ?: -1
                return if (p > 0) "DV(P$p)" else "DV"
            }
            if (PATH_HDR10_PLUS_REGEX.containsMatchIn(pathOrName)) return "HDR10+"
            if (PATH_HDR10_REGEX.containsMatchIn(pathOrName)) return "HDR10"
            if (PATH_HLG_REGEX.containsMatchIn(pathOrName)) return "HLG"
            if (PATH_HDR_REGEX.containsMatchIn(pathOrName)) return "HDR"
        }

        return if (width > 0 || height > 0) "SDR" else null
    }

    fun parseVideoBitDepth(
        rawBitDepth: Int?,
        profile: String = "",
        pixelFormat: String = "",
        displayTitle: String = "",
        pathOrName: String = "",
        hdrLabel: String? = null
    ): Int? {
        if (rawBitDepth != null && rawBitDepth in 8..16) return rawBitDepth
        val hint = listOf(profile, pixelFormat, displayTitle, pathOrName)
            .joinToString(" ")
            .uppercase(Locale.US)
        return when {
            hint.contains("12BIT") || hint.contains("12-BIT") || hint.contains("P12") || hint.contains("MAIN 12") -> 12
            hint.contains("10BIT") || hint.contains("10-BIT") || hint.contains("P010") ||
                hint.contains("10LE") || hint.contains("10BE") || hint.contains("MAIN 10") || hint.contains("MAIN10") -> 10
            hdrLabel != null && hdrLabel != "SDR" -> 10
            else -> null
        }
    }

    fun parseAudioCandidate(
        codec: String?,
        profile: String = "",
        displayTitle: String = "",
        channelLayout: String? = null,
        channels: Int = 0
    ): String? {
        val rawUpper = codec?.trim()?.takeIf { it.isNotBlank() }?.uppercase(Locale.US)
        val normCodec = when (rawUpper) {
            "EC-3", "EC3", "E-AC-3", "E-AC3" -> "EAC3"
            "AC-3" -> "AC3"
            else -> rawUpper
        }
        val combined = "$profile $displayTitle".uppercase(Locale.US)
        val hasAtmos = combined.contains("ATMOS")
        val hasDtsHd = combined.contains("DTS-HD") || combined.contains("DTSHD") || combined.contains("DTS:X")
        val hasTrueHd = combined.contains("TRUEHD")
        val hasDdp = combined.contains("DOLBY DIGITAL PLUS") || combined.contains("DOLBY DIGITAL+") ||
            combined.contains("DD+") || combined.contains("DDP")

        val baseCodec = when {
            normCodec != null -> {
                when {
                    normCodec == "DTS" && hasDtsHd -> "DTS-HD"
                    else -> normCodec
                }
            }
            hasTrueHd -> "TRUEHD"
            hasDtsHd -> "DTS-HD"
            hasDdp -> "EAC3"
            else -> null
        }

        val chRaw = channelLayout?.trim()?.takeIf { it.isNotBlank() } ?: when (channels) {
            8 -> "7.1"
            6 -> "5.1"
            2 -> "2.0"
            1 -> "1.0"
            else -> null
        }
        return if (hasAtmos) {
            listOfNotNull(baseCodec, "Atmos", chRaw).joinToString(" ").ifBlank { null }
        } else {
            listOfNotNull(baseCodec, chRaw).joinToString(" ").ifBlank { null }
        }
    }

    fun audioRank(label: String?): Int {
        val u = label?.uppercase(Locale.US) ?: return -1
        return when {
            "ATMOS" in u -> 90
            "TRUEHD" in u -> 80
            "DTS-HD" in u || "DTSHD" in u || "DTS:X" in u -> 75
            "DTS" in u -> 65
            "EAC3" in u || "DDP" in u || "E-AC-3" in u || "EC-3" in u -> 55
            "AC3" in u || "DOLBY" in u -> 45
            "FLAC" in u || "PCM" in u -> 40
            "AAC" in u -> 30
            "OPUS" in u -> 25
            else -> 10
        } + (if ("7.1" in u) 5 else if ("5.1" in u) 3 else 0)
    }
}
