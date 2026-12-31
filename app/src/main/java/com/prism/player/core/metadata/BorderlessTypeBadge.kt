package com.prism.player.core.metadata

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 无界字标 v2（Borderless Type）：
 * 100% 原创零外框影院级纯排版矢量徽章，严格单行基线等高对齐（彻底消除上下跳动与底边裁切）。
 */
@Composable
internal fun PrismBorderlessTypeBadge(
    tag: String,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    isDark: Boolean = true
) {
    val label = remember(tag) { MonoSpecs.label(tag) }
    val ink = if (isDark) Color(0xFFF5F7FC) else Color(0xFF141923)
    val sub = ink.copy(alpha = if (isDark) 0.62f else 0.56f)
    val dim = ink.copy(alpha = if (isDark) 0.38f else 0.34f)

    val rowHeight = if (compact) 15.dp else 18.dp
    val fontSize = if (compact) 9.7.sp else 11.6.sp
    val iconHeight = if (compact) 8.2.dp else 9.8.dp
    val iconGap = if (compact) 2.5.dp else 3.2.dp

    Row(
        modifier = modifier
            .height(rowHeight)
            .padding(horizontal = if (compact) 0.5.dp else 1.dp)
            .semantics { contentDescription = label },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(iconGap)
    ) {
        when (label) {
            // ===== 1. 分辨率 (10) =====
            "8K" -> {
                Star8kIcon(ink, iconHeight)
                BorderlessStyledText(fontSize = fontSize) {
                    withStyle(SpanStyle(color = ink, fontWeight = FontWeight.Black, letterSpacing = 0.3.sp)) { append("8") }
                    withStyle(SpanStyle(color = sub, fontWeight = FontWeight.Light, letterSpacing = 0.2.sp)) { append("K") }
                }
            }
            "4K" -> BorderlessStyledText(fontSize = fontSize) {
                withStyle(SpanStyle(color = ink, fontWeight = FontWeight.Black, letterSpacing = 0.3.sp)) { append("4") }
                withStyle(SpanStyle(color = ink, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.3.sp)) { append("K") }
            }
            "FHD" -> BorderlessText("FHD", ink, fontSize, FontWeight.Black, 0.35.sp)
            "1440P", "720P" -> {
                val n = label.removeSuffix("P")
                BorderlessStyledText(fontSize = fontSize) {
                    withStyle(SpanStyle(color = ink, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.2.sp)) { append(n) }
                    withStyle(SpanStyle(color = sub, fontWeight = FontWeight.Light, letterSpacing = 0.2.sp)) { append("P") }
                }
            }
            "576P", "480P", "360P", "240P", "144P" -> {
                val n = label.removeSuffix("P")
                BorderlessStyledText(fontSize = fontSize) {
                    withStyle(SpanStyle(color = ink.copy(alpha = 0.90f), fontWeight = FontWeight.Bold, letterSpacing = 0.2.sp)) { append(n) }
                    withStyle(SpanStyle(color = dim, fontWeight = FontWeight.SemiBold, letterSpacing = 0.2.sp)) { append("P") }
                }
            }

            // ===== 2. 动态范围与色深 (9) =====
            "VISION" -> {
                DualDArchIcon(ink, iconHeight)
                BorderlessText("VISION", ink, fontSize, FontWeight.ExtraBold, 0.9.sp)
            }
            "HDR10+" -> BorderlessStyledText(fontSize = fontSize) {
                withStyle(SpanStyle(color = ink, fontWeight = FontWeight.Black, letterSpacing = 0.2.sp)) { append("HDR") }
                withStyle(SpanStyle(color = sub, fontWeight = FontWeight.Light, letterSpacing = 0.1.sp)) { append("10") }
                withStyle(SpanStyle(color = ink, fontWeight = FontWeight.ExtraBold, fontSize = fontSize * 0.80f, baselineShift = BaselineShift(0.18f))) { append("+") }
            }
            "HDR10" -> BorderlessStyledText(fontSize = fontSize) {
                withStyle(SpanStyle(color = ink, fontWeight = FontWeight.Black, letterSpacing = 0.2.sp)) { append("HDR") }
                withStyle(SpanStyle(color = sub, fontWeight = FontWeight.Light, letterSpacing = 0.1.sp)) { append("10") }
            }
            "HDR" -> {
                SunHalfIcon(ink, iconHeight)
                BorderlessText("HDR", ink, fontSize, FontWeight.Black, 0.35.sp)
            }
            "HLG" -> {
                SunHalfIcon(ink, iconHeight)
                BorderlessText("HLG", ink, fontSize, FontWeight.ExtraBold, 0.35.sp)
            }
            "SDR" -> {
                SunHalfIcon(sub, iconHeight)
                BorderlessText("SDR", sub, fontSize, FontWeight.Medium, 0.35.sp)
            }
            "12bit", "10bit", "8bit" -> {
                val n = label.removeSuffix("bit")
                BorderlessStyledText(fontSize = fontSize) {
                    withStyle(SpanStyle(color = ink, fontWeight = FontWeight.Black, letterSpacing = 0.1.sp)) { append(n) }
                    withStyle(SpanStyle(color = sub, fontWeight = FontWeight.Light, letterSpacing = 0.2.sp)) { append("bit") }
                }
            }

            // ===== 3. 片源介质 (8) =====
            "REMUX", "ISO" -> {
                DiscIcon(ink, iconHeight)
                BorderlessText(label, ink, fontSize, FontWeight.ExtraBold, 0.45.sp)
            }
            "Blu-ray" -> {
                DiscIcon(ink, iconHeight)
                BorderlessStyledText(fontSize = fontSize) {
                    withStyle(SpanStyle(color = ink, fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic)) { append("Blu") }
                    withStyle(SpanStyle(color = sub, fontWeight = FontWeight.Light, fontStyle = FontStyle.Italic)) { append("-ray") }
                }
            }
            "DVD" -> {
                DiscIcon(ink, iconHeight)
                BorderlessText("DVD", ink, fontSize, FontWeight.Black, 0.35.sp, italic = true)
            }
            "DVDRip" -> {
                DiscIcon(ink, iconHeight)
                BorderlessStyledText(fontSize = fontSize) {
                    withStyle(SpanStyle(color = ink, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic)) { append("DVD") }
                    withStyle(SpanStyle(color = dim, fontWeight = FontWeight.Normal)) { append("/") }
                    withStyle(SpanStyle(color = sub, fontWeight = FontWeight.Medium)) { append("RIP") }
                }
            }
            "WEB-DL", "WEBRip" -> {
                val r = if (label == "WEB-DL") "DL" else "RIP"
                BorderlessStyledText(fontSize = fontSize) {
                    withStyle(SpanStyle(color = ink, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.25.sp)) { append("WEB") }
                    withStyle(SpanStyle(color = dim, fontWeight = FontWeight.Normal)) { append("/") }
                    withStyle(SpanStyle(color = sub, fontWeight = FontWeight.Medium, letterSpacing = 0.2.sp)) { append(r) }
                }
            }
            "HDTV" -> BorderlessStyledText(fontSize = fontSize) {
                withStyle(SpanStyle(color = ink, fontWeight = FontWeight.Black, letterSpacing = 0.25.sp)) { append("HD") }
                withStyle(SpanStyle(color = sub, fontWeight = FontWeight.Light, letterSpacing = 0.3.sp)) { append("TV") }
            }

            // ===== 4. 视频编码 (10) =====
            "AV1" -> {
                CodecChipIcon(ink, iconHeight)
                BorderlessStyledText(fontSize = fontSize) {
                    withStyle(SpanStyle(color = ink, fontWeight = FontWeight.Black)) { append("AV") }
                    withStyle(SpanStyle(color = sub, fontWeight = FontWeight.Light)) { append("1") }
                }
            }
            "HEVC", "AVC" -> {
                CodecChipIcon(ink, iconHeight)
                BorderlessText(label, ink, fontSize, FontWeight.ExtraBold, 0.35.sp)
            }
            "VP9", "VP8" -> {
                CodecChipIcon(ink, iconHeight)
                BorderlessStyledText(fontSize = fontSize) {
                    withStyle(SpanStyle(color = ink, fontWeight = FontWeight.ExtraBold)) { append("VP") }
                    withStyle(SpanStyle(color = sub, fontWeight = FontWeight.Light)) { append(label.removePrefix("VP")) }
                }
            }
            "MPEG-2", "MPEG-4", "VC-1" -> {
                val parts = label.split("-")
                BorderlessStyledText(fontSize = fontSize) {
                    withStyle(SpanStyle(color = ink, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.25.sp)) { append(parts[0]) }
                    withStyle(SpanStyle(color = dim, fontWeight = FontWeight.Normal)) { append("·") }
                    withStyle(SpanStyle(color = sub, fontWeight = FontWeight.Medium)) { append(parts.getOrElse(1) { "" }) }
                }
            }
            "Xvid", "DivX" -> {
                CodecChipIcon(ink, iconHeight)
                BorderlessText(label, ink, fontSize, FontWeight.ExtraBold, 0.3.sp, italic = true)
            }

            // ===== 5. 音频与全景声 (17) =====
            "ATMOS" -> {
                AtmosDomeIcon(ink, iconHeight)
                BorderlessText("ATMOS", ink, fontSize, FontWeight.ExtraBold, 0.9.sp)
            }
            "DTS:X" -> BorderlessStyledText(fontSize = fontSize) {
                withStyle(SpanStyle(color = ink, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic)) { append("dts") }
                withStyle(SpanStyle(color = dim, fontWeight = FontWeight.Normal)) { append(":") }
                withStyle(SpanStyle(color = sub, fontWeight = FontWeight.Light)) { append("X") }
            }
            "DTS-HD MA", "DTS-HD HR", "DTS-HD", "DTS-ES" -> {
                val suf = label.removePrefix("DTS-")
                BorderlessStyledText(fontSize = fontSize) {
                    withStyle(SpanStyle(color = ink, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic)) { append("dts") }
                    withStyle(SpanStyle(color = dim, fontWeight = FontWeight.Normal)) { append("·") }
                    withStyle(SpanStyle(color = sub, fontWeight = FontWeight.Medium, letterSpacing = 0.2.sp)) { append(suf) }
                }
            }
            "DTS" -> {
                AudioWaveIcon(ink, iconHeight)
                BorderlessText("dts", ink, fontSize, FontWeight.Black, 0.3.sp, italic = true)
            }
            "DD+" -> {
                DualDArchIcon(ink, iconHeight)
                BorderlessStyledText(fontSize = fontSize) {
                    withStyle(SpanStyle(color = ink, fontWeight = FontWeight.Black, letterSpacing = 0.25.sp)) { append("DD") }
                    withStyle(SpanStyle(color = ink, fontWeight = FontWeight.ExtraBold, fontSize = fontSize * 0.80f, baselineShift = BaselineShift(0.18f))) { append("+") }
                }
            }
            "DD" -> {
                DualDArchIcon(ink, iconHeight)
                BorderlessText("DD", ink, fontSize, FontWeight.Black, 0.25.sp)
            }
            "TrueHD" -> BorderlessStyledText(fontSize = fontSize) {
                withStyle(SpanStyle(color = sub, fontWeight = FontWeight.Light)) { append("True") }
                withStyle(SpanStyle(color = ink, fontWeight = FontWeight.Black)) { append("HD") }
            }
            "FLAC", "ALAC", "PCM" -> {
                LosslessWaveIcon(ink, iconHeight)
                BorderlessText(label, ink, fontSize, FontWeight.ExtraBold, 0.35.sp)
            }
            "OPUS", "AAC", "MP3", "Vorbis" -> {
                AudioWaveIcon(ink, iconHeight)
                BorderlessText(label, ink, fontSize, FontWeight.Bold, 0.3.sp)
            }

            // ===== 6. 声道布局 (7) =====
            "7.1", "6.1", "5.1", "5.0", "4.0", "2.0", "1.0" -> {
                val mainCh = label.substringBefore(".")
                val subCh = label.substringAfter(".")
                val tier = when (label) {
                    "7.1", "6.1", "5.1", "5.0", "4.0" -> SpeakerTier.SURROUND
                    "2.0" -> SpeakerTier.STEREO
                    else -> SpeakerTier.MONO
                }
                SpeakerIcon(ink, iconHeight, tier)
                BorderlessStyledText(fontSize = fontSize) {
                    withStyle(SpanStyle(color = ink, fontWeight = FontWeight.Black)) { append(mainCh) }
                    withStyle(SpanStyle(color = dim, fontWeight = FontWeight.Normal)) { append(".") }
                    withStyle(SpanStyle(color = sub, fontWeight = FontWeight.Medium)) { append(subCh) }
                }
            }

            // ===== 兜底 =====
            else -> BorderlessText(label, ink, fontSize, FontWeight.ExtraBold, 0.3.sp)
        }
    }
}

@Composable
private fun BorderlessText(
    text: String,
    color: Color,
    fontSize: TextUnit,
    fontWeight: FontWeight,
    letterSpacing: TextUnit = 0.sp,
    italic: Boolean = false
) {
    Text(
        text = text,
        color = color,
        fontSize = fontSize,
        lineHeight = fontSize,
        fontWeight = fontWeight,
        fontStyle = if (italic) FontStyle.Italic else FontStyle.Normal,
        letterSpacing = letterSpacing,
        maxLines = 1,
        style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
    )
}

@Composable
private fun BorderlessStyledText(
    fontSize: TextUnit,
    content: AnnotatedString.Builder.() -> Unit
) {
    Text(
        text = buildAnnotatedString(content),
        fontSize = fontSize,
        lineHeight = fontSize,
        maxLines = 1,
        style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
    )
}
