package com.prism.player.ui.components

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.os.SystemClock
import android.text.TextPaint
import android.util.TypedValue
import android.view.Choreographer
import android.view.View
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.prism.player.core.danmaku.DanmakuItem
import com.prism.player.core.settings.DanmakuArea
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * v0.13.0：独立硬件加速原生 View 弹幕渲染层（60/120fps 零重组）。
 * - 使用 Choreographer 独立时钟插值（在 Media3 500ms 轮询间隔内依然连续丝滑推进）；
 * - 预过滤 + 预分配固定轨道 + 预测量文字宽度，onDraw() 内零对象分配；
 * - 完整支持：时间偏移 / 滚动&顶部&底部最大行数 / 各类型开关 / 彩色 / 粗体 / 描边 /
 *   阴影 / 行间距 / 合并重复 / 防重叠 / 黑边避让 / 屏蔽词。
 */
@Composable
fun DanmakuOverlay(
    items: List<DanmakuItem>,
    positionMs: () -> Long,
    opacity: Float,
    fontScale: Float,
    speed: Float,
    area: Float,
    timeOffsetSec: Float = 0f,
    maxScrollLines: Int = 8,
    maxTopLines: Int = 4,
    maxBottomLines: Int = 4,
    showScroll: Boolean = true,
    showTop: Boolean = true,
    showBottom: Boolean = true,
    showColor: Boolean = true,
    bold: Boolean = false,
    strokeWidth: Float = 1.5f,
    shadowEnabled: Boolean = true,
    lineSpacingDp: Float = 4f,
    mergeDuplicates: Boolean = true,
    preventOverlap: Boolean = true,
    allowInLetterbox: Boolean = true,
    blockKeywords: String = "",
    isPlaying: Boolean = true,
    playbackSpeed: Float = 1.0f,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return
    AndroidView(
        modifier = modifier.fillMaxSize(),
        factory = { ctx -> PrismDanmakuView(ctx) },
        update = { view ->
            view.updateData(
                items = items,
                positionMs = positionMs(),
                isPlaying = isPlaying,
                playbackSpeed = playbackSpeed,
                opacity = opacity,
                fontScale = fontScale,
                speed = speed,
                area = area,
                timeOffsetSec = timeOffsetSec,
                maxScrollLines = maxScrollLines,
                maxTopLines = maxTopLines,
                maxBottomLines = maxBottomLines,
                showScroll = showScroll,
                showTop = showTop,
                showBottom = showBottom,
                showColor = showColor,
                bold = bold,
                strokeWidth = strokeWidth,
                shadowEnabled = shadowEnabled,
                lineSpacingDp = lineSpacingDp,
                mergeDuplicates = mergeDuplicates,
                preventOverlap = preventOverlap,
                allowInLetterbox = allowInLetterbox,
                blockKeywords = blockKeywords
            )
        }
    )
}

private class PreparedDanmaku(
    val timeMs: Long,
    val text: String,
    val colorInt: Int,
    val mode: Int,
    val lane: Int,
    val widthPx: Float
)

