package com.prism.player.ui.screens

import androidx.compose.foundation.background

import android.graphics.Bitmap
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.view.PixelCopy
import android.view.SurfaceView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.DrawTransform
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.highlight.HighlightStyle
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.math.roundToInt

/**
 * Only the decoder SurfaceView is sampled. Never record Compose controls into their own backdrop.
 */
internal class VideoFrost {
    var surface by mutableStateOf<SurfaceView?>(null)
    var frame by mutableStateOf<Sample?>(null)

    class Sample(
        val image: ImageBitmap,
        val origin: IntOffset,
        val size: IntSize,
        val topLeftLuma: Float,
        val topRightLuma: Float,
        val panelLuma: Float
    )
}

internal enum class PlayerGlassRole {
    CLEAR_ORB,
    CLEAR_CAPSULE,
    FROSTED_PANEL
}

@Composable
internal fun rememberVideoFrost(
    source: String?,
    visible: Boolean,
    playing: Boolean,
    snapshotKey: Any? = null
): VideoFrost {
    val frost = remember { VideoFrost() }
    val view = frost.surface
    // 一次性静态截帧模糊（参考 EplayerX 思路）：仅在控条/弹窗打开或切换的那一瞬截一次视频画面并定格，
    // 不做后台持续逐帧实时模糊，零掉帧开销且呈现真实柔和的画面透色磨砂质感。
    LaunchedEffect(view, source, visible, snapshotKey) {
        if (view == null || !visible) {
            frost.frame = null
            return@LaunchedEffect
        }
        val copyThread = HandlerThread("PrismVideoFrostSnap").apply { start() }
        val handler = Handler(copyThread.looper)
        val xy = IntArray(2)
        val useGpuEffects = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        try {
            var attempt = 0
            while (isActive && attempt < 3) {
                if (!view.isAttachedToWindow || !view.holder.surface.isValid || view.width == 0 || view.height == 0) {
                    attempt++
                    delay(80L)
                    continue
                }
                val w = if (useGpuEffects) 160 else 120
                val maxH = if (useGpuEffects) 260 else 256
                val minH = if (useGpuEffects) 24 else 16
                val h = (w * view.height.toFloat() / view.width).roundToInt().coerceIn(minH, maxH)
                val target = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)

                val status = suspendCancellableCoroutine<Int> { cont ->
                    try {
                        PixelCopy.request(view, target, { result ->
                            if (cont.isActive) cont.resume(result)
                        }, handler)
                    } catch (_: IllegalArgumentException) {
                        if (cont.isActive) cont.resume(PixelCopy.ERROR_SOURCE_INVALID)
                    }
                }

                if (status == PixelCopy.SUCCESS) {
                    val processed = withContext(Dispatchers.Default) {
                        val lumas = computeRegionLumas(target)
                        val image = if (useGpuEffects) {
                            target.copy(Bitmap.Config.ARGB_8888, false)?.asImageBitmap()
                        } else {
                            soften(target)
                        }
                        if (image == null) null else image to lumas
                    }
                    if (processed != null && isActive) {
                        val (image, lumas) = processed
                        view.getLocationInWindow(xy)
                        frost.frame = VideoFrost.Sample(
                            image = image,
                            origin = IntOffset(xy[0], xy[1]),
                            size = IntSize(view.width, view.height),
                            topLeftLuma = lumas.first.coerceIn(0f, 1f),
                            topRightLuma = lumas.second.coerceIn(0f, 1f),
                            panelLuma = lumas.third.coerceIn(0f, 1f)
                        )
                        break
                    }
                }
                attempt++
                delay(90L)
            }
        } finally {
            copyThread.quitSafely()
        }
    }
    return frost
}

/**
 * Lightweight 6x4 grid luminance sampling (24 getPixel reads, zero allocations).
 */
private fun computeRegionLumas(bitmap: Bitmap): Triple<Float, Float, Float> {
    val w = bitmap.width
    val h = bitmap.height
    if (w <= 0 || h <= 0) return Triple(0.25f, 0.25f, 0.25f)

    var tlSum = 0f
    var tlCount = 0
    var trSum = 0f
    var trCount = 0
    var pnSum = 0f
    var pnCount = 0

    for (row in 0 until 4) {
        val y = ((row + 0.5f) * h / 4f).toInt().coerceIn(0, h - 1)
        for (col in 0 until 6) {
            val x = ((col + 0.5f) * w / 6f).toInt().coerceIn(0, w - 1)
            val c = bitmap.getPixel(x, y)
            val r = (c shr 16) and 0xFF
            val g = (c shr 8) and 0xFF
            val b = c and 0xFF
            val luma = (0.2126f * r + 0.7152f * g + 0.0722f * b) / 255f
            if (row == 0 && col in 0..1) {
                tlSum += luma
                tlCount++
            }
            if (row == 0 && col in 3..5) {
                trSum += luma
                trCount++
            }
            if (col in 2..5) {
                pnSum += luma
                pnCount++
            }
        }
    }
    return Triple(
        if (tlCount > 0) tlSum / tlCount else 0.25f,
        if (trCount > 0) trSum / trCount else 0.25f,
        if (pnCount > 0) pnSum / pnCount else 0.25f
    )
}

