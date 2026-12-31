package com.prism.player.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import com.prism.player.core.player.HeroTransitionMath

/** Retained only while the home carousel item is composed. Never serialize drawing layers. */
class HeroCaptions internal constructor(
    internal val title: CaptionSlot,
    internal val ratings: CaptionSlot,
    internal val metadata: CaptionSlot,
    internal val overview: CaptionSlot,
    internal val alignStart: Boolean = false
)

internal class CaptionSlot(val layer: GraphicsLayer) {
    var source: Rect? = null
    var destination by mutableStateOf<Rect?>(null)
    var recorded = false
}

@Composable
internal fun rememberHeroCaptions(itemKey: String?, alignStart: Boolean = false): HeroCaptions = key(itemKey, alignStart) {
    val title = rememberGraphicsLayer()
    val ratings = rememberGraphicsLayer()
    val metadata = rememberGraphicsLayer()
    val overview = rememberGraphicsLayer()
    remember(alignStart) { HeroCaptions(CaptionSlot(title), CaptionSlot(ratings), CaptionSlot(metadata), CaptionSlot(overview), alignStart) }
}

internal fun Modifier.captureCaption(slot: CaptionSlot, visible: Boolean): Modifier =
    onGloballyPositioned { if (visible) slot.source = it.boundsInWindow() }
        .drawWithContent {
            if (visible) {
                slot.layer.record { this@drawWithContent.drawContent() }
                slot.recorded = true
                drawLayer(slot.layer)
            }
        }

internal class CaptionTransition(val captions: HeroCaptions, val progress: () -> Float)
internal val LocalCaptionTransition = staticCompositionLocalOf<CaptionTransition?> { null }

internal fun Modifier.captionTarget(transition: CaptionTransition?, slot: CaptionSlot?): Modifier {
    if (transition == null || slot == null) return this
    return onGloballyPositioned { slot.destination = it.boundsInWindow() }
        .graphicsLayer {
            alpha = HeroTransitionMath.captionArrival(transition.progress())
        }
}

@Composable
internal fun FlyingCaptions(captions: HeroCaptions, progress: Float, flight: Float) {
    if (progress >= 0.95f) return
    @Composable
    fun Fly(slot: CaptionSlot, fallbackScale: Float, secondary: Boolean = false, allowScale: Boolean = true) {
        val source = slot.source ?: return
        if (!slot.recorded || slot.layer.isReleased || source.isEmpty) return
        val dest = if (secondary) null else slot.destination?.takeUnless { it.isEmpty }
        val end = dest?.center ?: source.center
        val scale = if (secondary || !allowScale) 1f else {
            dest?.let { (it.height / source.height.coerceAtLeast(1f)).coerceIn(0.65f, 1.35f) } ?: fallbackScale
        }
        val fade = if (secondary) HeroTransitionMath.secondaryFade(progress)
            else 1f - HeroTransitionMath.captionReveal(progress)
        if (fade <= 0f) return
        Canvas(Modifier.fillMaxSize().graphicsLayer {
            compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.ModulateAlpha
            alpha = fade
        }) {
            if (slot.layer.isReleased) return@Canvas
            val zoom = 1f + (scale - 1f) * flight
            val lift = if (secondary) 10.dp.toPx() * (1f - fade) else 0f
            val (tx, ty, pivot) = if (captions.alignStart && dest != null && !secondary) {
                val dx = (dest.left - source.left) * flight
                val dy = (dest.center.y - source.center.y) * flight
                val x = if (zoom == 1f) kotlin.math.round(source.left + dx) else source.left + dx
                val y = if (zoom == 1f) kotlin.math.round(source.top + dy - lift) else source.top + dy - lift
                Triple(x, y, androidx.compose.ui.geometry.Offset(0f, source.height / 2f))
            } else {
                val offset = (end - source.center) * flight
                val x = if (zoom == 1f) kotlin.math.round(source.left + offset.x) else source.left + offset.x
                val y = if (zoom == 1f) kotlin.math.round(source.top + offset.y - lift) else source.top + offset.y - lift
                Triple(x, y, source.center - source.topLeft)
            }
            withTransform({
                translate(tx, ty)
                scale(zoom, zoom, pivot)
            }) { drawLayer(slot.layer) }
        }
    }
    Fly(captions.title, 96f / 82f, allowScale = true)
    Fly(captions.ratings, 1f, allowScale = false)
    Fly(captions.metadata, 1f, true)
    Fly(captions.overview, 1f, true)
}
