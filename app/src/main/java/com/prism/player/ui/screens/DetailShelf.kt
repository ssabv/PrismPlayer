package com.prism.player.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The detail page owns vertical scrolling. Keep a bounded number of rows in each
 * section, even for several hundred episodes or cast members.
 */
@Composable
internal fun <T> DetailShelf(
    entries: List<T>,
    wide: Boolean,
    minWidth: Dp,
    gap: Dp,
    inset: Dp = 22.dp,
    columns: Int? = null,
    stretch: Boolean = false,
    selectedIndex: Int = 0,
    rowState: LazyListState? = null,
    itemKey: ((T) -> Any)? = null,
    content: @Composable (Int, T) -> Unit
) {
    if (entries.isEmpty()) return
    if (!wide) {
        LazyRow(
            state = rowState ?: rememberLazyListState(),
            contentPadding = PaddingValues(horizontal = inset),
            horizontalArrangement = Arrangement.spacedBy(gap)
        ) {
            itemsIndexed(entries, key = itemKey?.let { id -> { _: Int, entry: T -> id(entry) } }) { index, entry ->
                content(index, entry)
            }
        }
        return
    }
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = inset)) {
        val fitting = ((maxWidth + gap) / (minWidth + gap)).toInt().coerceAtLeast(1)
        val count = columns ?: if (stretch) minOf(entries.size, fitting) else fitting
        val pageSize = count * 2
        val last = entries.lastIndex / pageSize
        var page by remember(pageSize, itemKey?.invoke(entries.first()) ?: entries.first(), selectedIndex) {
            mutableIntStateOf(selectedIndex.coerceAtLeast(0) / pageSize)
        }
        val current = page.coerceIn(0, last)
        val start = current * pageSize
        val end = minOf(entries.size, start + pageSize)
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(gap)) {
            if (last > 0) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val colors = MaterialTheme.colorScheme
                    Text("上一页", color = colors.primary.copy(alpha = if (current > 0) 1f else 0.4f),
                        modifier = Modifier.clickable(enabled = current > 0) { page = current - 1 }.padding(10.dp))
                    Text("${start + 1}–$end / ${entries.size}", color = colors.onSurfaceVariant, fontSize = 13.sp)
                    Text("下一页", color = colors.primary.copy(alpha = if (current < last) 1f else 0.4f),
                        modifier = Modifier.clickable(enabled = current < last) { page = current + 1 }.padding(10.dp))
                }
            }
            for (row in start until end step count) {
                // Center short shelves while keeping the same cell width as a full row.
                val cells = minOf(count, entries.size)
                val side = (maxWidth + gap) * ((count - cells) / (2f * count))
                Row(Modifier.fillMaxWidth().padding(horizontal = side), horizontalArrangement = Arrangement.spacedBy(gap)) {
                    repeat(cells) { column ->
                        val index = row + column
                        if (index < end) {
                            val entry = entries[index]
                            key(itemKey?.invoke(entry) ?: index) {
                                Box(Modifier.weight(1f)) { content(index, entry) }
                            }
                        } else {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}
