package com.prism.player.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val RatingTextStyle = TextStyle(
    platformStyle = PlatformTextStyle(includeFontPadding = false),
    lineHeightStyle = LineHeightStyle(
        alignment = LineHeightStyle.Alignment.Center,
        trim = LineHeightStyle.Trim.Both
    )
)

/**
 * 100% 原创纯矢量评分图标（Compose Canvas / 微型色块），零第三方 PNG 或商标位图，任意 DPI 锐利清晰。
 */
@Composable
internal fun OriginalRatingBrandIcon(kind: String, numericValue: Double, compact: Boolean = false) {
    val h = if (compact) 13.5.dp else 15.dp
    when (kind) {
        "douban" -> {
            Box(
                modifier = Modifier
                    .size(h)
                    .clip(RoundedCornerShape(3.5.dp))
                    .background(
                        Brush.verticalGradient(listOf(Color(0xFF14CC3E), Color(0xFF00991E)))
                    )
                    .semantics { contentDescription = "豆瓣评分" },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 2.dp, vertical = 1.dp)
                        .height(1.8.dp)
                        .clip(RoundedCornerShape(1.dp))
                        .background(Color.White.copy(alpha = 0.22f))
                )
                Text(
                    text = "豆",
                    color = Color.White,
                    fontSize = if (compact) 8.5.sp else 9.5.sp,
                    lineHeight = if (compact) 9.sp else 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    style = RatingTextStyle
                )
            }
        }

        "tmdb" -> {
            Box(
                modifier = Modifier
                    .height(h)
                    .clip(RoundedCornerShape(3.5.dp))
                    .background(Color(0xFF0B243B))
                    .padding(horizontal = 3.5.dp)
                    .semantics { contentDescription = "TMDB 评分" },
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(0.9.dp, Alignment.CenterVertically)
                ) {
                    Text(
                        text = "TMDB",
                        color = Color(0xFFE0F2FE),
                        fontSize = if (compact) 6.6.sp else 7.2.sp,
                        lineHeight = if (compact) 7.sp else 7.6.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.2.sp,
                        maxLines = 1,
                        style = RatingTextStyle
                    )
                    Box(
                        modifier = Modifier
                            .width(if (compact) 18.dp else 20.dp)
                            .height(1.5.dp)
                            .clip(RoundedCornerShape(1.dp))
                            .background(
                                Brush.horizontalGradient(listOf(Color(0xFF5EEAD4), Color(0xFF06B6D4)))
                            )
                    )
                }
            }
        }

        "imdb" -> {
            Box(
                modifier = Modifier
                    .height(h)
                    .clip(RoundedCornerShape(3.5.dp))
                    .background(
                        Brush.verticalGradient(listOf(Color(0xFFFDE047), Color(0xFFF59E0B)))
                    )
                    .padding(horizontal = 4.dp)
                    .semantics { contentDescription = "IMDb 评分" },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .padding(top = 0.8.dp)
                        .height(1.8.dp)
                        .clip(RoundedCornerShape(1.dp))
                        .background(Color.White.copy(alpha = 0.34f))
                )
                Text(
                    text = "IMDb",
                    color = Color(0xFF111827),
                    fontSize = if (compact) 7.6.sp else 8.4.sp,
                    lineHeight = if (compact) 8.2.sp else 9.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-0.25).sp,
                    maxLines = 1,
                    style = RatingTextStyle
                )
            }
        }

        "tomatoes" -> {
            if (numericValue >= 60.0) {
                // 影评好评：圆润红番茄 + 左侧弧形高光 + 三瓣绿蒂
                Canvas(
                    modifier = Modifier
                        .size(h)
                        .semantics { contentDescription = "烂番茄影评人" }
                ) {
                    val s = size.minDimension / 24f
                    drawOval(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFFFF6B4A), Color(0xFFF43F2E), Color(0xFFDC2626)),
                            center = Offset(9f * s, 10.5f * s),
                            radius = 13f * s
                        ),
                        topLeft = Offset(2.6f * s, 6.1f * s),
                        size = Size(18.8f * s, 16.2f * s)
                    )
                    val shine = Path().apply {
                        moveTo(6.4f * s, 12.2f * s)
                        quadraticTo(7.3f * s, 9.5f * s, 10.7f * s, 8.7f * s)
                    }
                    drawPath(
                        path = shine,
                        color = Color.White.copy(alpha = 0.52f),
                        style = Stroke(width = 1.6f * s, cap = StrokeCap.Round)
                    )
                    val calyx = Path().apply {
                        moveTo(12f * s, 6.8f * s)
                        quadraticTo(11.6f * s, 4.4f * s, 13.6f * s, 2.5f * s)
                        quadraticTo(13.4f * s, 4.7f * s, 14.9f * s, 6.5f * s)
                        quadraticTo(17.1f * s, 5.5f * s, 19.6f * s, 6.9f * s)
                        quadraticTo(17.3f * s, 7.3f * s, 15.2f * s, 9.0f * s)
                        quadraticTo(13.4f * s, 7.8f * s, 12f * s, 8.3f * s)
                        quadraticTo(10.6f * s, 7.8f * s, 8.8f * s, 9.0f * s)
                        quadraticTo(6.7f * s, 7.3f * s, 4.4f * s, 6.9f * s)
                        quadraticTo(6.9f * s, 5.5f * s, 9.1f * s, 6.5f * s)
                        quadraticTo(10.4f * s, 5.1f * s, 12f * s, 6.8f * s)
                        close()
                    }
                    drawPath(
                        path = calyx,
                        brush = Brush.linearGradient(
                            colors = listOf(Color(0xFF22C55E), Color(0xFF15803D)),
                            start = Offset(4f * s, 2f * s),
                            end = Offset(20f * s, 9f * s)
                        )
                    )
                }
            } else {
                // 影评低分：五瓣翠绿飞溅印记
                Canvas(
                    modifier = Modifier
                        .size(h)
                        .semantics { contentDescription = "烂番茄影评人" }
                ) {
                    val s = size.minDimension / 24f
                    val cx = 12f * s
                    val cy = 12f * s
                    val lobes = 5
                    val samples = 60
                    val splat = Path()
                    for (i in 0 until samples) {
                        val theta = (i.toDouble() / samples) * 2.0 * PI - PI / 2.0
                        val wave = cos(theta * lobes)
                        val r = (6.9 + 3.4 * wave) * s
                        val px = cx + (r * cos(theta)).toFloat()
                        val py = cy + (r * sin(theta)).toFloat()
                        if (i == 0) splat.moveTo(px, py) else splat.lineTo(px, py)
                    }
                    splat.close()
                    drawPath(
                        path = splat,
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFF4ADE80), Color(0xFF22C55E), Color(0xFF15803D)),
                            center = Offset(9.5f * s, 8.8f * s),
                            radius = 12.5f * s
                        )
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.34f),
                        radius = 1.4f * s,
                        center = Offset(9.2f * s, 9.6f * s)
                    )
                }
            }
        }

        "popcorn" -> {
            if (numericValue >= 60.0) {
                // 观众好评：金黄爆米花 + 红白条纹正桶
                Canvas(
                    modifier = Modifier
                        .size(h)
                        .semantics { contentDescription = "烂番茄观众" }
                ) {
                    val s = size.minDimension / 24f
                    val popBrush = Brush.verticalGradient(
                        colors = listOf(Color(0xFFFDE047), Color(0xFFF59E0B)),
                        startY = 2f * s,
                        endY = 12f * s
                    )
                    drawCircle(popBrush, radius = 3.0f * s, center = Offset(7.4f * s, 8.4f * s))
                    drawCircle(popBrush, radius = 3.4f * s, center = Offset(11.2f * s, 5.8f * s))
                    drawCircle(popBrush, radius = 3.0f * s, center = Offset(15.4f * s, 7.2f * s))
                    drawCircle(Color(0xFFFBBF24), radius = 2.2f * s, center = Offset(17.0f * s, 9.2f * s))
                    drawCircle(Color.White.copy(alpha = 0.52f), radius = 1.0f * s, center = Offset(10.2f * s, 6.2f * s))

                    val cup = Path().apply {
                        moveTo(4.8f * s, 9.6f * s)
                        lineTo(19.2f * s, 9.6f * s)
                        lineTo(17.3f * s, 21.8f * s)
                        lineTo(6.7f * s, 21.8f * s)
                        close()
                    }
                    drawPath(cup, color = Color(0xFFFFF7ED))
                    drawLine(Color(0xFFEF4444), Offset(7.8f * s, 9.8f * s), Offset(8.8f * s, 21.5f * s), strokeWidth = 2.1f * s)
                    drawLine(Color(0xFFEF4444), Offset(12.0f * s, 9.8f * s), Offset(12.0f * s, 21.5f * s), strokeWidth = 2.1f * s)
                    drawLine(Color(0xFFEF4444), Offset(16.2f * s, 9.8f * s), Offset(15.2f * s, 21.5f * s), strokeWidth = 2.1f * s)
                    drawPath(cup, color = Color(0xFFEF4444), style = Stroke(width = 1.3f * s, join = StrokeJoin.Round))
                    drawLine(
                        color = Color(0xFFDC2626),
                        start = Offset(4.4f * s, 9.6f * s),
                        end = Offset(19.6f * s, 9.6f * s),
                        strokeWidth = 1.8f * s,
                        cap = StrokeCap.Round
                    )
                }
            } else {
                // 观众低分：倾倒翠绿条纹桶 + 散落爆米花
                Canvas(
                    modifier = Modifier
                        .size(h)
                        .semantics { contentDescription = "烂番茄观众" }
                ) {
                    val s = size.minDimension / 24f
                    rotate(degrees = -76f, pivot = Offset(11f * s, 11f * s)) {
                        val cup = Path().apply {
                            moveTo(5.0f * s, 7.0f * s)
                            lineTo(16.6f * s, 7.0f * s)
                            lineTo(15.0f * s, 17.6f * s)
                            lineTo(6.6f * s, 17.6f * s)
                            close()
                        }
                        drawPath(cup, color = Color(0xFFECFDF5))
                        drawLine(Color(0xFF16A34A), Offset(8.5f * s, 7.2f * s), Offset(9.3f * s, 17.4f * s), strokeWidth = 2.0f * s)
                        drawLine(Color(0xFF16A34A), Offset(12.8f * s, 7.2f * s), Offset(12.0f * s, 17.4f * s), strokeWidth = 2.0f * s)
                        drawPath(cup, color = Color(0xFF16A34A), style = Stroke(width = 1.3f * s, join = StrokeJoin.Round))
                        drawLine(
                            color = Color(0xFF15803D),
                            start = Offset(4.6f * s, 7.0f * s),
                            end = Offset(17.0f * s, 7.0f * s),
                            strokeWidth = 1.8f * s,
                            cap = StrokeCap.Round
                        )
                    }
                    drawCircle(Color(0xFFFDE047), radius = 2.2f * s, center = Offset(15.8f * s, 18.2f * s))
                    drawCircle(Color(0xFFF59E0B), radius = 2.0f * s, center = Offset(19.0f * s, 19.1f * s))
                    drawCircle(Color(0xFFFBBF24), radius = 1.9f * s, center = Offset(17.6f * s, 15.7f * s))
                    drawCircle(Color(0xFFFDE047), radius = 1.3f * s, center = Offset(20.6f * s, 16.9f * s))
                }
            }
        }

        "trakt" -> {
            Canvas(
                modifier = Modifier
                    .size(h)
                    .semantics { contentDescription = "Trakt 评分" }
            ) {
                val s = size.minDimension / 24f
                drawCircle(
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0xFFF43F5E), Color(0xFFDC2626)),
                        start = Offset.Zero,
                        end = Offset(size.width, size.height)
                    ),
                    radius = 10.8f * s,
                    center = Offset(12f * s, 12f * s)
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.28f),
                    radius = 8.3f * s,
                    center = Offset(12f * s, 12f * s),
                    style = Stroke(width = 1.2f * s)
                )
                val check1 = Path().apply {
                    moveTo(7.6f * s, 12.2f * s)
                    lineTo(10.5f * s, 15.2f * s)
                    lineTo(16.5f * s, 9.0f * s)
                }
                drawPath(
                    path = check1,
                    color = Color.White,
                    style = Stroke(width = 2.1f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                val check2 = Path().apply {
                    moveTo(11.6f * s, 16.0f * s)
                    lineTo(16.6f * s, 10.8f * s)
                }
                drawPath(
                    path = check2,
                    color = Color.White.copy(alpha = 0.72f),
                    style = Stroke(width = 1.5f * s, cap = StrokeCap.Round)
                )
            }
        }

        "mc" -> {
            Canvas(
                modifier = Modifier
                    .size(h)
                    .semantics { contentDescription = "Metacritic 评分" }
            ) {
                val s = size.minDimension / 24f
                drawCircle(
                    color = Color(0xFF0F172A),
                    radius = 10.8f * s,
                    center = Offset(12f * s, 12f * s)
                )
                drawCircle(
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0xFFFACC15), Color(0xFFEAB308)),
                        start = Offset.Zero,
                        end = Offset(size.width, size.height)
                    ),
                    radius = 10.8f * s,
                    center = Offset(12f * s, 12f * s),
                    style = Stroke(width = 2.2f * s)
                )
                val m = Path().apply {
                    moveTo(7.1f * s, 16.2f * s)
                    lineTo(7.1f * s, 8.2f * s)
                    lineTo(12.0f * s, 13.0f * s)
                    lineTo(16.9f * s, 8.2f * s)
                    lineTo(16.9f * s, 16.2f * s)
                }
                drawPath(
                    path = m,
                    color = Color.White,
                    style = Stroke(width = 2.3f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                drawCircle(
                    color = Color(0xFFFACC15),
                    radius = 1.2f * s,
                    center = Offset(12f * s, 17.2f * s)
                )
            }
        }

        "letterboxd" -> {
            Canvas(
                modifier = Modifier
                    .width(h * 1.56f)
                    .height(h)
                    .semantics { contentDescription = "Letterboxd 评分" }
            ) {
                val s = size.height / 24f
                val r = 6.8f * s
                val cy = 12f * s
                val c1 = Path().apply { addOval(Rect(10.2f * s - r, cy - r, 10.2f * s + r, cy + r)) }
                val c2 = Path().apply { addOval(Rect(19.0f * s - r, cy - r, 19.0f * s + r, cy + r)) }
                val c3 = Path().apply { addOval(Rect(27.8f * s - r, cy - r, 27.8f * s + r, cy + r)) }
                drawPath(c1, color = Color(0xFFFB923C))
                drawPath(c2, color = Color(0xFF22C55E))
                drawPath(c3, color = Color(0xFF38BDF8))
                // 显式计算交集填充，在浅色和深色背景上呈现一致光学叠加效果（无需离屏混合）
                val inter12 = Path.combine(PathOperation.Intersect, c1, c2)
                val inter23 = Path.combine(PathOperation.Intersect, c2, c3)
                drawPath(inter12, color = Color(0xFF4B7F47))
                drawPath(inter23, color = Color(0xFF158BA8))
            }
        }

        else -> {
            Canvas(
                modifier = Modifier
                    .size(h)
                    .semantics { contentDescription = "媒体库评分" }
            ) {
                val s = size.minDimension / 24f
                val star = Path().apply {
                    moveTo(12.0f * s, 2.4f * s)
                    lineTo(14.7f * s, 7.9f * s)
                    lineTo(20.8f * s, 8.8f * s)
                    lineTo(16.4f * s, 13.1f * s)
                    lineTo(17.4f * s, 19.2f * s)
                    lineTo(12.0f * s, 16.3f * s)
                    lineTo(6.6f * s, 19.2f * s)
                    lineTo(7.6f * s, 13.1f * s)
                    lineTo(3.2f * s, 8.8f * s)
                    lineTo(9.3f * s, 7.9f * s)
                    close()
                }
                drawPath(
                    path = star,
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFFFDE047), Color(0xFFF59E0B)),
                        startY = 2f * s,
                        endY = 20f * s
                    )
                )
                drawPath(
                    path = star,
                    color = Color(0xFFF59E0B),
                    style = Stroke(width = 1.2f * s, join = StrokeJoin.Round)
                )
            }
        }
    }
}
