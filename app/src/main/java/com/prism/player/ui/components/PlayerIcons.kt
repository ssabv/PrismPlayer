package com.prism.player.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.hypot

/**
 * 棱镜播放页统一重绘图标集：
 * 采用一致的圆润线性几何语言（1.8dp 圆头圆角描边 + 圆角实心播控三角），
 * 覆盖画面放大、弹幕（含流动/开关动效）、字幕、音轨、片头片尾、播放内核、
 * 选集、倍速、资源源、锁屏、画中画与播放控制。
 */
enum class PlayerGlyph {
    SKIP,
    DANMAKU,
    ENGINE,
    ASPECT,
    MORE,
    RESOURCES,
    SPEED,
    EPISODES,
    AUDIO,
    SUBTITLE,
    LOCK_OPEN,
    LOCK_CLOSED,
    PIP,
    PREV,
    NEXT,
    PLAY,
    PAUSE
}

/** 绘制三个顶点均带平滑圆角的实心三角形，与圆润暂停键视觉统一 */
private fun roundedTrianglePath(p1: Offset, p2: Offset, p3: Offset, radius: Float): Path {
    fun moveToward(from: Offset, to: Offset, dist: Float): Offset {
        val dx = to.x - from.x
        val dy = to.y - from.y
        val len = hypot(dx, dy).coerceAtLeast(0.001f)
        val t = (dist / len).coerceIn(0f, 0.45f)
        return Offset(from.x + dx * t, from.y + dy * t)
    }
    val a1 = moveToward(p1, p3, radius)
    val a2 = moveToward(p1, p2, radius)
    val b1 = moveToward(p2, p1, radius)
    val b2 = moveToward(p2, p3, radius)
    val c1 = moveToward(p3, p2, radius)
    val c2 = moveToward(p3, p1, radius)
    return Path().apply {
        moveTo(a2.x, a2.y)
        lineTo(b1.x, b1.y)
        quadraticTo(p2.x, p2.y, b2.x, b2.y)
        lineTo(c1.x, c1.y)
        quadraticTo(p3.x, p3.y, c2.x, c2.y)
        lineTo(a1.x, a1.y)
        quadraticTo(p1.x, p1.y, a2.x, a2.y)
        close()
    }
}

@Composable
fun PrismPlayerIcon(
    glyph: PlayerGlyph,
    tint: Color = Color.White,
    size: Dp = 22.dp,
    active: Boolean = false,
    modifier: Modifier = Modifier
) {
    when (glyph) {
        PlayerGlyph.DANMAKU -> AnimatedDanmakuGlyph(tint = tint, size = size, enabled = active, modifier = modifier)
        else -> StaticPlayerGlyph(glyph = glyph, tint = tint, size = size, modifier = modifier)
    }
}