/**
 * Fallback 2-pass separable box blur for API 26–30 where GPU RenderEffect blur is unavailable.
 */
private fun soften(bitmap: Bitmap): ImageBitmap {
    val w = bitmap.width
    val h = bitmap.height
    val pixels = IntArray(w * h)
    val tmp = IntArray(pixels.size)
    bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
    fun pass(src: IntArray, dst: IntArray, length: Int, rows: Int, step: Int, stride: Int) {
        val radius = 4
        for (row in 0 until rows) {
            var r = 0
            var g = 0
            var b = 0
            val base = row * stride
            fun sample(i: Int, sign: Int) {
                val c = src[base + i.coerceIn(0, length - 1) * step]
                r += ((c shr 16) and 255) * sign
                g += ((c shr 8) and 255) * sign
                b += (c and 255) * sign
            }
            for (i in -radius..radius) sample(i, 1)
            for (i in 0 until length) {
                dst[base + i * step] = android.graphics.Color.rgb(r / 9, g / 9, b / 9)
                sample(i - radius, -1)
                sample(i + radius + 1, 1)
            }
        }
    }
    repeat(2) {
        pass(pixels, tmp, w, h, 1, w)
        pass(tmp, pixels, h, w, w, 1)
    }
    return Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888).asImageBitmap()
}

/**
 * Standalone Backdrop feeding Kyant Backdrop's optical refraction pipeline from the shared
 * SurfaceView sample bitmap. Structurally immune to LayerBackdrop self-reference cycles.
 */
internal class VideoFrostBackdrop(
    val frost: VideoFrost
) : Backdrop {
    private val inverseScope = PrismInverseLayerScope()

    override val isCoordinatesDependent: Boolean = true

    override fun DrawScope.drawBackdrop(
        density: Density,
        coordinates: LayoutCoordinates?,
        layerBlock: (GraphicsLayerScope.() -> Unit)?
    ) {
        val coords = coordinates?.takeIf { it.isAttached } ?: return
        val frame = frost.frame
        val unscaledOrigin = if (layerBlock != null) {
            val half = Offset(size.width * 0.5f, size.height * 0.5f)
            coords.localToWindow(half) - half
        } else {
            coords.positionInWindow()
        }
        withTransform({
            if (layerBlock != null) {
                inverseScope.applyInverse(this, density, size, layerBlock)
            }
        }) {
            val pad = 160f
            drawRect(
                brush = Brush.linearGradient(
                    listOf(Color(0xFF8493A7), Color(0xFF546377), Color(0xFF708294)),
                    start = Offset.Zero, end = Offset(size.width, size.height)
                ),
                topLeft = Offset(-pad, -pad),
                size = Size(size.width + pad * 2f, size.height + pad * 2f)
            )
            if (frame != null) {
                drawImage(
                    image = frame.image,
                    dstOffset = IntOffset(
                        (frame.origin.x - unscaledOrigin.x).roundToInt(),
                        (frame.origin.y - unscaledOrigin.y).roundToInt()
                    ),
                    dstSize = frame.size,
                    // Keep the satin base visible on a black decoder frame or letterbox.
                    alpha = .58f + .34f * (frame.panelLuma * 5f).coerceIn(0f, 1f),
                    filterQuality = FilterQuality.Medium
                )
            }
        }
    }
}

/**
 * Public-API inverse GraphicsLayerScope replacement (Kyant Backdrop's InverseLayerScope is internal).
 */
private class PrismInverseLayerScope : GraphicsLayerScope {
    override var density: Float = 1f
    override var fontScale: Float = 1f
    override var scaleX: Float = 1f
    override var scaleY: Float = 1f
    override var alpha: Float = 1f
    override var translationX: Float = 0f
    override var translationY: Float = 0f
    override var shadowElevation: Float = 0f
    override var ambientShadowColor: Color = Color.Black
    override var spotShadowColor: Color = Color.Black
    override var rotationX: Float = 0f
    override var rotationY: Float = 0f
    override var rotationZ: Float = 0f
    override var cameraDistance: Float = 8f
    override var transformOrigin: TransformOrigin = TransformOrigin.Center
    override var shape: Shape = RectangleShape
    override var clip: Boolean = false
    override var renderEffect: RenderEffect? = null
    override var colorFilter: ColorFilter? = null
    override var blendMode: BlendMode = BlendMode.SrcOver
    override var compositingStrategy: CompositingStrategy = CompositingStrategy.Auto
    override var size: Size = Size.Unspecified

