package com.prism.player.core.metadata

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 流光色阶（Prism Spectrum）：
 * 100% 原创全彩缎面实心微章，覆盖 61 枚核心影音规格（已移除 MKV/MP4/M2TS 封装容器）：
 * - 分辨率画质阶梯：标清铅灰 → 岩蓝 → 720P 雾蓝 → FHD 澄海蓝 → 1440P 钴靛 → 4K 缎面鎏金 → 8K 黑曜星辉紫金
 * - 动态范围阶梯：SDR 灰蓝 → HLG 玉青 → HDR 暖琥珀 → HDR10 赤金双仓 → HDR10+ 炽阳金红双仓 → 杜比棱镜深空紫
 * - 全员配专属原创矢量微标或双仓拼色结构，严格单行等高对齐。
 */
@Composable
internal fun PrismSpectrumBadge(
    tag: String,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    isDark: Boolean = true
) {
    val label = remember(tag) { MonoSpecs.label(tag) }
    val height = if (compact) 15.dp else 18.dp
    val radius = if (compact) 3.6.dp else 4.5.dp
    val fontSize = if (compact) 8.3.sp else 9.7.sp
    val splitFontSize = if (compact) 8.1.sp else 9.3.sp
    val iconHeight = if (compact) 7.7.dp else 9.2.dp
    val hPad = if (compact) 4.6.dp else 6.0.dp
    val splitPad = if (compact) 3.8.dp else 4.8.dp
    val iconGap = if (compact) 2.4.dp else 3.2.dp

    // 双仓右侧浅色/暗色自适应配色
    val hdr10RightBg = if (isDark) Color(0x3DF59E0B) else Color(0xFFF9E4CC)
    val hdr10RightInk = if (isDark) Color(0xFFFDE68A) else Color(0xFF8A3806)
    val hdr10pRightBg = if (isDark) Color(0x42F97316) else Color(0xFFFCE0C7)
    val hdr10pRightInk = if (isDark) Color(0xFFFED7AA) else Color(0xFF962C0B)
    val slateRightBg = if (isDark) Color(0x3394A3B8) else Color(0xFFDFE5EE)
    val slateRightInk = if (isDark) Color(0xFFE2E8F0) else Color(0xFF243042)
    val oceanRightBg = if (isDark) Color(0x3338BDF8) else Color(0xFFD7ECF1)
    val oceanRightInk = if (isDark) Color(0xFFBAE6FD) else Color(0xFF0F4C5C)
    val dvdRightBg = if (isDark) Color(0x38A78BFA) else Color(0xFFE8E1F5)
    val dvdRightInk = if (isDark) Color(0xFFDDD6FE) else Color(0xFF432D73)
    val dtsRightBg = if (isDark) Color(0x33F87171) else Color(0xFFECD9D6)
    val dtsRightInk = if (isDark) Color(0xFFFECACA) else Color(0xFF7F1D1D)
    val tealRightBg = if (isDark) Color(0x332DD4BF) else Color(0xFFD4ECE9)
    val tealRightInk = if (isDark) Color(0xFF99F6E4) else Color(0xFF0F524C)
    val codecRightBg = if (isDark) Color(0x3894A3B8) else Color(0xFFE2E7F0)
    val codecRightInk = if (isDark) Color(0xFFE2E8F0) else Color(0xFF2C384B)

    when (label) {
        // ===== 1. 分辨率 (10) =====
        "8K" -> SpectrumSolidChip(
            text = "8K",
            colors = listOf(Color(0xFF18142B), Color(0xFF34215C), Color(0xFF612C7A)),
            ink = Color(0xFFF8DD8E),
            topHighlight = Color(0x5CF8DD8E),
            height = height, radius = radius, hPad = hPad, fontSize = fontSize,
            modifier = modifier, contentDesc = label
        )
        "4K" -> SpectrumSolidChip(
            text = "4K",
            colors = listOf(Color(0xFF9D6312), Color(0xFFC68623), Color(0xFFD9A13F)),
            ink = Color(0xFFFFFDF5),
            topHighlight = Color(0x61FFF8DC),
            height = height, radius = radius, hPad = hPad, fontSize = fontSize,
            modifier = modifier, contentDesc = label
        )
        "1440P" -> SpectrumSolidChip(
            text = "1440P",
            colors = listOf(Color(0xFF324998), Color(0xFF4862BD)),
            ink = Color(0xFFEEF2FF),
            height = height, radius = radius, hPad = hPad, fontSize = fontSize,
            modifier = modifier, contentDesc = label
        )
        "FHD" -> SpectrumSolidChip(
            text = "FHD",
            colors = listOf(Color(0xFF1D5D94), Color(0xFF2C78B8)),
            ink = Color(0xFFEEF7FF),
            height = height, radius = radius, hPad = hPad, fontSize = fontSize,
            modifier = modifier, contentDesc = label
        )
        "720P" -> SpectrumSolidChip(
            text = "720P",
            colors = listOf(Color(0xFF3C6B8C), Color(0xFF4F84A8)),
            ink = Color(0xFFF0F8FF),
            height = height, radius = radius, hPad = hPad, fontSize = fontSize,
            modifier = modifier, contentDesc = label
        )
        "576P", "480P" -> SpectrumSolidChip(
            text = label,
            colors = listOf(Color(0xFF576B7E), Color(0xFF6B8196)),
            ink = Color(0xFFF2F7FB),
            height = height, radius = radius, hPad = hPad, fontSize = fontSize,
            modifier = modifier, contentDesc = label
        )
        "360P", "240P", "144P" -> SpectrumSolidChip(
            text = label,
            colors = listOf(Color(0xFF687280), Color(0xFF7C8796)),
            ink = Color(0xFFF3F6FA),
            height = height, radius = radius, hPad = hPad, fontSize = fontSize,
            modifier = modifier, contentDesc = label
        )

        // ===== 2. 动态范围与色深 (9) =====
        "VISION" -> SpectrumSolidChip(
            text = "VISION",
            colors = listOf(Color(0xFF191742), Color(0xFF34267A), Color(0xFF682F8F)),
            ink = Color(0xFFF1EEFF),
            topHighlight = Color(0x4DD6C6FF),
            height = height, radius = radius, hPad = hPad, fontSize = fontSize,
            iconGap = iconGap, modifier = modifier, contentDesc = label,
            icon = { DualDArchIcon(Color(0xFFF1EEFF), iconHeight) }
        )
        "HDR10+" -> SpectrumSplitChip(
            leftText = "HDR", rightText = "10+",
            leftColors = listOf(Color(0xFFB83A1A), Color(0xFFDC5B1E)),
            leftInk = Color(0xFFFFF8F0),
            rightBg = hdr10pRightBg, rightInk = hdr10pRightInk,
            height = height, radius = radius, hPad = splitPad, fontSize = splitFontSize,
            modifier = modifier, contentDesc = label
        )
        "HDR10" -> SpectrumSplitChip(
            leftText = "HDR", rightText = "10",
            leftColors = listOf(Color(0xFFAD4E15), Color(0xFFCF671D)),
            leftInk = Color(0xFFFFFAF0),
            rightBg = hdr10RightBg, rightInk = hdr10RightInk,
            height = height, radius = radius, hPad = splitPad, fontSize = splitFontSize,
            modifier = modifier, contentDesc = label
        )
        "HDR" -> SpectrumSolidChip(
            text = "HDR",
            colors = listOf(Color(0xFF9C5319), Color(0xFFBE6B25)),
            ink = Color(0xFFFFFAF0),
            height = height, radius = radius, hPad = hPad, fontSize = fontSize,
            modifier = modifier, contentDesc = label
        )
        "HLG" -> SpectrumSolidChip(
            text = "HLG",
            colors = listOf(Color(0xFF2B6F6A), Color(0xFF3D8C85)),
            ink = Color(0xFFEBFFFD),
            height = height, radius = radius, hPad = hPad, fontSize = fontSize,
            iconGap = iconGap, modifier = modifier, contentDesc = label,
            icon = { SunHalfIcon(Color(0xFFEBFFFD), iconHeight) }
        )
        "SDR" -> SpectrumSolidChip(
            text = "SDR",
            colors = listOf(Color(0xFF526475), Color(0xFF667B8F)),
            ink = Color(0xFFF1F6FA),
            height = height, radius = radius, hPad = hPad, fontSize = fontSize,
            iconGap = iconGap, modifier = modifier, contentDesc = label,
            icon = { SunHalfIcon(Color(0xFFF1F6FA), iconHeight) }
        )
        "12bit" -> SpectrumSplitChip(
            leftText = "12", rightText = "bit",
            leftColors = listOf(Color(0xFF223452), Color(0xFF314B73)),
            leftInk = Color(0xFFEDF4FF),
            rightBg = slateRightBg, rightInk = slateRightInk,
            height = height, radius = radius, hPad = splitPad, fontSize = splitFontSize,
            modifier = modifier, contentDesc = label
        )
        "10bit" -> SpectrumSplitChip(
            leftText = "10", rightText = "bit",
            leftColors = listOf(Color(0xFF2E3A4D), Color(0xFF415068)),
            leftInk = Color(0xFFF1F5F9),
            rightBg = slateRightBg, rightInk = slateRightInk,
            height = height, radius = radius, hPad = splitPad, fontSize = splitFontSize,
            modifier = modifier, contentDesc = label
        )
        "8bit" -> SpectrumSplitChip(
            leftText = "8", rightText = "bit",
            leftColors = listOf(Color(0xFF566273), Color(0xFF6B788C)),
            leftInk = Color(0xFFF1F5F9),
            rightBg = slateRightBg, rightInk = slateRightInk,
            height = height, radius = radius, hPad = splitPad, fontSize = splitFontSize,
            modifier = modifier, contentDesc = label
        )

        // ===== 3. 片源介质 (8) =====
        "REMUX", "Blu-ray", "ISO" -> SpectrumSolidChip(
            text = label,
            colors = listOf(Color(0xFF1B365D), Color(0xFF274E80)),
            ink = Color(0xFFE8F1FB),
            height = height, radius = radius, hPad = hPad, fontSize = fontSize,
            iconGap = iconGap, modifier = modifier, contentDesc = label,
            icon = { DiscIcon(Color(0xFFE8F1FB), iconHeight) }
        )
        "DVD" -> SpectrumSolidChip(
            text = "DVD",
            colors = listOf(Color(0xFF4A3B6E), Color(0xFF614E8D)),
            ink = Color(0xFFF2EDFF),
            height = height, radius = radius, hPad = hPad, fontSize = fontSize,
            iconGap = iconGap, modifier = modifier, contentDesc = label,
            icon = { DiscIcon(Color(0xFFF2EDFF), iconHeight) }
        )
        "DVDRip" -> SpectrumSplitChip(
            leftText = "DVD", rightText = "RIP",
            leftColors = listOf(Color(0xFF4A3B6E), Color(0xFF614E8D)),
            leftInk = Color(0xFFF2EDFF),
            rightBg = dvdRightBg, rightInk = dvdRightInk,
            height = height, radius = radius, hPad = splitPad, fontSize = splitFontSize,
            iconGap = if (compact) 2.dp else 2.6.dp, modifier = modifier, contentDesc = label,
            leftIcon = { DiscIcon(Color(0xFFF2EDFF), iconHeight) }
        )
        "WEB-DL", "WEBRip" -> SpectrumSplitChip(
            leftText = "WEB", rightText = if (label == "WEB-DL") "DL" else "RIP",
            leftColors = listOf(Color(0xFF134E5E), Color(0xFF1A6478)),
            leftInk = Color(0xFFE6F7FA),
            rightBg = oceanRightBg, rightInk = oceanRightInk,
            height = height, radius = radius, hPad = splitPad, fontSize = splitFontSize,
            modifier = modifier, contentDesc = label
        )
        "HDTV" -> SpectrumSplitChip(
            leftText = "HD", rightText = "TV",
            leftColors = listOf(Color(0xFF134E5E), Color(0xFF1A6478)),
            leftInk = Color(0xFFE6F7FA),
            rightBg = oceanRightBg, rightInk = oceanRightInk,
            height = height, radius = radius, hPad = splitPad, fontSize = splitFontSize,
            modifier = modifier, contentDesc = label
        )

        // ===== 4. 视频编码 (10) =====
        "AV1", "HEVC" -> SpectrumSolidChip(
            text = label,
            colors = listOf(Color(0xFF1E3F73), Color(0xFF2D5AA0)),
            ink = Color(0xFFEAF2FF),
            height = height, radius = radius, hPad = hPad, fontSize = fontSize,
            iconGap = iconGap, modifier = modifier, contentDesc = label,
            icon = { CodecChipIcon(Color(0xFFEAF2FF), iconHeight) }
        )
        "AVC", "VP9" -> SpectrumSolidChip(
            text = label,
            colors = listOf(Color(0xFF2C5175), Color(0xFF3D6A94)),
            ink = Color(0xFFEDF6FF),
            height = height, radius = radius, hPad = hPad, fontSize = fontSize,
            iconGap = iconGap, modifier = modifier, contentDesc = label,
            icon = { CodecChipIcon(Color(0xFFEDF6FF), iconHeight) }
        )
        "MPEG-2", "MPEG-4", "VC-1" -> {
            val parts = label.split("-")
            SpectrumSplitChip(
                leftText = parts[0], rightText = parts.getOrElse(1) { "" },
                leftColors = listOf(Color(0xFF465266), Color(0xFF5B6880)),
                leftInk = Color(0xFFEEF2F7),
                rightBg = codecRightBg, rightInk = codecRightInk,
                height = height, radius = radius, hPad = splitPad, fontSize = splitFontSize,
                modifier = modifier, contentDesc = label
            )
        }
        "VP8", "Xvid", "DivX" -> SpectrumSolidChip(
            text = label,
            colors = listOf(Color(0xFF465266), Color(0xFF5B6880)),
            ink = Color(0xFFEEF2F7),
            height = height, radius = radius, hPad = hPad, fontSize = fontSize,
            iconGap = iconGap, modifier = modifier, contentDesc = label,
            icon = { CodecChipIcon(Color(0xFFEEF2F7), iconHeight) }
        )

        // ===== 5. 音频与全景声 (17) =====
        "ATMOS" -> SpectrumSolidChip(
            text = "ATMOS",
            colors = listOf(Color(0xFF0D5C57), Color(0xFF137871)),
            ink = Color(0xFFECFDF9),
            height = height, radius = radius, hPad = hPad, fontSize = fontSize,
            iconGap = iconGap, modifier = modifier, contentDesc = label,
            icon = { AtmosDomeIcon(Color(0xFFECFDF9), iconHeight) }
        )
        "DTS:X" -> SpectrumSplitChip(
            leftText = "DTS", rightText = ":X",
            leftColors = listOf(Color(0xFF20242E), Color(0xFF2F3544)),
            leftInk = Color(0xFFF8FAFC),
            rightBg = dtsRightBg, rightInk = dtsRightInk,
            height = height, radius = radius, hPad = splitPad, fontSize = splitFontSize,
            modifier = modifier, contentDesc = label
        )
        "DTS-HD MA", "DTS-HD HR", "DTS-HD", "DTS-ES" -> SpectrumSplitChip(
            leftText = "DTS", rightText = label.removePrefix("DTS-"),
            leftColors = listOf(Color(0xFF20242E), Color(0xFF2F3544)),
            leftInk = Color(0xFFF8FAFC),
            rightBg = dtsRightBg, rightInk = dtsRightInk,
            height = height, radius = radius, hPad = splitPad, fontSize = splitFontSize,
            modifier = modifier, contentDesc = label
        )
        "DTS" -> SpectrumSolidChip(
            text = "DTS",
            colors = listOf(Color(0xFF20242E), Color(0xFF2F3544)),
            ink = Color(0xFFF8FAFC),
            height = height, radius = radius, hPad = hPad, fontSize = fontSize,
            iconGap = iconGap, modifier = modifier, contentDesc = label,
            icon = { AudioWaveIcon(Color(0xFFF8FAFC), iconHeight) }
        )
        "DD+", "DD" -> SpectrumSolidChip(
            text = label,
            colors = listOf(Color(0xFF163047), Color(0xFF1F4463)),
            ink = Color(0xFFE0F2FE),
            height = height, radius = radius, hPad = hPad, fontSize = fontSize,
            iconGap = iconGap, modifier = modifier, contentDesc = label,
            icon = { DualDArchIcon(Color(0xFFE0F2FE), iconHeight) }
        )
        "TrueHD" -> SpectrumSplitChip(
            leftText = "True", rightText = "HD",
            leftColors = listOf(Color(0xFF11544F), Color(0xFF19736B)),
            leftInk = Color(0xFFE6FFFB),
            rightBg = tealRightBg, rightInk = tealRightInk,
            height = height, radius = radius, hPad = splitPad, fontSize = splitFontSize,
            modifier = modifier, contentDesc = label
        )
        "FLAC", "ALAC", "PCM" -> SpectrumSolidChip(
            text = label,
            colors = listOf(Color(0xFF11544F), Color(0xFF19736B)),
            ink = Color(0xFFE6FFFB),
            height = height, radius = radius, hPad = hPad, fontSize = fontSize,
            iconGap = iconGap, modifier = modifier, contentDesc = label,
            icon = { LosslessWaveIcon(Color(0xFFE6FFFB), iconHeight) }
        )
        "OPUS", "AAC" -> SpectrumSolidChip(
            text = label,
            colors = listOf(Color(0xFF235873), Color(0xFF317494)),
            ink = Color(0xFFE8F8FF),
            height = height, radius = radius, hPad = hPad, fontSize = fontSize,
            iconGap = iconGap, modifier = modifier, contentDesc = label,
            icon = { AudioWaveIcon(Color(0xFFE8F8FF), iconHeight) }
        )
        "MP3", "Vorbis" -> SpectrumSolidChip(
            text = label,
            colors = listOf(Color(0xFF4C4D69), Color(0xFF636587)),
            ink = Color(0xFFF0F0FF),
            height = height, radius = radius, hPad = hPad, fontSize = fontSize,
            iconGap = iconGap, modifier = modifier, contentDesc = label,
            icon = { AudioWaveIcon(Color(0xFFF0F0FF), iconHeight) }
        )

        // ===== 6. 声道布局 (7) =====
        "7.1", "6.1", "5.1" -> SpectrumSolidChip(
            text = label,
            colors = listOf(Color(0xFF26394F), Color(0xFF38516E)),
            ink = Color(0xFFEEF5FC),
            height = height, radius = radius, hPad = hPad, fontSize = fontSize,
            iconGap = iconGap, modifier = modifier, contentDesc = label,
            icon = { SpeakerIcon(Color(0xFFEEF5FC), iconHeight, SpeakerTier.SURROUND) }
        )
        "5.0", "4.0" -> SpectrumSolidChip(
            text = label,
            colors = listOf(Color(0xFF3C5066), Color(0xFF506782)),
            ink = Color(0xFFF1F6FB),
            height = height, radius = radius, hPad = hPad, fontSize = fontSize,
            iconGap = iconGap, modifier = modifier, contentDesc = label,
            icon = { SpeakerIcon(Color(0xFFF1F6FB), iconHeight, SpeakerTier.SURROUND) }
        )
        "2.0" -> SpectrumSolidChip(
            text = label,
            colors = listOf(Color(0xFF516378), Color(0xFF667B94)),
            ink = Color(0xFFF2F6FB),
            height = height, radius = radius, hPad = hPad, fontSize = fontSize,
            iconGap = iconGap, modifier = modifier, contentDesc = label,
            icon = { SpeakerIcon(Color(0xFFF2F6FB), iconHeight, SpeakerTier.STEREO) }
        )
        "1.0" -> SpectrumSolidChip(
            text = label,
            colors = listOf(Color(0xFF626E7D), Color(0xFF778596)),
            ink = Color(0xFFF3F6FA),
            height = height, radius = radius, hPad = hPad, fontSize = fontSize,
            iconGap = iconGap, modifier = modifier, contentDesc = label,
            icon = { SpeakerIcon(Color(0xFFF3F6FA), iconHeight, SpeakerTier.MONO) }
        )

        // ===== 兜底 =====
        else -> SpectrumSolidChip(
            text = label,
            colors = listOf(Color(0xFF475569), Color(0xFF5B6B82)),
            ink = Color(0xFFF8FAFC),
            height = height, radius = radius, hPad = hPad, fontSize = fontSize,
            modifier = modifier, contentDesc = label
        )
    }
}