@Composable
private fun AnimatedDanmakuGlyph(
    tint: Color,
    size: Dp,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    val slashProgress by animateFloatAsState(
        targetValue = if (enabled) 0f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
        label = "danmakuSlash"
    )
    val contentAlpha by animateFloatAsState(
        targetValue = if (enabled) 1f else 0.56f,
        animationSpec = tween(220, easing = FastOutSlowInEasing),
        label = "danmakuAlpha"
    )
    val infinite = rememberInfiniteTransition(label = "danmakuFlow")
    val flowPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "danmakuPhase"
    )

    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sw = w * 0.082f
        val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val c = tint.copy(alpha = tint.alpha * contentAlpha)

        val left = w * 0.11f
        val top = h * 0.18f
        val rectW = w * 0.78f
        val rectH = h * 0.64f
        drawRoundRect(
            color = c,
            topLeft = Offset(left, top),
            size = Size(rectW, rectH),
            cornerRadius = CornerRadius(w * 0.16f, w * 0.16f),
            style = stroke
        )

        val innerLeft = left + sw * 1.15f
        val innerRight = left + rectW - sw * 1.15f
        val innerW = (innerRight - innerLeft).coerceAtLeast(1f)
        clipRect(innerLeft, top + sw * 0.6f, innerRight, top + rectH - sw * 0.6f) {
            val shift = if (enabled) -flowPhase * innerW else 0f
            val y1 = top + rectH * 0.36f
            val y2 = top + rectH * 0.65f
            val barSw = sw * 0.92f
            fun drawBar(startFrac: Float, lenFrac: Float, y: Float) {
                val baseX = innerLeft + startFrac * innerW + shift
                val len = lenFrac * innerW
                for (offset in listOf(0f, innerW)) {
                    val x0 = baseX + offset
                    drawLine(c, Offset(x0, y), Offset(x0 + len, y), strokeWidth = barSw, cap = StrokeCap.Round)
                }
            }
            drawBar(0.08f, 0.36f, y1)
            drawBar(0.60f, 0.24f, y1)
            drawBar(0.24f, 0.44f, y2)
        }

        if (slashProgress > 0.01f) {
            val sx = w * 0.18f
            val sy = h * 0.16f
            val ex = sx + (w * 0.64f) * slashProgress
            val ey = sy + (h * 0.68f) * slashProgress
            drawLine(
                color = tint,
                start = Offset(sx, sy),
                end = Offset(ex, ey),
                strokeWidth = sw * 1.08f,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
private fun StaticPlayerGlyph(
    glyph: PlayerGlyph,
    tint: Color,
    size: Dp,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sw = w * 0.082f
        val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)

        when (glyph) {
            PlayerGlyph.ASPECT -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.11f, h * 0.18f),
                    size = Size(w * 0.78f, h * 0.64f),
                    cornerRadius = CornerRadius(w * 0.16f, w * 0.16f),
                    style = stroke
                )
                val tr = Path().apply {
                    moveTo(w * 0.56f, h * 0.34f)
                    lineTo(w * 0.73f, h * 0.34f)
                    lineTo(w * 0.73f, h * 0.50f)
                }
                drawPath(tr, tint, style = stroke)
                val bl = Path().apply {
                    moveTo(w * 0.44f, h * 0.66f)
                    lineTo(w * 0.27f, h * 0.66f)
                    lineTo(w * 0.27f, h * 0.50f)
                }
                drawPath(bl, tint, style = stroke)
            }

            PlayerGlyph.SUBTITLE -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.11f, h * 0.18f),
                    size = Size(w * 0.78f, h * 0.64f),
                    cornerRadius = CornerRadius(w * 0.16f, w * 0.16f),
                    style = stroke
                )
                drawLine(tint, Offset(w * 0.26f, h * 0.53f), Offset(w * 0.54f, h * 0.53f), sw * 0.95f, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.64f, h * 0.53f), Offset(w * 0.74f, h * 0.53f), sw * 0.95f, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.26f, h * 0.67f), Offset(w * 0.38f, h * 0.67f), sw * 0.95f, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.48f, h * 0.67f), Offset(w * 0.74f, h * 0.67f), sw * 0.95f, StrokeCap.Round)
            }

            PlayerGlyph.AUDIO -> {
                val spk = Path().apply {
                    moveTo(w * 0.16f, h * 0.40f)
                    lineTo(w * 0.32f, h * 0.40f)
                    lineTo(w * 0.50f, h * 0.24f)
                    lineTo(w * 0.50f, h * 0.76f)
                    lineTo(w * 0.32f, h * 0.60f)
                    lineTo(w * 0.16f, h * 0.60f)
                    close()
                }
                drawPath(spk, tint, style = stroke)
                drawArc(
                    color = tint,
                    startAngle = -42f,
                    sweepAngle = 84f,
                    useCenter = false,
                    topLeft = Offset(w * 0.48f, h * 0.34f),
                    size = Size(w * 0.22f, h * 0.32f),
                    style = stroke
                )
                drawArc(
                    color = tint,
                    startAngle = -48f,
                    sweepAngle = 96f,
                    useCenter = false,
                    topLeft = Offset(w * 0.50f, h * 0.22f),
                    size = Size(w * 0.36f, h * 0.56f),
                    style = stroke
                )
            }

            PlayerGlyph.SKIP -> {
                val leftTri = roundedTrianglePath(
                    Offset(w * 0.16f, h * 0.27f),
                    Offset(w * 0.47f, h * 0.50f),
                    Offset(w * 0.16f, h * 0.73f),
                    radius = w * 0.06f
                )
                val rightTri = roundedTrianglePath(
                    Offset(w * 0.50f, h * 0.27f),
                    Offset(w * 0.81f, h * 0.50f),
                    Offset(w * 0.50f, h * 0.73f),
                    radius = w * 0.06f
                )
                drawPath(leftTri, tint, style = stroke)
                drawPath(rightTri, tint, style = stroke)
            }

            PlayerGlyph.ENGINE -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.25f, h * 0.25f),
                    size = Size(w * 0.50f, h * 0.50f),
                    cornerRadius = CornerRadius(w * 0.11f, w * 0.11f),
                    style = stroke
                )
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.39f, h * 0.39f),
                    size = Size(w * 0.22f, h * 0.22f),
                    cornerRadius = CornerRadius(w * 0.05f, w * 0.05f),
                    style = stroke
                )
                for (p in listOf(0.39f, 0.61f)) {
                    drawLine(tint, Offset(w * p, h * 0.12f), Offset(w * p, h * 0.23f), sw * 0.9f, StrokeCap.Round)
                    drawLine(tint, Offset(w * p, h * 0.77f), Offset(w * p, h * 0.88f), sw * 0.9f, StrokeCap.Round)
                    drawLine(tint, Offset(w * 0.12f, h * p), Offset(w * 0.23f, h * p), sw * 0.9f, StrokeCap.Round)
                    drawLine(tint, Offset(w * 0.77f, h * p), Offset(w * 0.88f, h * p), sw * 0.9f, StrokeCap.Round)
                }
            }

            PlayerGlyph.MORE -> {
                val r = w * 0.072f
                drawCircle(tint, radius = r, center = Offset(w * 0.24f, h * 0.50f))
                drawCircle(tint, radius = r, center = Offset(w * 0.50f, h * 0.50f))
                drawCircle(tint, radius = r, center = Offset(w * 0.76f, h * 0.50f))
            }

            PlayerGlyph.RESOURCES -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.15f, h * 0.18f),
                    size = Size(w * 0.70f, h * 0.26f),
                    cornerRadius = CornerRadius(w * 0.09f, w * 0.09f),
                    style = stroke
                )
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.15f, h * 0.56f),
                    size = Size(w * 0.70f, h * 0.26f),
                    cornerRadius = CornerRadius(w * 0.09f, w * 0.09f),
                    style = stroke
                )
                drawCircle(tint, radius = w * 0.042f, center = Offset(w * 0.29f, h * 0.31f))
                drawCircle(tint, radius = w * 0.042f, center = Offset(w * 0.29f, h * 0.69f))
            }

            PlayerGlyph.SPEED -> {
                drawArc(
                    color = tint,
                    startAngle = 150f,
                    sweepAngle = 240f,
                    useCenter = false,
                    topLeft = Offset(w * 0.14f, h * 0.18f),
                    size = Size(w * 0.72f, h * 0.72f),
                    style = stroke
                )
                drawLine(tint, Offset(w * 0.50f, h * 0.58f), Offset(w * 0.69f, h * 0.39f), sw, StrokeCap.Round)
                drawCircle(tint, radius = w * 0.055f, center = Offset(w * 0.50f, h * 0.58f))
            }

            PlayerGlyph.EPISODES -> {
                drawLine(tint, Offset(w * 0.16f, h * 0.28f), Offset(w * 0.80f, h * 0.28f), sw, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.16f, h * 0.50f), Offset(w * 0.80f, h * 0.50f), sw, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.16f, h * 0.72f), Offset(w * 0.52f, h * 0.72f), sw, StrokeCap.Round)
                val play = roundedTrianglePath(
                    Offset(w * 0.66f, h * 0.63f),
                    Offset(w * 0.84f, h * 0.73f),
                    Offset(w * 0.66f, h * 0.83f),
                    radius = w * 0.04f
                )
                drawPath(play, tint)
            }

            PlayerGlyph.LOCK_OPEN, PlayerGlyph.LOCK_CLOSED -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.22f, h * 0.46f),
                    size = Size(w * 0.56f, h * 0.40f),
                    cornerRadius = CornerRadius(w * 0.11f, w * 0.11f),
                    style = stroke
                )
                if (glyph == PlayerGlyph.LOCK_CLOSED) {
                    drawArc(
                        color = tint,
                        startAngle = 180f,
                        sweepAngle = 180f,
                        useCenter = false,
                        topLeft = Offset(w * 0.31f, h * 0.16f),
                        size = Size(w * 0.38f, h * 0.38f),
                        style = stroke
                    )
                    drawLine(tint, Offset(w * 0.31f, h * 0.35f), Offset(w * 0.31f, h * 0.46f), sw, StrokeCap.Round)
                    drawLine(tint, Offset(w * 0.69f, h * 0.35f), Offset(w * 0.69f, h * 0.46f), sw, StrokeCap.Round)
                } else {
                    drawArc(
                        color = tint,
                        startAngle = 180f,
                        sweepAngle = 155f,
                        useCenter = false,
                        topLeft = Offset(w * 0.31f, h * 0.16f),
                        size = Size(w * 0.38f, h * 0.38f),
                        style = stroke
                    )
                    drawLine(tint, Offset(w * 0.31f, h * 0.35f), Offset(w * 0.31f, h * 0.46f), sw, StrokeCap.Round)
                }
                drawCircle(tint, radius = w * 0.048f, center = Offset(w * 0.50f, h * 0.66f))
            }

            PlayerGlyph.PIP -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.12f, h * 0.18f),
                    size = Size(w * 0.76f, h * 0.64f),
                    cornerRadius = CornerRadius(w * 0.14f, w * 0.14f),
                    style = stroke
                )
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.48f, h * 0.46f),
                    size = Size(w * 0.30f, h * 0.24f),
                    cornerRadius = CornerRadius(w * 0.06f, w * 0.06f)
                )
            }

            PlayerGlyph.PREV -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.13f, h * 0.19f),
                    size = Size(w * 0.145f, h * 0.62f),
                    cornerRadius = CornerRadius(w * 0.072f, w * 0.072f)
                )
                val tri = roundedTrianglePath(
                    Offset(w * 0.85f, h * 0.16f),
                    Offset(w * 0.30f, h * 0.50f),
                    Offset(w * 0.85f, h * 0.84f),
                    radius = w * 0.145f
                )
                drawPath(tri, tint)
            }

            PlayerGlyph.NEXT -> {
                val tri = roundedTrianglePath(
                    Offset(w * 0.15f, h * 0.16f),
                    Offset(w * 0.70f, h * 0.50f),
                    Offset(w * 0.15f, h * 0.84f),
                    radius = w * 0.145f
                )
                drawPath(tri, tint)
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.725f, h * 0.19f),
                    size = Size(w * 0.145f, h * 0.62f),
                    cornerRadius = CornerRadius(w * 0.072f, w * 0.072f)
                )
            }

            PlayerGlyph.PLAY -> {
                val tri = roundedTrianglePath(
                    Offset(w * 0.205f, h * 0.12f),
                    Offset(w * 0.91f, h * 0.50f),
                    Offset(w * 0.205f, h * 0.88f),
                    radius = w * 0.17f
                )
                drawPath(tri, tint)
            }

            PlayerGlyph.PAUSE -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.215f, h * 0.165f),
                    size = Size(w * 0.22f, h * 0.67f),
                    cornerRadius = CornerRadius(w * 0.095f, w * 0.095f)
                )
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.565f, h * 0.165f),
                    size = Size(w * 0.22f, h * 0.67f),
                    cornerRadius = CornerRadius(w * 0.095f, w * 0.095f)
                )
            }

            PlayerGlyph.DANMAKU -> Unit
        }
    }
}
