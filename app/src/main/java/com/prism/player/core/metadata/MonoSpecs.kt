package com.prism.player.core.metadata

internal enum class MonoGlyphKind {
    NONE,
    DUAL_D,
    HDR_HALF,
    HLG_WAVE,
    SDR_LANDSCAPE,
    BIT_CHEVRON,
    OPTICAL_DISC,
    WEB_GLOBE,
    ATMOS_ARC,
    WAVE_BARS,
    SPEAKER,
    DTS_BRACKET,
    FRAME,
    CODEC_HEX
}

internal object MonoSpecs {
    val marks: Map<String, MonoGlyphKind> = linkedMapOf(
        "8K" to MonoGlyphKind.NONE,
        "4K" to MonoGlyphKind.NONE,
        "1440P" to MonoGlyphKind.NONE,
        "FHD" to MonoGlyphKind.NONE,
        "720P" to MonoGlyphKind.NONE,
        "576P" to MonoGlyphKind.NONE,
        "480P" to MonoGlyphKind.NONE,
        "360P" to MonoGlyphKind.NONE,
        "240P" to MonoGlyphKind.NONE,
        "144P" to MonoGlyphKind.NONE,
        "VISION" to MonoGlyphKind.DUAL_D,
        "HDR10+" to MonoGlyphKind.HDR_HALF,
        "HDR10" to MonoGlyphKind.HDR_HALF,
        "HDR" to MonoGlyphKind.HDR_HALF,
        "HLG" to MonoGlyphKind.HLG_WAVE,
        "SDR" to MonoGlyphKind.SDR_LANDSCAPE,
        "12bit" to MonoGlyphKind.BIT_CHEVRON,
        "10bit" to MonoGlyphKind.BIT_CHEVRON,
        "8bit" to MonoGlyphKind.BIT_CHEVRON,
        "REMUX" to MonoGlyphKind.OPTICAL_DISC,
        "Blu-ray" to MonoGlyphKind.OPTICAL_DISC,
        "ISO" to MonoGlyphKind.OPTICAL_DISC,
        "DVD" to MonoGlyphKind.OPTICAL_DISC,
        "DVDRip" to MonoGlyphKind.OPTICAL_DISC,
        "WEB-DL" to MonoGlyphKind.WEB_GLOBE,
        "WEBRip" to MonoGlyphKind.WEB_GLOBE,
        "HDTV" to MonoGlyphKind.WEB_GLOBE,
        "MKV" to MonoGlyphKind.FRAME,
        "MP4" to MonoGlyphKind.FRAME,
        "M2TS" to MonoGlyphKind.FRAME,
        "AV1" to MonoGlyphKind.CODEC_HEX,
        "HEVC" to MonoGlyphKind.CODEC_HEX,
        "AVC" to MonoGlyphKind.CODEC_HEX,
        "VP9" to MonoGlyphKind.CODEC_HEX,
        "VP8" to MonoGlyphKind.CODEC_HEX,
        "MPEG-2" to MonoGlyphKind.CODEC_HEX,
        "MPEG-4" to MonoGlyphKind.CODEC_HEX,
        "VC-1" to MonoGlyphKind.CODEC_HEX,
        "Xvid" to MonoGlyphKind.CODEC_HEX,
        "DivX" to MonoGlyphKind.CODEC_HEX,
        "ATMOS" to MonoGlyphKind.ATMOS_ARC,
        "DTS:X" to MonoGlyphKind.DTS_BRACKET,
        "DTS-HD MA" to MonoGlyphKind.DTS_BRACKET,
        "DTS-HD HR" to MonoGlyphKind.DTS_BRACKET,
        "DTS-HD" to MonoGlyphKind.DTS_BRACKET,
        "DTS-ES" to MonoGlyphKind.DTS_BRACKET,
        "DTS" to MonoGlyphKind.DTS_BRACKET,
        "DD+" to MonoGlyphKind.DUAL_D,
        "DD" to MonoGlyphKind.DUAL_D,
        "TrueHD" to MonoGlyphKind.WAVE_BARS,
        "FLAC" to MonoGlyphKind.WAVE_BARS,
        "OPUS" to MonoGlyphKind.WAVE_BARS,
        "AAC" to MonoGlyphKind.WAVE_BARS,
        "PCM" to MonoGlyphKind.WAVE_BARS,
        "MP3" to MonoGlyphKind.WAVE_BARS,
        "Vorbis" to MonoGlyphKind.WAVE_BARS,
        "ALAC" to MonoGlyphKind.WAVE_BARS,
        "7.1" to MonoGlyphKind.SPEAKER,
        "6.1" to MonoGlyphKind.SPEAKER,
        "5.1" to MonoGlyphKind.SPEAKER,
        "5.0" to MonoGlyphKind.SPEAKER,
        "4.0" to MonoGlyphKind.SPEAKER,
        "2.0" to MonoGlyphKind.SPEAKER,
        "1.0" to MonoGlyphKind.SPEAKER,
    )

