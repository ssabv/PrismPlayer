package com.prism.player.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.prism.player.ui.components.LiquidGlassCapsuleButton
import com.prism.player.ui.components.LiquidGlassCircleButton
import com.prism.player.ui.components.glassSource
import com.prism.player.ui.theme.LocalIsDarkTheme
import java.util.Locale
import com.prism.player.core.cache.ImageCacheHelper
import com.prism.player.core.player.PosterQualityLogic
import com.prism.player.core.server.MediaItem
import com.prism.player.ui.components.rememberCardImageRequest

@Composable
internal fun TabletDetailHero(
    layout: TabletDetailLayout,
    screenHeight: Int,
    background: Color,
    item: MediaItem,
    episodeSynopsis: String?,
    target: MediaItem,
    playLabel: String,
    canPlay: Boolean,
    expanded: Boolean,
    onToggleSynopsis: () -> Unit,
    onPlay: () -> Unit,
    onFavorite: () -> Unit,
    onPlayed: () -> Unit,
    onMore: () -> Unit,
    rating: Double?,
    panel: @Composable () -> Unit
) {
    val compact = screenHeight < 650
    val synopsis = episodeSynopsis ?: item.overview
    val contentBottomPadding = if (compact) 58.dp else 81.dp
    val context = LocalContext.current
    val backdrop = remember(item.heroBackdropUrl, item.backdropUrl) {
        PosterQualityLogic.upgradeEmbyImageUrl(
            item.heroBackdropUrl.ifBlank { item.backdropUrl }, PosterQualityLogic.HERO_BACKDROP_MAX_WIDTH, 92
        )
    }
    var failed by remember(backdrop) { mutableStateOf(false) }
    val usePoster = backdrop.isBlank() || failed
    val image = if (usePoster) item.heroPrimaryUrl.ifBlank { item.primaryUrl } else backdrop
    val minHeight = (screenHeight * 0.59f).dp.coerceIn(350.dp, 600.dp)
    val artLayer = rememberLayerBackdrop()
    val isDark = LocalIsDarkTheme.current
    val colors = MaterialTheme.colorScheme
    val foreground = if (isDark) Color.White else colors.onBackground
    val buttonTint = (if (isDark) colors.surfaceVariant else colors.surface).copy(alpha = 0.86f)
    val logoHeight = if (compact) 48.dp else 74.dp
    val titleLineHeight = if (compact) 30.sp else 37.sp
    val gap = if (compact) 7.dp else 11.dp
    val lines = if (compact) 2 else 3
    val synopsisLineHeight = 21.sp
    val metadataLineHeight = 18.sp
    val minMetadataHeight = 20.dp
    // 文字随简介展开可能移到原图区域，只给字形加阴影，避免整行叠色。
    val textStyle = LocalTextStyle.current.copy(
        shadow = Shadow(color = background, blurRadius = with(LocalDensity.current) { 2.dp.toPx() })
    )

    // f3428a8 的默认收起高度。短窗口也给按钮上方保留同样的空间，
    // 不让实际标题行数、评分或简介内容参与播放行定位。
    val headingHeight = with(LocalDensity.current) {
        val metadataHeight = maxOf(minMetadataHeight.roundToPx(), metadataLineHeight.toDp().roundToPx())
        (logoHeight.roundToPx() + titleLineHeight.toDp().roundToPx() + metadataHeight +
            (synopsisLineHeight.toDp() * lines).roundToPx() + 3 * gap.roundToPx()).toDp()
    }

    Layout(
        modifier = Modifier.fillMaxWidth(),
        content = {
            Box(Modifier.fillMaxWidth().heightIn(min = minHeight)) {
                Box(
                    Modifier.matchParentSize().glassSource(artLayer).background(background)
                ) {
                    DetailHeroArtwork(background) {
                        if (image.isNotBlank()) {
                            AsyncImage(
                                model = rememberCardImageRequest(
                                    context, image, item.id, if (usePoster) "primary" else "backdrop",
                                    if (usePoster) item.primaryTag else item.backdropTag, if (usePoster) "w1200" else "w1600",
                                    placeholderKey = ImageCacheHelper.cacheKey(item.id, "primary", item.primaryTag, "w600")
                                ),
                                onError = { failed = true },
                                contentDescription = null, contentScale = ContentScale.Crop,
                                modifier = Modifier.matchParentSize()
                            )
                        }
                    }
                }
                // 播放行始终是左列最后一行，与右侧面板底边对齐。
                Row(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth().statusBarsPadding()
                        .padding(horizontal = layout.margin.dp).padding(top = 62.dp, bottom = contentBottomPadding),
                    horizontalArrangement = Arrangement.spacedBy(layout.margin.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(gap)) {
                        Box(Modifier.fillMaxWidth().height(headingHeight), contentAlignment = Alignment.BottomStart) {
                            DetailLogoOrTitle(
                                item = item,
                                logoModifier = Modifier.widthIn(max = 300.dp).fillMaxWidth().height(logoHeight),
                                titleStyle = textStyle.copy(
                                    color = foreground,
                                    fontSize = if (compact) 24.sp else 30.sp,
                                    lineHeight = titleLineHeight
                                ),
                                logoAlignment = Alignment.CenterStart
                            )
                        }
                        Row(
                            Modifier.padding(top = 5.dp).horizontalScroll(rememberScrollState()),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            LiquidGlassCapsuleButton(
                                onClick = onPlay, enabled = canPlay, backdrop = artLayer, tintColor = buttonTint,
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Row(
                                    Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, null, Modifier.size(22.dp), tint = foreground)
                                    Text(playLabel, color = foreground, fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp, lineHeight = 19.sp, maxLines = 1)
                                }
                            }
                            LiquidGlassCircleButton(onClick = onFavorite, backdrop = artLayer, size = 48.dp, tintColor = buttonTint) {
                                Icon(
                                    if (item.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                    if (item.isFavorite) "取消收藏" else "收藏", Modifier.size(21.dp),
                                    tint = if (item.isFavorite) Color(0xFFEF4444) else foreground
                                )
                            }
                            LiquidGlassCircleButton(onClick = onPlayed, backdrop = artLayer, size = 48.dp, tintColor = buttonTint) {
                                Icon(
                                    if (target.isPlayed) Icons.Rounded.CheckCircle else Icons.Outlined.CheckCircle,
                                    if (target.isPlayed) "标记为未看" else "标记为已看", Modifier.size(21.dp),
                                    tint = if (target.isPlayed) Color(0xFF10B981) else foreground
                                )
                            }
                            LiquidGlassCircleButton(onClick = onMore, backdrop = artLayer, size = 48.dp, tintColor = buttonTint) {
                                Icon(Icons.Rounded.MoreHoriz, "更多操作", Modifier.size(21.dp), tint = foreground)
                            }
                        }
                    }
                    panel()
                }
            }
            Column(
                Modifier.padding(start = layout.margin.dp, end = (layout.panelWidth + 2 * layout.margin).dp),
                verticalArrangement = Arrangement.spacedBy(gap)
            ) {
                val metadata = buildList {
                    (item.premiereDate?.takeIf { it.isNotBlank() }?.take(10) ?: item.year?.toString())?.let { add(it) }
                    val minutes = item.runtimeMinutes
                    if (minutes > 0) add("${minutes} 分钟")
                    item.officialRating?.takeIf { it.isNotBlank() }?.let { add(it) }
                    item.genres.filter { it.isNotBlank() }.take(4).joinToString(" / ")
                        .takeIf { it.isNotBlank() }?.let { add(it) }
                }
                val score = rating?.takeIf { it.isFinite() && it > 0 }
                if (score != null || metadata.isNotEmpty()) {
                    Row(
                        Modifier.heightIn(min = minMetadataHeight),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (score != null) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Rounded.Star, "评分", Modifier.size(17.dp), tint = if (isDark) Color(0xFFFFCF59) else Color(0xFF995500))
                                Text(String.format(Locale.US, "%.1f", score), fontWeight = FontWeight.Bold,
                                    style = textStyle, fontSize = 14.sp, lineHeight = metadataLineHeight, color = foreground)
                            }
                        }
                        if (metadata.isNotEmpty()) Text(
                            metadata.joinToString("  ·  "), style = textStyle, color = foreground.copy(alpha = 0.80f),
                            fontSize = 13.sp, lineHeight = metadataLineHeight
                        )
                    }
                }
                if (synopsis.isNotBlank()) {
                    Text(
                        synopsis,
                        modifier = Modifier.widthIn(max = 660.dp).clickable(onClick = onToggleSynopsis),
                        maxLines = if (expanded) Int.MAX_VALUE else lines,
                        style = textStyle, overflow = TextOverflow.Ellipsis, fontSize = 14.sp, lineHeight = synopsisLineHeight,
                        color = foreground.copy(alpha = 0.90f)
                    )
                }
            }
        }
    ) { children, constraints ->
        val (hero, details) = children
        // 先独立测量头图与按钮，再把说明排在按钮下方。展开简介只向下延伸列表。
        val cover = hero.measure(constraints)
        val info = details.measure(constraints.copy(minHeight = 0))
        val space = gap.roundToPx()
        val infoTop = cover.height - contentBottomPadding.roundToPx() + space
        val height = maxOf(cover.height, infoTop + info.height + space)
        this.layout(cover.width, height) {
            cover.placeRelative(0, 0)
            info.placeRelative(0, infoTop)
        }
    }
}
