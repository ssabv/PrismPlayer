package com.prism.player.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prism.player.core.player.InitialTracks
import com.prism.player.core.server.MediaStreamDetail
import com.prism.player.core.server.MediaVersionOption

@Composable
internal fun TabletPlaybackPanel(
    width: Dp,
    versions: List<MediaVersionOption>,
    version: MediaVersionOption?,
    fallbackServer: String,
    fallbackFile: String?,
    streams: List<MediaStreamDetail>,
    tracks: InitialTracks,
    savedTracks: com.prism.player.core.settings.SeriesTrackPreference?,
    audioPreference: String,
    subtitles: List<MediaStreamDetail>,
    subtitleIndex: Int,
    subtitlesEnabled: Boolean,
    loading: Boolean,
    onVersion: (MediaVersionOption) -> Unit,
    onTracks: (InitialTracks) -> Unit
) {
    val sources = remember(versions) { versions.distinctBy { it.server.id } }
    val files = remember(versions, version?.server?.id) { versions.filter { it.server.id == version?.server?.id } }
    val filenames = remember(files) { files.map { versionFileName(it.filePath, it.versionName) } }
    val audio = remember(streams) { streams.filter { it.type.equals("Audio", true) } }
    val fileInfo = remember(version) {
        version?.let { v ->
            listOf(v.specBadges.take(3).joinToString(" "), v.metaLine)
                .filter { it.isNotBlank() }.joinToString("  /  ")
        }.orEmpty()
    }
    val audioIndex = tracks.audio?.position ?: remember(audio, savedTracks, audioPreference) {
        audio.preferredTrackIndex(savedTracks, audioPreference, subtitles = false)
    }
    val subtitleOptions = remember(subtitles) {
        if (subtitles.isEmpty()) emptyList() else listOf("关闭字幕") + subtitles.map { it.trackLabel() }
    }
    val shape = RoundedCornerShape(20.dp)
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.width(width).clip(shape).background(colors.surface.copy(alpha = 0.90f))
            .border(1.dp, colors.onSurface.copy(alpha = 0.14f), shape)
    ) {
        PanelDropdown(
            Icons.Rounded.Dns, "来源", width, sources.map { it.server.displayName },
            sources.indexOfFirst { it.server.id == version?.server?.id },
            fallbackServer.ifBlank { "当前服务器" }
        ) { index ->
            // Each source starts with its highest ranked file.
            if (sources[index].server.id != version?.server?.id) onVersion(sources[index])
        }
        PanelDivider()
        PanelDropdown(
            Icons.Rounded.Movie, "版本文件", width, filenames,
            files.indexOfFirst { it.id == version?.id },
            if (loading && fallbackFile.isNullOrBlank()) "正在加载…" else versionFileName(fallbackFile, "默认版本"),
            fileNames = true, secondary = fileInfo
        ) { onVersion(files[it]) }
        PanelDivider()
        PanelDropdown(
            Icons.Rounded.VolumeUp, "音轨", width, remember(audio) { audio.map { it.trackLabel() } },
            audioIndex, if (loading && streams.isEmpty()) "正在加载音轨…" else "暂无音轨",
            secondary = audio.getOrNull(audioIndex)?.trackDescription().orEmpty(),
            onReset = if (tracks.audio != null) ({ onTracks(tracks.copy(audio = null)) }) else null
        ) { onTracks(tracks.copy(audio = audio.choiceAt(it))) }
        PanelDivider()
        PanelDropdown(
            Icons.Rounded.Subtitles, "字幕", width, subtitleOptions,
            subtitleIndex + 1, when {
                !subtitlesEnabled -> "关闭字幕"
                loading && streams.isEmpty() -> "正在加载字幕…"
                else -> "暂无字幕"
            },
            secondary = subtitles.getOrNull(subtitleIndex)?.trackDescription().orEmpty(),
            onReset = if (tracks.subtitle != null || tracks.subtitlesOff) ({
                onTracks(tracks.copy(subtitle = null, subtitlesOff = false))
            }) else null
        ) { onTracks(tracks.copy(subtitle = subtitles.choiceAt(it - 1), subtitlesOff = it == 0)) }
    }
}

private fun MediaStreamDetail.trackDescription(): String = buildList {
    if (isDefault) add("默认")
    if (isExternal) add("外挂")
    for (value in listOfNotNull(title, codec, channels)) {
        if (value.isNotBlank() && !displayTitle.contains(value, ignoreCase = true)) add(value)
    }
}.distinct().joinToString(" · ")

@Composable
private fun PanelDivider() {
    HorizontalDivider(
        Modifier.padding(horizontal = 16.dp), thickness = 0.5.dp,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
    )
}

@Composable
private fun PanelDropdown(
    icon: ImageVector,
    label: String,
    width: Dp,
    options: List<String>,
    selected: Int,
    fallback: String,
    fileNames: Boolean = false,
    secondary: String = "",
    onReset: (() -> Unit)? = null,
    onSelect: (Int) -> Unit
) {
    var expanded by remember(options) { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val enabled = options.size > 1 || (fileNames && options.isNotEmpty()) || onReset != null
    // Reserve both baselines in every row, including when only one is used.
    val rowHeight = with(LocalDensity.current) {
        (19.sp.toDp() + 16.sp.toDp() + 22.dp).coerceAtLeast(58.dp)
    }
    Box {
        Row(
            Modifier.fillMaxWidth().height(rowHeight)
                .clickable(enabled = enabled) { expanded = true }
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(icon, label, Modifier.size(20.dp), tint = colors.onSurfaceVariant)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    options.getOrNull(selected) ?: fallback,
                    fontSize = 14.sp, lineHeight = 19.sp,
                    fontWeight = FontWeight.Medium, color = colors.onSurface,
                    maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis
                )
                if (secondary.isNotBlank()) Text(
                    secondary, color = colors.onSurfaceVariant, fontSize = 12.sp, lineHeight = 16.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
            if (enabled) Icon(Icons.Rounded.KeyboardArrowDown, null, Modifier.size(19.dp), tint = colors.onSurface)
        }
        DropdownMenu(
            expanded = expanded, onDismissRequest = { expanded = false },
            modifier = Modifier.width(width).heightIn(max = 320.dp),
            shape = RoundedCornerShape(16.dp),
            containerColor = colors.surface
        ) {
            if (onReset != null) {
                DropdownMenuItem(text = { Text("恢复播放偏好") }, onClick = {
                    expanded = false
                    onReset()
                })
            }
            options.forEachIndexed { index, option ->
                DropdownMenuItem(
                    text = {
                        Text(
                            if (fileNames) keepEpisodeNumberTogether(option) else option,
                            fontSize = 14.sp, lineHeight = 20.sp,
                            color = if (index == selected) colors.primary else colors.onSurface,
                            modifier = Modifier.padding(vertical = 6.dp)
                        )
                    },
                    trailingIcon = {
                        if (index == selected) Icon(Icons.Rounded.Check, "已选", tint = colors.primary)
                    },
                    onClick = {
                        expanded = false
                        onSelect(index)
                    }
                )
            }
        }
    }
}