    private val separators = Regex("""[\s._-]+""")
    private fun key(tag: String) = tag.trim().uppercase().replace(separators, "")
    private val canonical = marks.keys.associateBy(::key)
    private val aliases = mapOf(
        "4320" to "8K", "4320P" to "8K", "2160" to "4K", "2160P" to "4K", "UHD" to "4K",
        "4KULTRAHD" to "4K", "2K" to "1440P", "QHD" to "1440P", "FULLHD" to "FHD",
        "1080" to "FHD", "1080P" to "FHD", "1080PFULLHD" to "FHD", "720PHD" to "720P",
        "DV" to "VISION", "DOVI" to "VISION", "DOLBYVISION" to "VISION", "HDR10PLUS" to "HDR10+",
        "MAIN10" to "10bit", "MAIN12" to "12bit", "BDMV" to "Blu-ray", "BD" to "Blu-ray",
        "BDISO" to "ISO", "BDREMUX" to "REMUX", "WEB" to "WEB-DL",
        "AV01" to "AV1", "H265" to "HEVC", "X265" to "HEVC", "HVC1" to "HEVC", "HEV1" to "HEVC",
        "H264" to "AVC", "X264" to "AVC", "AVC1" to "AVC", "MPEG2VIDEO" to "MPEG-2",
        "DTSX" to "DTS:X", "DTSHDHRA" to "DTS-HD HR", "DTSHDMASTERAUDIO" to "DTS-HD MA",
        "DOLBYDIGITALPLUS" to "DD+", "DOLBYDIGITAL+" to "DD+", "DDP" to "DD+", "EAC3" to "DD+",
        "EC3" to "DD+", "DOLBYDIGITAL" to "DD", "AC3" to "DD", "DOLBYTRUEHD" to "TrueHD",
        "DOLBYATMOS" to "ATMOS", "MP4A" to "AAC", "LPCM" to "PCM", "STEREO" to "2.0",
        "MONO" to "1.0", "8CH" to "7.1", "7CH" to "6.1", "6CH" to "5.1", "2CH" to "2.0", "1CH" to "1.0"
    )
    private val dvProfile = Regex("""^(DV|DOVI|DOLBYVISION)\(?P?\d.*""")
    private val audioLayout = Regex("""\s+(?:[1-8]\.[01]|[1-8]ch|stereo|mono)$""", RegexOption.IGNORE_CASE)

    fun label(tag: String): String {
        val raw = tag.trim().uppercase()
        val k = key(raw.replace(audioLayout, ""))
        return when {
            "ATMOS" in k -> "ATMOS"
            dvProfile.matches(k) -> "VISION"
            k.startsWith("PCM") -> "PCM"
            k.all { it.isDigit() } && "${k}P" in marks -> "${k}P"
            else -> canonical[k] ?: aliases[k] ?: raw
        }
    }
}
