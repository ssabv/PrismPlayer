package com.prism.player.ui.screens

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.prism.player.core.danmaku.DanmakuItem
import com.prism.player.core.metadata.MediaSegment

@Composable
internal fun PrismSeekBar(
    comments: List<DanmakuItem>,
    segments: List<MediaSegment> = emptyList(),
    valueMs: Long,
    durationMs: Long,
    bufferedMs: Long = 0L,
    diskCachedMs: Long = 0L,
    diskCachedRanges: List<Pair<Float, Float>> = emptyList(),
    diskCacheActive: Boolean = false,
    isDragging: Boolean = false,
    onSeekPreview: (Long) -> Unit,
    onSeekFinish: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val safeDur = durationMs.coerceAtLeast(1L)
    val densityBins by androidx.compose.runtime.produceState<FloatArray?>(null, comments, durationMs) {
        value = null
        if (durationMs > 0 && comments.isNotEmpty()) {
            value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                val bins = FloatArray(144)
                comments.forEach { c ->
                    if (c.timeMs in 0L..durationMs) bins[(c.timeMs.toDouble() / safeDur * bins.size).toInt().coerceAtMost(bins.lastIndex)]++
                }
                val peak = bins.maxOrNull()?.coerceAtLeast(1f) ?: 1f
                for (i in bins.indices) bins[i] = kotlin.math.sqrt(bins[i] / peak)
                bins
            }
        }
    }
    val (playedFrac, bufFrac, diskFrac) = com.prism.player.core.player.SeekBarBufferLogic.computeBarFractions(
        positionMs = valueMs,
        durationMs = durationMs,
        ramBufferedMs = bufferedMs,
        diskCachedMs = diskCachedMs,
        diskCacheActive = diskCacheActive
    )
    val trackHeight by animateDpAsState(
        targetValue = if (isDragging) 8.dp else 5.5.dp,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 460f),
        label = "seekTrackH"
    )
    val thumbDiameter by animateDpAsState(
        targetValue = if (isDragging) 14.dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 480f),
        label = "seekThumbD"
    )
    val haloDiameter by animateDpAsState(
        targetValue = if (isDragging) 26.dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 420f),
        label = "seekHaloD"
    )
    val haptic = LocalHapticFeedback.current
    val currentOnPreview by rememberUpdatedState(onSeekPreview)
    val currentOnFinish by rememberUpdatedState(onSeekFinish)
    val currentDur by rememberUpdatedState(safeDur)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(28.dp)
            .pointerInput(durationMs) {
                if (durationMs <= 0) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = true)
                    down.consume()
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    val w = size.width.toFloat().coerceAtLeast(1f)
                    fun xToMs(x: Float): Long = ((x / w).coerceIn(0f, 1f) * currentDur).toLong()
                    var prevX = down.position.x
                    val dragStartMs = android.os.SystemClock.uptimeMillis()
                    var prevEventMs = dragStartMs
                    var cumulativeDragPx = 0f
                    var accumMs = xToMs(prevX).toDouble()
                    var lastMs = accumMs.toLong()
                    currentOnPreview(lastMs)
                    while (true) {
                        val event = awaitPointerEvent()
                        val ch = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!ch.pressed) {
                            ch.consume()
                            break
                        }
                        val nowMs = android.os.SystemClock.uptimeMillis()
                        val dx = ch.position.x - prevX
                        val dtMs = (nowMs - prevEventMs).coerceAtLeast(1L)
                        prevX = ch.position.x
                        prevEventMs = nowMs
                        cumulativeDragPx += dx
                        val deltaMs = com.prism.player.core.player.SeekScrubbingLogic.computeSeekBarDeltaMs(
                            dragPx = dx,
                            dtMs = dtMs,
                            cumulativeDragPx = cumulativeDragPx,
                            dragElapsedMs = (nowMs - dragStartMs).coerceAtLeast(0L),
                            trackWidthPx = w,
                            durationMs = currentDur
                        )
                        accumMs = (accumMs + deltaMs).coerceIn(0.0, currentDur.toDouble())
                        lastMs = accumMs.toLong()
                        ch.consume()
                        currentOnPreview(lastMs)
                    }
                    currentOnFinish(lastMs)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxWidth().height(34.dp)) {
            val th = trackHeight.toPx()
            val cy = size.height * 0.5f
            val r = th / 2f
            val trackW = size.width
            val corner = CornerRadius(r, r)

            densityBins?.let { bins ->
                val dx = trackW / bins.lastIndex
                val baseline = cy - r - 0.5.dp.toPx()
                val peak = 7.dp.toPx()
                val path = androidx.compose.ui.graphics.Path()
                bins.forEachIndexed { i, level ->
                    val y = baseline - level * peak
                    if (i == 0) path.moveTo(0f, y) else path.lineTo(dx * i, y)
                }
                drawPath(path, Color.White.copy(alpha = .78f), style = androidx.compose.ui.graphics.drawscope.Stroke(
                    width = 1.25.dp.toPx(), join = androidx.compose.ui.graphics.StrokeJoin.Round))
            }


            // 2. 轻微暗底（保证亮画面下也有清晰对比度）
            drawRoundRect(
                color = Color.Black.copy(alpha = 0.24f),
                topLeft = Offset(0f, cy - r),
                size = Size(trackW, th),
                cornerRadius = corner
            )

            // 2.5 磁盘预读缓存段（亮翠绿，保留历史拖动后的有效缓存区间 + 当前位置连续预读）
            if (diskCacheActive) {
                diskCachedRanges.forEach { (sf, ef) ->
                    val sx = sf.coerceIn(bufFrac, 1f) * trackW
                    val ex = (ef.coerceIn(0f, 1f)) * trackW
                    if (ex > sx) {
                        drawRoundRect(
                            color = Color(0xFF22C55E).copy(alpha = 0.72f),
                            topLeft = Offset(sx, cy - r),
                            size = Size(ex - sx, th),
                            cornerRadius = corner
                        )
                        drawLine(
                            color = Color(0xFF4ADE80).copy(alpha = 0.90f),
                            start = Offset(sx, cy - r),
                            end = Offset(ex, cy - r),
                            strokeWidth = 1.2.dp.toPx()
                        )
                    }
                }
                if (diskFrac > bufFrac) {
                    val activeStart = (trackW * bufFrac).coerceIn(0f, trackW)
                    val activeEnd = (trackW * diskFrac).coerceIn(activeStart, trackW)
                    if (activeEnd > activeStart) {
                        drawRoundRect(
                            color = Color(0xFF22C55E).copy(alpha = 0.86f),
                            topLeft = Offset(activeStart, cy - r),
                            size = Size(activeEnd - activeStart, th),
                            cornerRadius = corner
                        )
                        drawLine(
                            color = Color(0xFF4ADE80),
                            start = Offset(activeStart, cy - r),
                            end = Offset(activeEnd, cy - r),
                            strokeWidth = 1.3.dp.toPx()
                        )
                    }
                }
            }

            // 3. 内存缓冲进度（清爽浅灰白，覆盖底层绿色前半段，确保内存与磁盘预读清晰分层）
            if (bufFrac > 0f) {
                drawRoundRect(
                    color = Color(0xFFD1D5DB).copy(alpha = 0.72f),
                    topLeft = Offset(0f, cy - r),
                    size = Size((trackW * bufFrac).coerceAtLeast(th), th),
                    cornerRadius = corner
                )
            }

            // 4. 片头/片尾片段标注色带
            if (durationMs > 0) segments.forEach { seg ->
                val sx = ((seg.startMs.toFloat() / safeDur).coerceIn(0f, 1f)) * trackW
                val ex = ((seg.endMs.toFloat() / safeDur).coerceIn(0f, 1f)) * trackW
                val sw = (ex - sx).coerceAtLeast(3.dp.toPx())
                if (sx < trackW) {
                    val segColor = Color.White.copy(alpha = .32f)
                    drawRoundRect(
                        color = segColor,
                        topLeft = Offset(sx, cy - r),
                        size = Size(sw.coerceAtMost(trackW - sx), th),
                        cornerRadius = corner
                    )
                }
            }

            // 5. 已播放进度（纯白实心）
            val thumbX = (trackW * playedFrac).coerceIn(0f, trackW)
            if (thumbX > 0f) {
                drawRoundRect(
                    color = Color.White,
                    topLeft = Offset(0f, cy - r),
                    size = Size(thumbX.coerceAtLeast(th), th),
                    cornerRadius = corner
                )
            }

            // 6. 外层白色细线胶囊框（全暗或全亮画面下未播段都清晰可见）
            drawRoundRect(
                color = Color.White.copy(alpha = 0.78f),
                topLeft = Offset(0f, cy - r),
                size = Size(trackW, th),
                cornerRadius = corner,
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx())
            )

            // 6. 液态玻璃水滴圆点（仅拖拽时出现；严格保护 radius > 0 防止 RadialGradient 闪退）
            val thumbR = thumbDiameter.toPx() / 2f
            val haloR = haloDiameter.toPx() / 2f
            val clampedX = thumbX.coerceIn(thumbR, (trackW - thumbR).coerceAtLeast(thumbR))
            if (haloR > 0.5f) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.32f),
                            Color.Transparent
                        ),
                        center = Offset(clampedX, cy),
                        radius = haloR
                    ),
                    radius = haloR,
                    center = Offset(clampedX, cy)
                )
            }
            if (thumbR > 0.5f) {
                drawCircle(
                    color = Color.White,
                    radius = thumbR,
                    center = Offset(clampedX, cy)
                )
            }
        }
    }
}
