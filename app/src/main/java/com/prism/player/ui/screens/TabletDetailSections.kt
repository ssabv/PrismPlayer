package com.prism.player.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.prism.player.core.server.MediaPerson
import com.prism.player.core.server.MediaSeason
import com.prism.player.ui.theme.PrismColors

@Composable
internal fun TabletEpisodeHeader(
    layout: TabletDetailLayout,
    seasons: List<MediaSeason>,
    selectedSeason: Int,
    currentSeasonLabel: String,
    episodeCount: Int,
    loading: Boolean,
    onSeason: (Int) -> Unit,
    onSchedule: (() -> Unit)?,
    onEpisodeList: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val secondary = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        Modifier.fillMaxWidth().padding(horizontal = layout.margin.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box {
            Row(
                Modifier.clickable(enabled = seasons.size > 1) { expanded = true }.heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    currentSeasonLabel,
                    color = MaterialTheme.colorScheme.onBackground, fontSize = 20.sp, fontWeight = FontWeight.Bold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                if (seasons.size > 1) Icon(Icons.Rounded.KeyboardArrowDown, "切换季", Modifier.size(22.dp), tint = secondary)
            }
            DropdownMenu(expanded, onDismissRequest = { expanded = false }, modifier = Modifier.heightIn(max = 320.dp)) {
                seasons.indices.forEach { index ->
                    DropdownMenuItem(
                        text = { Text(seasons.seasonLabel(index), color = if (index == selectedSeason) PrismColors.AccentBlue else MaterialTheme.colorScheme.onSurface) },
                        onClick = {
                            expanded = false
                            if (index != selectedSeason) onSeason(index)
                        }
                    )
                }
            }
        }
        if (onSchedule != null) IconButton(onClick = onSchedule) {
            Icon(Icons.Rounded.CalendarMonth, "播出对照表", Modifier.size(20.dp), tint = secondary)
        }
        Spacer(Modifier.weight(1f))
        Row(
            Modifier.clickable(onClick = onEpisodeList).heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(if (loading && episodeCount == 0) "全部剧集" else "共 $episodeCount 集", fontSize = 14.sp, color = secondary)
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "全部剧集", Modifier.size(19.dp), tint = secondary)
        }
    }
}

@Composable
internal fun TabletCastRow(people: List<MediaPerson>, layout: TabletDetailLayout) {
    val size = layout.personSize.dp
    LazyRow(
        contentPadding = PaddingValues(horizontal = layout.margin.dp),
        horizontalArrangement = Arrangement.spacedBy(layout.gap.dp)
    ) {
        items(people) { person ->
            Column(Modifier.width(size), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(
                    Modifier.fillMaxWidth().aspectRatio(2f / 3f).clip(RoundedCornerShape(15.dp))
                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)),
                    contentAlignment = Alignment.Center
                ) {
                    if (person.imageUrl.isNullOrBlank()) {
                        Text(person.name.take(1), fontSize = 34.sp, fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        AsyncImage(
                            model = detailImageRequest(person.imageUrl), contentDescription = person.name,
                            modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop,
                            alignment = Alignment.TopCenter
                        )
                    }
                }
                Text(
                    person.name, fontSize = 14.sp, lineHeight = 19.sp, fontWeight = FontWeight.SemiBold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(top = 4.dp)
                )
                Text(
                    person.role, fontSize = 12.sp, lineHeight = 16.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
internal fun detailImageRequest(url: String): ImageRequest {
    val context = LocalContext.current
    return remember(context, url) { ImageRequest.Builder(context).data(url).crossfade(false).build() }
}
