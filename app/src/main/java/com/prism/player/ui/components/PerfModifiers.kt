package com.prism.player.ui.components

import android.content.Context
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import coil.request.ImageRequest
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.prism.player.core.cache.ImageCacheHelper
import kotlin.math.roundToInt

/**
 * 滚动/转场性能辅助。
 */
fun Modifier.repaintBoundary(): Modifier = this.graphicsLayer { }

/**
 * 仅在液态玻璃启用时才挂载 layerBackdrop，关闭液态玻璃时直接跳过离屏背景录制。
 */
@Composable
fun Modifier.glassSource(backdrop: LayerBackdrop): Modifier =
    if (LocalGlassOptions.current.enabled) this.layerBackdrop(backdrop) else this

/**
 * 半分辨率装饰性全屏模糊层：先按 1/2 分辨率测量与模糊再放大回原尺寸，
 * 视觉几乎无差别但 GPU 像素填充开销直降约 75%。
 */
fun Modifier.diffusionLayer(radius: Dp): Modifier = this.layout { measurable, constraints ->
    val targetW = constraints.maxWidth
    val targetH = constraints.maxHeight
    if (targetW == Constraints.Infinity || targetH == Constraints.Infinity || targetW < 4 || targetH < 4) {
        val p = measurable.measure(constraints)
        return@layout layout(p.width, p.height) { p.place(0, 0) }
    }
    val halfW = (targetW / 2).coerceAtLeast(2)
    val halfH = (targetH / 2).coerceAtLeast(2)
    val placeable = measurable.measure(Constraints.fixed(halfW, halfH))
    val halfRadiusPx = (radius.toPx() * 0.5f).coerceAtLeast(0.5f)
    layout(targetW, targetH) {
        placeable.placeWithLayer(0, 0) {
            transformOrigin = TransformOrigin(0f, 0f)
            scaleX = targetW.toFloat() / halfW.toFloat()
            scaleY = targetH.toFloat() / halfH.toFloat()
            compositingStrategy = CompositingStrategy.Offscreen
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                renderEffect = BlurEffect(halfRadiusPx, halfRadiusPx, TileMode.Clamp)
            }
        }
    }
}

/**
 * 非 State 坐标持有者：滚动时只更新普通字段、零重组，点击或长按瞬间再计算 boundsInWindow()。
 */
class CardPlacement {
    private var coords: LayoutCoordinates? = null
    val modifier: Modifier = Modifier.onPlaced { coords = it }
    fun bounds(): Rect? = coords?.takeIf { it.isAttached }?.boundsInWindow()
}

/**
 * 复用卡片 ImageRequest，避免列表重组时反复构造 Coil 请求对象。
 */
@Composable
fun rememberCardImageRequest(
    context: Context,
    url: String,
    itemId: String,
    imageType: String,
    imageTag: String?,
    sizeTier: String,
    placeholderKey: String? = null
): ImageRequest = remember(context, url, itemId, imageType, imageTag, sizeTier, placeholderKey) {
    ImageCacheHelper.buildCachedImageRequest(
        context = context,
        url = url,
        itemId = itemId,
        imageType = imageType,
        imageTag = imageTag,
        sizeTier = sizeTier,
        placeholderKey = placeholderKey
    )
}