@Composable
private fun SpectrumSolidChip(
    text: String,
    colors: List<Color>,
    ink: Color,
    height: Dp,
    radius: Dp,
    hPad: Dp,
    fontSize: TextUnit,
    modifier: Modifier = Modifier,
    topHighlight: Color = Color(0x38FFFFFF),
    iconGap: Dp = 3.dp,
    contentDesc: String = text,
    icon: (@Composable () -> Unit)? = null
) {
    val shape = RoundedCornerShape(radius)
    Row(
        modifier = modifier
            .height(height)
            .clip(shape)
            .background(Brush.linearGradient(colors))
            .drawWithContent {
                drawContent()
                drawLine(
                    color = topHighlight,
                    start = Offset(0f, 0.5.dp.toPx()),
                    end = Offset(size.width, 0.5.dp.toPx()),
                    strokeWidth = 0.75.dp.toPx()
                )
            }
            .padding(horizontal = hPad)
            .semantics { contentDescription = contentDesc },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(iconGap)
    ) {
        if (icon != null) icon()
        ChipText(text = text, color = ink, fontSize = fontSize, fontWeight = FontWeight.ExtraBold)
    }
}

@Composable
private fun SpectrumSplitChip(
    leftText: String,
    rightText: String,
    leftColors: List<Color>,
    leftInk: Color,
    rightBg: Color,
    rightInk: Color,
    height: Dp,
    radius: Dp,
    hPad: Dp,
    fontSize: TextUnit,
    modifier: Modifier = Modifier,
    topHighlight: Color = Color(0x34FFFFFF),
    iconGap: Dp = 2.4.dp,
    contentDesc: String = "$leftText $rightText",
    leftIcon: (@Composable () -> Unit)? = null
) {
    val shape = RoundedCornerShape(radius)
    Row(
        modifier = modifier
            .height(height)
            .clip(shape)
            .drawWithContent {
                drawContent()
                drawLine(
                    color = topHighlight,
                    start = Offset(0f, 0.5.dp.toPx()),
                    end = Offset(size.width, 0.5.dp.toPx()),
                    strokeWidth = 0.75.dp.toPx()
                )
            }
            .semantics { contentDescription = contentDesc },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .fillMaxHeight()
                .background(Brush.linearGradient(leftColors))
                .padding(horizontal = hPad),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(iconGap)
        ) {
            if (leftIcon != null) leftIcon()
            ChipText(text = leftText, color = leftInk, fontSize = fontSize, fontWeight = FontWeight.ExtraBold)
        }
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .background(rightBg)
                .padding(horizontal = hPad),
            contentAlignment = Alignment.Center
        ) {
            ChipText(text = rightText, color = rightInk, fontSize = fontSize, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun ChipText(
    text: String,
    color: Color,
    fontSize: TextUnit,
    fontWeight: FontWeight
) {
    Text(
        text = text,
        color = color,
        fontSize = fontSize,
        lineHeight = fontSize,
        fontWeight = fontWeight,
        letterSpacing = 0.3.sp,
        maxLines = 1,
        style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
    )
}

/* =========================================================================
   共享原创矢量微标组件（供「流光色阶」与「无界字标」共用，100% 矢量无外部资源）
   ========================================================================= */

internal enum class SpeakerTier { SURROUND, STEREO, MONO }

@Composable
internal fun DualDArchIcon(tint: Color, height: Dp) {
    Canvas(modifier = Modifier.size(width = height * 1.45f, height = height)) {
        val w = size.width
        val h = size.height
        val y0 = h * 0.09f
        val y1 = h * 0.91f
        val left = Path().apply {
            moveTo(0f, y0)
            lineTo(w * 0.225f, y0)
            cubicTo(w * 0.445f, y0, w * 0.445f, y1, w * 0.225f, y1)
            lineTo(0f, y1)
            close()
        }
        val right = Path().apply {
            moveTo(w, y0)
            lineTo(w * 0.775f, y0)
            cubicTo(w * 0.555f, y0, w * 0.555f, y1, w * 0.775f, y1)
            lineTo(w, y1)
            close()
        }
        drawPath(left, tint)
        drawPath(right, tint)
    }
}

@Composable
internal fun AtmosDomeIcon(tint: Color, height: Dp) {
    Canvas(modifier = Modifier.size(width = height * 1.27f, height = height)) {
        val w = size.width
        val h = size.height
        val outer = Path().apply {
            moveTo(w * 0.07f, h * 0.80f)
            quadraticTo(w * 0.50f, -h * 0.12f, w * 0.93f, h * 0.80f)
        }
        val inner = Path().apply {
            moveTo(w * 0.25f, h * 0.82f)
            quadraticTo(w * 0.50f, h * 0.25f, w * 0.75f, h * 0.82f)
        }
        drawPath(outer, tint, style = Stroke(width = h * 0.135f, cap = StrokeCap.Round))
        drawPath(inner, tint.copy(alpha = 0.72f), style = Stroke(width = h * 0.12f, cap = StrokeCap.Round))
        drawCircle(tint, radius = h * 0.13f, center = Offset(w * 0.50f, h * 0.84f))
    }
}

@Composable
internal fun DiscIcon(tint: Color, height: Dp) {
    Canvas(modifier = Modifier.size(height)) {
        val c = Offset(size.width / 2f, size.height / 2f)
        drawCircle(tint, radius = size.minDimension * 0.39f, center = c, style = Stroke(width = size.minDimension * 0.12f))
        drawCircle(tint, radius = size.minDimension * 0.13f, center = c)
    }
}

@Composable
internal fun CodecChipIcon(tint: Color, height: Dp) {
    Canvas(modifier = Modifier.size(height)) {
        val s = size.minDimension
        val sw = s * 0.115f
        val pinSw = s * 0.10f
        drawRoundRect(
            color = tint,
            topLeft = Offset(s * 0.20f, s * 0.20f),
            size = Size(s * 0.60f, s * 0.60f),
            cornerRadius = CornerRadius(s * 0.13f, s * 0.13f),
            style = Stroke(width = sw)
        )
        drawRoundRect(
            color = tint,
            topLeft = Offset(s * 0.39f, s * 0.39f),
            size = Size(s * 0.22f, s * 0.22f),
            cornerRadius = CornerRadius(s * 0.04f, s * 0.04f)
        )
        val p1 = s * 0.38f
        val p2 = s * 0.62f
        drawLine(tint, Offset(p1, s * 0.06f), Offset(p1, s * 0.19f), pinSw, StrokeCap.Round)
        drawLine(tint, Offset(p2, s * 0.06f), Offset(p2, s * 0.19f), pinSw, StrokeCap.Round)
        drawLine(tint, Offset(p1, s * 0.81f), Offset(p1, s * 0.94f), pinSw, StrokeCap.Round)
        drawLine(tint, Offset(p2, s * 0.81f), Offset(p2, s * 0.94f), pinSw, StrokeCap.Round)
        drawLine(tint, Offset(s * 0.06f, p1), Offset(s * 0.19f, p1), pinSw, StrokeCap.Round)
        drawLine(tint, Offset(s * 0.06f, p2), Offset(s * 0.19f, p2), pinSw, StrokeCap.Round)
        drawLine(tint, Offset(s * 0.81f, p1), Offset(s * 0.94f, p1), pinSw, StrokeCap.Round)
        drawLine(tint, Offset(s * 0.81f, p2), Offset(s * 0.94f, p2), pinSw, StrokeCap.Round)
    }
}

@Composable
internal fun LosslessWaveIcon(tint: Color, height: Dp) {
    Canvas(modifier = Modifier.size(height)) {
        val s = size.minDimension
        val sw = s * 0.132f
        drawLine(tint, Offset(s * 0.14f, s * 0.38f), Offset(s * 0.14f, s * 0.62f), sw, StrokeCap.Round)
        drawLine(tint, Offset(s * 0.37f, s * 0.20f), Offset(s * 0.37f, s * 0.80f), sw, StrokeCap.Round)
        drawLine(tint, Offset(s * 0.62f, s * 0.11f), Offset(s * 0.62f, s * 0.89f), sw, StrokeCap.Round)
        drawLine(tint, Offset(s * 0.86f, s * 0.31f), Offset(s * 0.86f, s * 0.69f), sw, StrokeCap.Round)
    }
}

@Composable
internal fun AudioWaveIcon(tint: Color, height: Dp) {
    Canvas(modifier = Modifier.size(height)) {
        val s = size.minDimension
        val p = Path().apply {
            moveTo(s * 0.12f, s * 0.50f)
            cubicTo(s * 0.23f, s * 0.22f, s * 0.34f, s * 0.22f, s * 0.44f, s * 0.50f)
            cubicTo(s * 0.54f, s * 0.78f, s * 0.65f, s * 0.78f, s * 0.75f, s * 0.50f)
            cubicTo(s * 0.80f, s * 0.35f, s * 0.85f, s * 0.35f, s * 0.89f, s * 0.50f)
        }
        drawPath(p, tint, style = Stroke(width = s * 0.128f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
internal fun SunHalfIcon(tint: Color, height: Dp) {
    Canvas(modifier = Modifier.size(height)) {
        val s = size.minDimension
        val c = Offset(s / 2f, s / 2f)
        val r = s * 0.37f
        drawCircle(tint, radius = r, center = c, style = Stroke(width = s * 0.115f))
        drawArc(
            color = tint,
            startAngle = -90f,
            sweepAngle = 180f,
            useCenter = true,
            topLeft = Offset(c.x - r, c.y - r),
            size = Size(r * 2f, r * 2f)
        )
    }
}

@Composable
internal fun Star8kIcon(tint: Color, height: Dp) {
    Canvas(modifier = Modifier.size(height)) {
        val s = size.minDimension
        val p = Path().apply {
            moveTo(s * 0.50f, s * 0.07f)
            lineTo(s * 0.61f, s * 0.39f)
            lineTo(s * 0.93f, s * 0.50f)
            lineTo(s * 0.61f, s * 0.61f)
            lineTo(s * 0.50f, s * 0.93f)
            lineTo(s * 0.39f, s * 0.61f)
            lineTo(s * 0.07f, s * 0.50f)
            lineTo(s * 0.39f, s * 0.39f)
            close()
        }
        drawPath(p, tint)
    }
}

@Composable
internal fun SpeakerIcon(tint: Color, height: Dp, tier: SpeakerTier) {
    val aspect = when (tier) {
        SpeakerTier.SURROUND -> 1.18f
        SpeakerTier.STEREO -> 1.00f
        SpeakerTier.MONO -> 0.91f
    }
    Canvas(modifier = Modifier.size(width = height * aspect, height = height)) {
        val h = size.height
        val cone = Path().apply {
            moveTo(h * 0.09f, h * 0.34f)
            lineTo(h * 0.28f, h * 0.34f)
            lineTo(h * 0.53f, h * 0.13f)
            lineTo(h * 0.53f, h * 0.87f)
            lineTo(h * 0.28f, h * 0.66f)
            lineTo(h * 0.09f, h * 0.66f)
            quadraticTo(h * 0.04f, h * 0.66f, h * 0.04f, h * 0.60f)
            lineTo(h * 0.04f, h * 0.40f)
            quadraticTo(h * 0.04f, h * 0.34f, h * 0.09f, h * 0.34f)
            close()
        }
        drawPath(cone, tint)
        when (tier) {
            SpeakerTier.SURROUND -> {
                val w1 = Path().apply {
                    moveTo(h * 0.69f, h * 0.30f)
                    quadraticTo(h * 0.84f, h * 0.50f, h * 0.69f, h * 0.70f)
                }
                val w2 = Path().apply {
                    moveTo(h * 0.87f, h * 0.16f)
                    quadraticTo(h * 1.12f, h * 0.50f, h * 0.87f, h * 0.84f)
                }
                drawPath(w1, tint, style = Stroke(width = h * 0.122f, cap = StrokeCap.Round))
                drawPath(w2, tint.copy(alpha = 0.74f), style = Stroke(width = h * 0.118f, cap = StrokeCap.Round))
            }
            SpeakerTier.STEREO -> {
                val w1 = Path().apply {
                    moveTo(h * 0.71f, h * 0.29f)
                    quadraticTo(h * 0.88f, h * 0.50f, h * 0.71f, h * 0.71f)
                }
                drawPath(w1, tint, style = Stroke(width = h * 0.125f, cap = StrokeCap.Round))
            }
            SpeakerTier.MONO -> {
                drawCircle(tint.copy(alpha = 0.80f), radius = h * 0.105f, center = Offset(h * 0.72f, h * 0.50f))
            }
        }
    }
}
