package com.prism.player.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prism.player.core.player.DiagnosticsSnapshot

@Composable
fun DiagnosticsHud(
    diagnostics: DiagnosticsSnapshot,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(12.dp)
    val bufferText = when {
        diagnostics.pausedForCache -> "PAUSED_FOR_CACHE"
        diagnostics.isBuffering -> "BUFFERING"
        else -> "READY"
    }

    Column(
        modifier = modifier
            .background(Color.Black.copy(alpha = 0.68f), shape)
            .border(0.75.dp, Color.White.copy(alpha = 0.2f), shape)
            .padding(horizontal = 10.dp, vertical = 7.dp)
    ) {
        HudLine(
            text = "ENGINE: ${diagnostics.engineType.label} | VO: ${diagnostics.currentVo} (cfg: ${diagnostics.voConfigured})",
            color = Color(0xFF93C5FD),
            bold = true
        )
        HudLine(
            text = "HWDEC: ${diagnostics.hwdecCurrent} (cfg: ${diagnostics.hwdecConfigured})",
            color = if (diagnostics.hwdecCurrent != "no" && diagnostics.hwdecCurrent != "-") {
                Color(0xFF6EE7B7)
            } else {
                Color(0xFFFDE68A)
            }
        )
        val dvLabel = diagnostics.dvProfileLabel.ifBlank { shortCodecName(diagnostics.videoCodec) }
        HudLine(
            text = "VIDEO: $dvLabel | ${diagnostics.width}x${diagnostics.height} | ${diagnostics.pixelFormat}/${diagnostics.hwPixelFormat}",
            color = if (dvLabel.startsWith("DV")) Color(0xFFFDE68A) else Color(0xFFE2E8F0)
        )
        HudLine(
            text = "COLOR: ${diagnostics.colormatrix} | ${diagnostics.primaries} | ${diagnostics.gamma} | peak=${diagnostics.sigPeak}"
        )
        HudLine(
            text = "TMAP: ${diagnostics.toneMapping} | hint=${diagnostics.targetColorspaceHint}"
        )
        HudLine(
            text = "AUDIO: ${diagnostics.audioCodec} | ${diagnostics.audioChannels}"
        )
        if (diagnostics.compatSummary.isNotBlank()) {
            HudLine(
                text = "COMPAT: ${diagnostics.compatSummary}",
                color = Color(0xFFFCD34D)
            )
        }
        if (diagnostics.superResStatus.isNotBlank()) {
            HudLine(
                text = "SR: ${diagnostics.superResStatus}",
                color = when {
                    diagnostics.superResActive -> Color(0xFF6EE7B7)
                    diagnostics.superResWarning -> Color(0xFFFDE68A)
                    else -> Color(0xFF94A3B8)
                },
                maxLines = 2
            )
        }
        if (diagnostics.syncInterpStatus.isNotBlank()) {
            HudLine(
                text = "SYNC: ${diagnostics.syncInterpStatus}",
                color = if (diagnostics.syncInterpStatus.contains("暂停") || diagnostics.syncInterpStatus.contains("未启用")) {
                    Color(0xFFFDE68A)
                } else {
                    Color(0xFF93C5FD)
                },
                maxLines = 2
            )
        }
        if (diagnostics.superResStatus.isBlank() && diagnostics.syncInterpStatus.isBlank() && diagnostics.enhancementStatus.isNotBlank()) {
            HudLine(text = diagnostics.enhancementStatus, maxLines = 2)
        }
        HudLine(
            text = "片源 ${diagnostics.containerFps} fps" +
                (if (diagnostics.speedTargetFps != "-") " · 倍速目标 ${diagnostics.speedTargetFps} fps" else "") +
                " · 掉帧 显示 ${diagnostics.frameDropCount} / 解码 ${diagnostics.voDropFrameCount}"
        )
        HudLine(
            text = "CACHE: $bufferText | ${diagnostics.cacheBufferingState}% | dur=${diagnostics.demuxerCacheDuration}s"
        )
    }
}

@Composable
private fun HudLine(
    text: String,
    color: Color = Color(0xFFE2E8F0),
    bold: Boolean = false,
    maxLines: Int = 1
) {
    Text(
        text = text,
        color = color,
        fontSize = 10.sp,
        lineHeight = 13.sp,
        fontFamily = FontFamily.Monospace,
        fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis
    )
}

private fun shortCodecName(raw: String): String {
    val s = raw.lowercase()
    return when {
        s.contains("dolby") || s.contains("dvhe") || s.contains("dvh1") -> "DV"
        s.contains("hevc") || s.contains("h.265") || s.contains("h265") -> "HEVC"
        s.contains("h.264") || s.contains("avc") || s.contains("h264") -> "H.264"
        s.contains("av1") || s.contains("av01") -> "AV1"
        s.contains("vp9") -> "VP9"
        s.contains("vp8") -> "VP8"
        s.contains("mpeg2") -> "MPEG2"
        else -> raw.take(12)
    }
}