private class PrismDanmakuView(context: Context) : View(context), Choreographer.FrameCallback {
    private val density = context.resources.displayMetrics.density
    private val fillPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val strokePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }

    private var rawItems: List<DanmakuItem> = emptyList()
    private var preparedScroll: Array<PreparedDanmaku> = emptyArray()
    private var preparedTop: Array<PreparedDanmaku> = emptyArray()
    private var preparedBottom: Array<PreparedDanmaku> = emptyArray()

    // 时钟插值状态
    private var syncedPosMs: Long = 0L
    private var syncedElapsedMs: Long = SystemClock.elapsedRealtime()
    private var lastReportedPositionMs: Long = Long.MIN_VALUE
    private var lastSpeedChangeElapsedMs: Long = 0L
    private var clockRateScale: Float = 1.0f
    private var lastDrawnPosMs: Long = 0L
    private var isPlaying: Boolean = false
    private var playbackSpeed: Float = 1.0f
    private var choreographerRunning: Boolean = false
    private var attached: Boolean = false

    // 渲染与排版配置
    private var opacity: Float = 0.85f
    private var fontScale: Float = 1.0f
    private var speed: Float = 1.0f
    private var areaFraction: Float = 0.5f
    private var timeOffsetMs: Long = 0L
    private var maxScrollLines: Int = 8
    private var maxTopLines: Int = 4
    private var maxBottomLines: Int = 4
    private var showScroll: Boolean = true
    private var showTop: Boolean = true
    private var showBottom: Boolean = true
    private var showColor: Boolean = true
    private var bold: Boolean = false
    private var strokeWidth: Float = 1.5f
    private var shadowEnabled: Boolean = true
    private var lineSpacingDp: Float = 4f
    private var mergeDuplicates: Boolean = true
    private var preventOverlap: Boolean = true
    private var allowInLetterbox: Boolean = true
    private var blockKeywords: String = ""

    // 缓存的绘制指标（避免 onDraw 重复计算）
    private var viewWidthPx: Float = 0f
    private var viewHeightPx: Float = 0f
    private var durationOnScreenMs: Long = 8000L
    private val staticDurationMs: Long = 4500L
    private var lineHeightPx: Float = 36f
    private var textBaselineOffset: Float = 24f
    private var topPadPx: Float = 16f
    private var bottomPadPx: Float = 28f
    private var alphaInt: Int = 217
    private var needsRebuild: Boolean = true
    private var lastConfigKey: Int = 0

    // 固定容量的临时索引缓冲，避免 onDraw 分配 List
    private val topVisibleIdx = IntArray(16)
    private val bottomVisibleIdx = IntArray(16)

    init {
        // 保持硬件加速原生绘制
        setLayerType(LAYER_TYPE_NONE, null)
        isClickable = false
        isFocusable = false
    }

    fun updateData(
        items: List<DanmakuItem>,
        positionMs: Long,
        isPlaying: Boolean,
        playbackSpeed: Float,
        opacity: Float,
        fontScale: Float,
        speed: Float,
        area: Float,
        timeOffsetSec: Float,
        maxScrollLines: Int,
        maxTopLines: Int,
        maxBottomLines: Int,
        showScroll: Boolean,
        showTop: Boolean,
        showBottom: Boolean,
        showColor: Boolean,
        bold: Boolean,
        strokeWidth: Float,
        shadowEnabled: Boolean,
        lineSpacingDp: Float,
        mergeDuplicates: Boolean,
        preventOverlap: Boolean,
        allowInLetterbox: Boolean,
        blockKeywords: String
    ) {
        val clampedOpacity = opacity.coerceIn(0.2f, 1.0f)
        val clampedFontScale = fontScale.coerceIn(10f / 14, 36f / 14)
        val clampedSpeed = speed.coerceIn(0.5f, 2.0f)
        val clampedArea = area.coerceIn(0.2f, 1.0f)
        val clampedScrollLines = maxScrollLines.coerceIn(1, 20)
        val clampedTopLines = maxTopLines.coerceIn(1, 10)
        val clampedBottomLines = maxBottomLines.coerceIn(1, 10)
        val clampedPlaybackSpeed = playbackSpeed.coerceIn(0.25f, 4.0f)

        val newConfigKey = arrayOf<Any>(
            System.identityHashCode(items),
            items.size,
            clampedFontScale,
            clampedSpeed,
            clampedArea,
            clampedScrollLines,
            showScroll,
            showTop,
            showBottom,
            bold,
            lineSpacingDp,
            mergeDuplicates,
            preventOverlap,
            allowInLetterbox,
            blockKeywords
        ).contentHashCode()

        val itemsOrLayoutChanged = rawItems !== items || newConfigKey != lastConfigKey
        val styleChanged = this.opacity != clampedOpacity ||
            this.fontScale != clampedFontScale ||
            this.bold != bold ||
            this.strokeWidth != strokeWidth ||
            this.shadowEnabled != shadowEnabled ||
            this.lineSpacingDp != lineSpacingDp ||
            this.allowInLetterbox != allowInLetterbox

        this.rawItems = items
        this.opacity = clampedOpacity
        this.fontScale = clampedFontScale
        this.speed = clampedSpeed
        this.areaFraction = clampedArea
        this.timeOffsetMs = (timeOffsetSec * 1000f).toLong()
        this.maxScrollLines = clampedScrollLines
        this.maxTopLines = clampedTopLines
        this.maxBottomLines = clampedBottomLines
        this.showScroll = showScroll
        this.showTop = showTop
        this.showBottom = showBottom
        this.showColor = showColor
        this.bold = bold
        this.strokeWidth = strokeWidth
        this.shadowEnabled = shadowEnabled
        this.lineSpacingDp = lineSpacingDp
        this.mergeDuplicates = mergeDuplicates
        this.preventOverlap = preventOverlap
        this.allowInLetterbox = allowInLetterbox
        this.blockKeywords = blockKeywords
        this.durationOnScreenMs = (8000f / clampedSpeed).toLong().coerceIn(3200L, 16000L)
        this.alphaInt = (clampedOpacity * 255f).toInt().coerceIn(50, 255)
        this.topPadPx = (if (allowInLetterbox) 8f else 28f) * density
        this.bottomPadPx = (if (allowInLetterbox) 14f else 44f) * density

        if (styleChanged || itemsOrLayoutChanged) {
            updatePaints()
        }

        if (itemsOrLayoutChanged) {
            lastConfigKey = newConfigKey
            needsRebuild = true
            rebuildPreparedIfNeeded()
        }

        // 平滑同步播放时钟：播放中且偏差 < 260ms 时保持插值连续，拖动/Seek/暂停立即硬同步
        val now = SystemClock.elapsedRealtime()
        val predicted = computeCurrentPosMs(now)
        val wasPlaying = this.isPlaying
        val speedChanged = abs(this.playbackSpeed - clampedPlaybackSpeed) > 0.01f
        this.isPlaying = isPlaying
        this.playbackSpeed = clampedPlaybackSpeed

        val posUpdated = positionMs != lastReportedPositionMs
        if (posUpdated) lastReportedPositionMs = positionMs

        when {
            !isPlaying -> {
                syncedPosMs = positionMs.coerceAtLeast(0L)
                syncedElapsedMs = now
                clockRateScale = 1.0f
                lastDrawnPosMs = syncedPosMs
            }
            !wasPlaying -> {
                // 从暂停恢复播放：立即对齐当前播放位置
                syncedPosMs = positionMs.coerceAtLeast(0L)
                syncedElapsedMs = now
                clockRateScale = 1.0f
                lastDrawnPosMs = syncedPosMs
            }
            speedChanged -> {
                // 倍速切换（如长按 2.5x 或松手回到 1.0x）：以当前连续插值位置为新锚点，
                // 并开启宽容窗口，绝不因播放器轮询延迟而回退卡顿。
                syncedPosMs = maxOf(predicted, lastDrawnPosMs).coerceAtLeast(0L)
                syncedElapsedMs = now
                lastSpeedChangeElapsedMs = now
                clockRateScale = 1.0f
            }
            posUpdated -> {
                val inSpeedGrace = (now - lastSpeedChangeElapsedMs) < 1500L
                val hardSyncThreshold = if (inSpeedGrace || clampedPlaybackSpeed > 1.25f) 2400L else 1500L
                val drift = positionMs - predicted
                when {
                    // 明显 Seek（真实拖动进度条/快进退）：硬同步
                    abs(drift) > hardSyncThreshold -> {
                        syncedPosMs = positionMs.coerceAtLeast(0L)
                        syncedElapsedMs = now
                        clockRateScale = 1.0f
                        lastDrawnPosMs = syncedPosMs
                    }
                    // 轻微/中等漂移：绝不回退位置，改用轻微速率缩放(0.86~1.16)平滑追平，彻底消除倍速卡顿与回弹
                    abs(drift) > 120L -> {
                        syncedPosMs = maxOf(predicted, lastDrawnPosMs).coerceAtLeast(0L)
                        syncedElapsedMs = now
                        clockRateScale = when {
                            drift > 450L -> 1.16f
                            drift > 120L -> 1.06f
                            drift < -450L -> 0.86f
                            else -> 0.94f
                        }
                    }
                    else -> {
                        if (clockRateScale != 1.0f) {
                            syncedPosMs = maxOf(predicted, lastDrawnPosMs).coerceAtLeast(0L)
                            syncedElapsedMs = now
                            clockRateScale = 1.0f
                        }
                    }
                }
            }
        }

        updateChoreographerState()
        invalidate()
    }

    private fun updatePaints() {
        val textSizePx = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_SP,
            14f * fontScale,
            resources.displayMetrics
        )
        val typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        fillPaint.textSize = textSizePx
        fillPaint.typeface = typeface
        if (shadowEnabled) {
            fillPaint.setShadowLayer(
                1.4f * density,
                0f,
                0.6f * density,
                ((0.42f * opacity * 255f).toInt().coerceIn(0, 255) shl 24)
            )
        } else {
            fillPaint.clearShadowLayer()
        }

        strokePaint.textSize = textSizePx
        strokePaint.typeface = typeface
        strokePaint.strokeWidth = (strokeWidth * 0.48f * density).coerceIn(0f, 1.8f * density)
        strokePaint.color = ((0.46f * opacity * 255f).toInt().coerceIn(0, 255) shl 24)

        val fm = fillPaint.fontMetrics
        val minLineH = (19f * fontScale + lineSpacingDp) * density
        lineHeightPx = maxOf(minLineH, (fm.descent - fm.ascent) + lineSpacingDp * density).coerceAtLeast(24f)
        textBaselineOffset = -fm.ascent
    }

    private var layoutJob: Job? = null

    private fun rebuildPreparedIfNeeded() {
        if (!needsRebuild || !attached || viewWidthPx <= 0 || viewHeightPx <= 0) return
        needsRebuild = false
        layoutJob?.cancel()
        // Snapshot on the UI thread. The worker never touches the View or its live Paint.
        val rawItems = this.rawItems
        val measurePaint = TextPaint(fillPaint)
        val effectiveViewW = viewWidthPx
        val fitLanes = ((viewHeightPx * areaFraction - topPadPx).coerceAtLeast(lineHeightPx) / lineHeightPx).toInt().coerceAtLeast(1)
        val laneLimit = if (areaFraction >= 0.65f) maxOf(maxScrollLines, fitLanes).coerceAtMost(24) else maxScrollLines.coerceAtMost(24)
        val effectiveLanes = fitLanes.coerceIn(1, laneLimit)
        val blockKeywords = this.blockKeywords
        val mergeDuplicates = this.mergeDuplicates
        val showScroll = this.showScroll
        val showTop = this.showTop
        val showBottom = this.showBottom
        val preventOverlap = this.preventOverlap
        val durationOnScreenMs = this.durationOnScreenMs
        val density = this.density
        preparedScroll = emptyArray()
        preparedTop = emptyArray()
        preparedBottom = emptyArray()
        updateChoreographerState()
        invalidate()
        if (rawItems.isEmpty()) return
        layoutJob = CoroutineScope(Dispatchers.Main.immediate).launch {
            val result = withContext(Dispatchers.Default) {
                val blocked = if (blockKeywords.isBlank()) {
                    emptyList()
                } else {
                    blockKeywords.split(',', '，', ';', '；', '\n')
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                }

                val scrollList = ArrayList<PreparedDanmaku>(rawItems.size)
                val topList = ArrayList<PreparedDanmaku>()
                val bottomList = ArrayList<PreparedDanmaku>()
                val recentText = if (mergeDuplicates) HashMap<String, Long>() else null
                val laneLastTime = LongArray(effectiveLanes) { -1_000_000L }
                val laneLastWidth = FloatArray(effectiveLanes) { 0f }
                val gapPx = 24f * density
                val durF = durationOnScreenMs.toFloat().coerceAtLeast(1f)
                var roundRobinCursor = 0

                for (i in rawItems.indices) {
                    if (i % 64 == 0) ensureActive()
                    val item = rawItems[i]
                    val isTop = item.mode == 5
                    val isBottom = item.mode == 4
                    val isScroll = !isTop && !isBottom
                    if (isScroll && !showScroll) continue
                    if (isTop && !showTop) continue
                    if (isBottom && !showBottom) continue
                    if (blocked.isNotEmpty()) {
                        var hit = false
                        for (b in blocked) {
                            if (item.text.contains(b, ignoreCase = true)) {
                                hit = true
                                break
                            }
                        }
                        if (hit) continue
                    }
                    if (recentText != null) {
                        val lastTs = recentText[item.text]
                        if (lastTs != null && (item.timeMs - lastTs) in 0L..5000L) continue
                        recentText[item.text] = item.timeMs
                    }

                    val widthPx = measurePaint.measureText(item.text)
                    when {
                        isTop -> topList.add(PreparedDanmaku(item.timeMs, item.text, item.colorInt, item.mode, 0, widthPx))
                        isBottom -> bottomList.add(PreparedDanmaku(item.timeMs, item.text, item.colorInt, item.mode, 0, widthPx))
                        else -> {
                            val lane = if (preventOverlap) {
                                var free = -1
                                for (l in laneLastTime.indices) {
                                    val prevTime = laneLastTime[l]
                                    val prevW = laneLastWidth[l]
                                    val requiredDtMs = if (prevTime <= -500_000L) {
                                        0L
                                    } else {
                                        val vPrev = (effectiveViewW + prevW) / durF
                                        val vCurr = (effectiveViewW + widthPx) / durF
                                        val entryMinDt = (prevW + gapPx) / vPrev
                                        val catchupMinDt = durF - ((effectiveViewW - gapPx).coerceAtLeast(0f) / vCurr)
                                        maxOf(entryMinDt, catchupMinDt).toLong().coerceAtLeast(250L)
                                    }
                                    if ((item.timeMs - prevTime) >= requiredDtMs) {
                                        free = l
                                        break
                                    }
                                }
                                if (free < 0) continue // 满轨限流，避免强塞导致重叠与追尾
                                free
                            } else {
                                val l = roundRobinCursor % effectiveLanes
                                roundRobinCursor++
                                l
                            }
                            laneLastTime[lane] = item.timeMs
                            laneLastWidth[lane] = widthPx
                            scrollList.add(PreparedDanmaku(item.timeMs, item.text, item.colorInt, item.mode, lane, widthPx))
                        }
                    }
                }

                Triple(scrollList.toTypedArray(), topList.toTypedArray(), bottomList.toTypedArray())
            }
            preparedScroll = result.first
            preparedTop = result.second
            preparedBottom = result.third
            updateChoreographerState()
            invalidate()
        }
    }

    private fun computeCurrentPosMs(nowElapsedMs: Long): Long {
        if (!isPlaying) return syncedPosMs
        val delta = ((nowElapsedMs - syncedElapsedMs).coerceAtLeast(0L) * playbackSpeed * clockRateScale).toLong()
        val raw = (syncedPosMs + delta).coerceAtLeast(0L)
        val monotonic = maxOf(raw, lastDrawnPosMs)
        lastDrawnPosMs = monotonic
        return monotonic
    }

    private fun updateChoreographerState() {
        val shouldRun = attached && isPlaying && (preparedScroll.isNotEmpty() || preparedTop.isNotEmpty() || preparedBottom.isNotEmpty())
        if (shouldRun && !choreographerRunning) {
            choreographerRunning = true
            Choreographer.getInstance().postFrameCallback(this)
        } else if (!shouldRun && choreographerRunning) {
            choreographerRunning = false
            Choreographer.getInstance().removeFrameCallback(this)
        }
    }

    override fun doFrame(frameTimeNanos: Long) {
        if (!attached || !isPlaying) {
            choreographerRunning = false
            return
        }
        invalidate()
        Choreographer.getInstance().postFrameCallback(this)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w > 0 && h > 0 && (w != oldw || h != oldh)) {
            viewWidthPx = w.toFloat()
            viewHeightPx = h.toFloat()
            needsRebuild = true
            rebuildPreparedIfNeeded()
            invalidate()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        attached = true
        updatePaints()
        rebuildPreparedIfNeeded()
        updateChoreographerState()
    }

    override fun onDetachedFromWindow() {
        attached = false
        layoutJob?.cancel()
        needsRebuild = true
        choreographerRunning = false
        Choreographer.getInstance().removeFrameCallback(this)
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        val viewW = width.toFloat()
        val viewH = height.toFloat()
        if (viewW <= 0f || viewH <= 0f) return

        val effectivePosMs = (computeCurrentPosMs(SystemClock.elapsedRealtime()) + timeOffsetMs).coerceAtLeast(0L)
        val drawStroke = strokeWidth > 0.1f
        val maxAreaH = (viewH * areaFraction - topPadPx).coerceAtLeast(lineHeightPx)
        val fitLanes = (maxAreaH / lineHeightPx).toInt().coerceAtLeast(1)
        val laneLimit = if (areaFraction >= 0.65f) maxOf(maxScrollLines, fitLanes).coerceAtMost(24) else maxScrollLines.coerceAtMost(24)
        val availableLanes = fitLanes.coerceIn(1, laneLimit)
        val invDuration = 1f / durationOnScreenMs.toFloat()

        // 1. 滚动弹幕（从最新入场弹幕倒序绘制，避免高密度场景截断右侧新弹幕导致右边留白）
        if (showScroll && preparedScroll.isNotEmpty()) {
            val windowStart = effectivePosMs - durationOnScreenMs
            val startIdx = findFirstAtOrAfter(preparedScroll, windowStart)
            val endIdx = findFirstAtOrAfter(preparedScroll, effectivePosMs + 1L)
            val maxActive = (availableLanes * 10).coerceIn(60, 260)
            var drawn = 0
            val baseStrokeAlpha = (0.46f * opacity * 255f).toInt().coerceIn(0, 255)
            if (drawStroke) {
                strokePaint.color = (baseStrokeAlpha shl 24)
            }
            var idx = endIdx - 1
            while (idx >= startIdx && drawn < maxActive) {
                val d = preparedScroll[idx]
                val totalDist = viewW + d.widthPx
                val progress = (effectivePosMs - d.timeMs).toFloat() * invDuration
                val x = viewW - progress * totalDist
                if (x + d.widthPx >= 0f && x <= viewW) {
                    if (d.lane in 0 until availableLanes) {
                        val y = topPadPx + d.lane * lineHeightPx + textBaselineOffset
                        if (drawStroke) {
                            canvas.drawText(d.text, x, y, strokePaint)
                        }
                        fillPaint.color = makeColor(d.colorInt, 1f)
                        canvas.drawText(d.text, x, y, fillPaint)
                        drawn++
                    }
                }
                idx--
            }
        }

        // 2. 顶部固定弹幕
        if (showTop && preparedTop.isNotEmpty()) {
            val windowStart = effectivePosMs - staticDurationMs
            var idx = findFirstAtOrAfter(preparedTop, windowStart)
            var count = 0
            val cap = minOf(maxTopLines, topVisibleIdx.size)
            while (idx < preparedTop.size) {
                val d = preparedTop[idx]
                if (d.timeMs > effectivePosMs) break
                if (count < cap) {
                    topVisibleIdx[count] = idx
                    count++
                } else {
                    System.arraycopy(topVisibleIdx, 1, topVisibleIdx, 0, cap - 1)
                    topVisibleIdx[cap - 1] = idx
                }
                idx++
            }
            for (i in 0 until count) {
                val d = preparedTop[topVisibleIdx[i]]
                val x = (viewW - d.widthPx) * 0.5f
                val y = topPadPx + i * lineHeightPx + textBaselineOffset
                if (drawStroke) canvas.drawText(d.text, x, y, strokePaint)
                fillPaint.color = makeColor(d.colorInt)
                canvas.drawText(d.text, x, y, fillPaint)
            }
        }

        // 3. 底部固定弹幕
        if (showBottom && preparedBottom.isNotEmpty()) {
            val windowStart = effectivePosMs - staticDurationMs
            var idx = findFirstAtOrAfter(preparedBottom, windowStart)
            var count = 0
            val cap = minOf(maxBottomLines, bottomVisibleIdx.size)
            while (idx < preparedBottom.size) {
                val d = preparedBottom[idx]
                if (d.timeMs > effectivePosMs) break
                if (count < cap) {
                    bottomVisibleIdx[count] = idx
                    count++
                } else {
                    System.arraycopy(bottomVisibleIdx, 1, bottomVisibleIdx, 0, cap - 1)
                    bottomVisibleIdx[cap - 1] = idx
                }
                idx++
            }
            for (i in 0 until count) {
                val d = preparedBottom[bottomVisibleIdx[i]]
                val x = (viewW - d.widthPx) * 0.5f
                val y = viewH - bottomPadPx - i * lineHeightPx
                if (drawStroke) canvas.drawText(d.text, x, y, strokePaint)
                fillPaint.color = makeColor(d.colorInt)
                canvas.drawText(d.text, x, y, fillPaint)
            }
        }
    }

    private fun makeColor(rgb: Int, factor: Float = 1f): Int {
        val raw = rgb and 0xFFFFFF
        val baseRgb = if (showColor) {
            val r = (raw ushr 16) and 0xFF
            val g = (raw ushr 8) and 0xFF
            val b = raw and 0xFF
            val luma = 0.299f * r + 0.587f * g + 0.114f * b
            if (luma < 90f) 0xFFFFFF else raw
        } else {
            0xFFFFFF
        }
        val a = (alphaInt * factor).toInt().coerceIn(0, 255)
        return (a shl 24) or baseRgb
    }

    private fun findFirstAtOrAfter(arr: Array<PreparedDanmaku>, targetTimeMs: Long): Int {
        var lo = 0
        var hi = arr.size
        while (lo < hi) {
            val mid = (lo + hi) ushr 1
            if (arr[mid].timeMs < targetTimeMs) lo = mid + 1 else hi = mid
        }
        return lo
    }
}
