package com.prism.player.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.DropdownMenu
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prism.player.core.player.DetailTrackChoice
import com.prism.player.core.player.DetailTrackSelection
import com.prism.player.core.server.MediaStreamDetail
import com.prism.player.core.server.MediaVersionOption
import com.prism.player.core.settings.PrismSettings
import java.util.Locale

internal fun MediaVersionOption.fileLabel(): String {
    val name = filePath?.substringBefore('?')?.substringAfterLast('/')?.substringAfterLast('\\')
        ?.takeIf { it.isNotBlank() } ?: versionName.ifBlank { item.name }
    val video = listOfNotNull(techSpecs.resolutionLabel, techSpecs.videoCodecLabel, techSpecs.hdrLabel)
        .filter { it.isNotBlank() }.joinToString(" ")
    val size = when {
        sizeBytes >= 1_073_741_824 -> String.format(Locale.US, "%.1f GB", sizeBytes / 1_073_741_824.0)
        sizeBytes > 0 -> String.format(Locale.US, "%.1f MB", sizeBytes / 1_048_576.0)
        else -> techSpecs.fileSizeLabel
    }
    val rate = bitrateMbps?.takeIf { it > 0 }?.let { String.format(Locale.US, "%.1f Mbps", it) }
    val spec = listOfNotNull(video, size, rate).filter { it.isNotBlank() }.joinToString(" / ")
    return if (spec.isBlank()) name else "$name\n$spec"
}

private fun DetailTrackChoice.label(): String {
    val description = stream.displayTitle.ifBlank {
        listOfNotNull(stream.displayLanguage ?: stream.language, stream.title, stream.codec, stream.channels)
            .joinToString(" · ")
    }
    return "${ordinal + 1} · $description" + if (stream.isExternal) " · 外挂" else ""
}

@Composable
internal fun DetailVersionPanel(
    ranked: List<MediaVersionOption>,
    selected: MediaVersionOption?,
    streams: List<MediaStreamDetail>,
    settings: PrismSettings,
    selection: DetailTrackSelection,
    loading: Boolean,
    onVersion: (MediaVersionOption) -> Unit,
    onTracks: (DetailTrackSelection) -> Unit,
    modifier: Modifier = Modifier
) {
    val sources = remember(ranked) { ranked.distinctBy { it.server.id } }
    val versions = remember(ranked, selected?.server?.id) { ranked.filter { it.server.id == selected?.server?.id } }
    val audio = remember(streams) {
        streams.filter { it.type.equals("Audio", true) }.mapIndexed { index, stream -> DetailTrackChoice(stream, index) }
    }
    val subtitles = remember(streams, settings.enableEmbeddedSubtitles, settings.enableExternalSubtitles) {
        val tracks = streams.filter { it.type.equals("Subtitle", true) }
        // Sidecars are loaded separately and do not consume an embedded track position.
        val (external, embedded) = tracks.partition { it.isExternal }
        val visible = embedded.filter { settings.enableEmbeddedSubtitles } +
            external.filter { settings.enableExternalSubtitles && it.streamIndex != null }
        visible.mapIndexed { index, stream -> DetailTrackChoice(stream, index) }
    }
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = modifier.clip(shape).background(colors.surface.copy(alpha = 0.88f))
            .border(0.7.dp, colors.outline.copy(alpha = 0.22f), shape).padding(horizontal = 14.dp, vertical = 4.dp)
    ) {
        val empty = if (loading) "正在获取资源…" else "默认来源"
        DetailDropdown("来源", sources.map { it.server.displayName },
            sources.indexOfFirst { it.server.id == selected?.server?.id }, empty) { onVersion(sources[it]) }
        HorizontalDivider(color = colors.outline.copy(alpha = 0.14f))
        val fileLabels = remember(versions) { versions.map { it.fileLabel() } }
        DetailDropdown("版本文件", fileLabels,
            versions.indexOfFirst { it.id == selected?.id }, if (loading) empty else "默认版本") { onVersion(versions[it]) }
        HorizontalDivider(color = colors.outline.copy(alpha = 0.14f))
        DetailDropdown("音轨", listOf("自动") + audio.map { it.label() }, audio.indexOfFirst { it == selection.audio } + 1) {
            onTracks(selection.copy(audio = audio.getOrNull(it - 1)))
        }
        HorizontalDivider(color = colors.outline.copy(alpha = 0.14f))
        val subtitleIndex = when {
            selection.subtitlesOff -> 1
            selection.subtitle == null -> 0
            else -> subtitles.indexOf(selection.subtitle).let { if (it < 0) 0 else it + 2 }
        }
        DetailDropdown("字幕", listOf("自动", "关闭字幕") + subtitles.map { it.label() }, subtitleIndex) {
            onTracks(selection.copy(subtitle = subtitles.getOrNull(it - 2), subtitlesOff = it == 1))
        }
    }
}

@Composable
private fun DetailDropdown(
    title: String,
    labels: List<String>,
    selected: Int,
    empty: String = "自动",
    choose: (Int) -> Unit
) {
    var open by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val menuWidth = maxWidth
        Row(
            modifier = Modifier.fillMaxWidth().clickable(enabled = labels.isNotEmpty()) { open = true }
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, color = colors.onSurfaceVariant, fontSize = 12.sp, lineHeight = 16.sp)
                Text(labels.getOrNull(selected) ?: empty, color = colors.onSurface, fontSize = 14.sp,
                    lineHeight = 20.sp, fontWeight = FontWeight.Medium)
            }
            if (labels.isNotEmpty()) Icon(Icons.Rounded.KeyboardArrowDown, null, tint = colors.onSurfaceVariant)
        }
        DropdownMenu(
            expanded = open && labels.isNotEmpty(),
            onDismissRequest = { open = false },
            modifier = Modifier.width(menuWidth).heightIn(max = 360.dp)
        ) {
            labels.forEachIndexed { index, label ->
                Row(
                    modifier = Modifier.fillMaxWidth().clickable {
                        open = false
                        choose(index)
                    }.heightIn(min = 48.dp).padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(label, modifier = Modifier.weight(1f), fontSize = 14.sp, lineHeight = 20.sp,
                        color = if (index == selected) colors.primary else colors.onSurface)
                    if (index == selected) Icon(Icons.Rounded.Check, "已选择", tint = colors.primary)
                }
            }
        }
    }
}