    fun applyInverse(
        transform: DrawTransform,
        targetDensity: Density,
        layerSize: Size,
        layerBlock: GraphicsLayerScope.() -> Unit
    ) {
        density = targetDensity.density
        fontScale = targetDensity.fontScale
        scaleX = 1f
        scaleY = 1f
        alpha = 1f
        translationX = 0f
        translationY = 0f
        shadowElevation = 0f
        rotationX = 0f
        rotationY = 0f
        rotationZ = 0f
        transformOrigin = TransformOrigin.Center
        size = layerSize

        layerBlock()

        val invSx = if (scaleX != 0f) 1f / scaleX else 1f
        val invSy = if (scaleY != 0f) 1f / scaleY else 1f
        val pivot = Offset(
            transformOrigin.pivotFractionX * layerSize.width,
            transformOrigin.pivotFractionY * layerSize.height
        )
        transform.scale(invSx, invSy, pivot)
        transform.rotate(-rotationZ, pivot)
        transform.translate(-translationX, -translationY)
    }
}

@Composable
internal fun rememberVideoFrostBackdrop(frost: VideoFrost): VideoFrostBackdrop =
    remember(frost) { VideoFrostBackdrop(frost) }

private val frontClipPath = ThreadLocal.withInitial { Path() }

/**
 * Optical Liquid Glass modifier for player controls & panels powered by Kyant0 Backdrop 1.0.6:
 * - GPU vibrancy + blur (API 31+) + AGSL SDF edge lens refraction & optional chromatic aberration (API 33+)
 * - Directional SDF specular Highlight (API 33+, zero full-ring artificial white border)
 * - Soft InnerShadow thickness + outer elevation Shadow (API 31+)
 * - Luminance-adaptive contrast veil + subtle top-left/bottom optical shading
 * - Touch-point radial specular sheen on press
 */
