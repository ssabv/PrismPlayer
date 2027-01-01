package com.prism.player.ui.components

import android.os.Build
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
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
import com.prism.player.core.cache.ImageCacheHelper
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop

/** Only record a source when the matching glass effects can consume it. */
@Composable
internal fun Modifier.glassSource(backdrop: LayerBackdrop): Modifier =
    if (LocalGlassOptions.current.enabled) layerBackdrop(backdrop) else this

/**
 * For decorative, full-size gradients and defocused artwork only. Render to
 * half-size bounds, then scale the layer (including the blur) to its exact slot.
 */
internal fun Modifier.diffusionLayer(radius: Dp): Modifier = layout { measurable, constraints ->
    if (!constraints.hasFixedWidth || !constraints.hasFixedHeight ||
        constraints.maxWidth < 2 || constraints.maxHeight < 2
    ) {
        val child = measurable.measure(constraints)
        layout(child.width, child.height) { child.place(0, 0) }
    } else {
        val w = constraints.maxWidth
        val h = constraints.maxHeight
        val child = measurable.measure(Constraints.fixed((w + 1) / 2, (h + 1) / 2))
        val blurPx = radius.toPx() / 2f
        val effect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && blurPx > 0f) {
            BlurEffect(blurPx, blurPx, TileMode.Clamp)
        } else null
        layout(w, h) {
            child.placeWithLayer(0, 0) {
                transformOrigin = TransformOrigin(0f, 0f)
                scaleX = w.toFloat() / child.width
                scaleY = h.toFloat() / child.height
                compositingStrategy = CompositingStrategy.Offscreen
                renderEffect = effect
            }
        }
    }
}

fun Modifier.repaintBoundary(): Modifier = this.graphicsLayer { }

/** Read current window bounds on tap, without writing snapshot state on every scroll. */
internal class CardPlacement {
    private var coordinates: LayoutCoordinates? = null
    val modifier = Modifier.onPlaced { coordinates = it }
    fun bounds() = coordinates?.takeIf { it.isAttached }?.boundsInWindow()
}

/** Keep Coil's layout-aware AsyncImage sizing while reusing the request across recompositions. */
@Composable
internal fun rememberCardImageRequest(
    context: Context,
    url: String,
    itemId: String,
    imageType: String,
    imageTag: String?,
    sizeTier: String
): ImageRequest = remember(context, url, itemId, imageType, imageTag, sizeTier) {
    ImageCacheHelper.buildCachedImageRequest(context, url, itemId, imageType, imageTag, sizeTier)
}