@androidx.compose.runtime.Composable
internal fun Modifier.playerLiquidGlass(
    backdrop: VideoFrostBackdrop,
    role: PlayerGlassRole,
    shape: Shape,
    pressProgress: () -> Float = { 0f },
    touchOffset: () -> Offset = { Offset.Unspecified },
    layerBlock: (GraphicsLayerScope.() -> Unit)? = null
): Modifier {
    val optics = com.prism.player.ui.components.LocalGlassOptions.current
    if (!optics.enabled) return this.background(Color.Black.copy(alpha = if (role == PlayerGlassRole.FROSTED_PANEL) .8f else .36f), shape)
    return drawBackdrop(
        backdrop = backdrop,
        shape = { shape },
        effects = {
            vibrancy()
            when (role) {
                PlayerGlassRole.CLEAR_ORB -> {
                    blur(optics.controlBlur.coerceIn(6, 16).dp.toPx())
                    lens(
                        refractionHeight = 7.dp.toPx(),
                        refractionAmount = 7.dp.toPx() * optics.lens,
                        depthEffect = true,
                        chromaticAberration = false
                    )
                }
                PlayerGlassRole.CLEAR_CAPSULE -> {
                    blur(optics.controlBlur.coerceIn(6, 16).dp.toPx())
                    lens(
                        refractionHeight = 7.dp.toPx(),
                        refractionAmount = 7.dp.toPx() * optics.lens,
                        depthEffect = true,
                        chromaticAberration = false
                    )
                }
                PlayerGlassRole.FROSTED_PANEL -> {
                    blur(optics.blur.coerceIn(22, 34).dp.toPx())
                    lens(
                        refractionHeight = 16.dp.toPx(),
                        refractionAmount = 14.dp.toPx() * optics.lens,
                        depthEffect = true,
                        chromaticAberration = false
                    )
                }
            }
        },
        highlight = {
            when (role) {
                PlayerGlassRole.CLEAR_ORB -> Highlight(
                    width = 0.65.dp,
                    blurRadius = 0.55.dp,
                    alpha = (0.42f + 0.24f * pressProgress()).coerceAtMost(1f),
                    style = HighlightStyle.Default(
                        color = Color.White.copy(alpha = 0.34f),
                        blendMode = BlendMode.Plus,
                        angle = 45f,
                        falloff = 2.4f
                    )
                )
                PlayerGlassRole.CLEAR_CAPSULE -> Highlight(
                    width = 0.65.dp,
                    blurRadius = 0.55.dp,
                    alpha = 0.42f,
                    style = HighlightStyle.Default(
                        color = Color.White.copy(alpha = 0.32f),
                        blendMode = BlendMode.Plus,
                        angle = 45f,
                        falloff = 2.4f
                    )
                )
                PlayerGlassRole.FROSTED_PANEL -> Highlight(
                    width = 1.05.dp,
                    blurRadius = 0.75.dp,
                    alpha = 0.62f,
                    style = HighlightStyle.Default(
                        color = Color.White.copy(alpha = 0.42f),
                        blendMode = BlendMode.Plus,
                        angle = 45f,
                        falloff = 2.1f
                    )
                )
            }
        },
        innerShadow = {
            when (role) {
                PlayerGlassRole.CLEAR_ORB -> InnerShadow(
                    radius = 8.dp,
                    offset = DpOffset(0.dp, 1.5.dp),
                    color = Color.Black,
                    alpha = (0.18f + 0.08f * pressProgress()).coerceIn(0f, 1f)
                )
                PlayerGlassRole.CLEAR_CAPSULE -> InnerShadow(
                    radius = 8.dp,
                    offset = DpOffset(0.dp, 1.5.dp),
                    color = Color.Black,
                    alpha = 0.17f
                )
                PlayerGlassRole.FROSTED_PANEL -> InnerShadow(
                    radius = 22.dp,
                    offset = DpOffset(0.dp, 3.dp),
                    color = Color.Black,
                    alpha = 0.28f
                )
            }
        },
        shadow = {
            when (role) {
                PlayerGlassRole.CLEAR_ORB -> Shadow(
                    radius = 14.dp,
                    offset = DpOffset(0.dp, 4.dp),
                    color = Color.Black,
                    alpha = 0.26f
                )
                PlayerGlassRole.CLEAR_CAPSULE -> Shadow(
                    radius = 16.dp,
                    offset = DpOffset(0.dp, 5.dp),
                    color = Color.Black,
                    alpha = 0.26f
                )
                PlayerGlassRole.FROSTED_PANEL -> Shadow(
                    radius = 28.dp,
                    offset = DpOffset(0.dp, 12.dp),
                    color = Color.Black,
                    alpha = 0.46f
                )
            }
        },
        layerBlock = layerBlock,
        onDrawSurface = {
            val frame = backdrop.frost.frame
            val (veilColor, veilAlpha, topAmbientAlpha) = when (role) {
                PlayerGlassRole.CLEAR_ORB -> {
                    val alpha = if (frame != null) lerp(0.22f, 0.44f, frame.topLeftLuma) else 0.25f
                    Triple(Color(0xFF0A0E14), alpha, 0.07f)
                }
                PlayerGlassRole.CLEAR_CAPSULE -> {
                    val alpha = if (frame != null) lerp(0.24f, 0.46f, frame.topRightLuma) else 0.26f
                    Triple(Color(0xFF0A0E14), alpha, 0.035f)
                }
                PlayerGlassRole.FROSTED_PANEL -> {
                    // 沉稳烟熏黑曜石玻璃罩层：亮画面下也清晰克制、不刺眼发白，同时保留厚重玻璃折射与高光边
                    val alpha = if (frame != null) lerp(0.56f, 0.72f, frame.panelLuma) else 0.66f
                    Triple(Color(0xFF0A0E16), alpha, 0.07f)
                }
            }
            drawRect(veilColor.copy(alpha = veilAlpha))
            if (role == PlayerGlassRole.FROSTED_PANEL) {
                // 克制的左上柔光漫射，保留玻璃厚重质感而不过度泛白
                drawRect(
                    brush = Brush.radialGradient(
                        0.00f to Color(0x12DCE8F8),
                        0.42f to Color(0x06B8CCE6),
                        1.00f to Color.Transparent,
                        center = Offset(size.width * 0.20f, size.height * 0.10f),
                        radius = maxOf(size.width, size.height) * 0.92f
                    )
                )
            }
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = topAmbientAlpha),
                        Color.Transparent,
                        Color.Black.copy(alpha = if (role == PlayerGlassRole.FROSTED_PANEL) 0.04f else 0.07f)
                    ),
                    start = Offset.Zero,
                    end = Offset(size.width, size.height)
                )
            )
        },
        onDrawFront = {
            val p = pressProgress().coerceIn(0f, 1f)
            if (p > 0.005f) {
                val touch = touchOffset()
                val center = if (touch != Offset.Unspecified) touch else Offset(size.width * 0.5f, size.height * 0.5f)
                val outline = shape.createOutline(size, layoutDirection, this)
                val clipPath = frontClipPath.get() ?: Path()
                clipPath.reset()
                clipPath.addOutline(outline)
                clipPath(clipPath) {
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.20f * p),
                                Color.Transparent
                            ),
                            center = center,
                            radius = size.maxDimension * 0.78f
                        ),
                        blendMode = BlendMode.Plus
                    )
                }
            }
        }
    )
}
