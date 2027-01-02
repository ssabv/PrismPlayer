package com.prism.player.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.Shadow
import com.prism.player.ui.theme.LocalGlobalAmbientPalette
import com.prism.player.ui.theme.LocalIsDarkTheme
import kotlin.math.abs
import kotlin.math.roundToInt

internal val PrismRailWidth = 80.dp
private val RailInset = 6.dp
private val RailItemSize = 56.dp
private val RailGap = 4.dp

/** 使用与 Column 相同的像素取整方式。整数位置对应标签中心，间距中点是切换边界。 */
internal class RailGeometry(itemSize: Int, gap: Int, inset: Int, tabCount: Int) {
    val step = itemSize + gap
    private val firstCenter = inset + itemSize / 2f
    private val last = (tabCount - 1).toFloat()

    fun positionAt(y: Float): Float = ((y - firstCenter) / step).coerceIn(0f, last)
}

@Composable
internal fun PrismNavigationRail(
    selectedTab: PrismTab,
    onSelectTab: (PrismTab) -> Unit,
    showSearchOrb: Boolean,
    onSearchClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dark = LocalIsDarkTheme.current
    val accent = if (dark) Color(0xFF7DD3FC) else Color(0xFF0066CC)
    val foreground = if (dark) Color(0xE0F1F5F9) else Color(0xFF1E293B)
    val tint = (LocalGlobalAmbientPalette.current?.primaryGlow ?: accent).copy(alpha = 0.12f)
    val backdrop = rememberLayerBackdrop()
    Box(modifier.width(PrismRailWidth).fillMaxHeight(), contentAlignment = Alignment.Center) {
        // 只采样侧栏区域，避免在平板上额外录制整个页面。
        Box(Modifier.matchParentSize().glassSource(backdrop)
            .background(Brush.verticalGradient(listOf(Color.Transparent, tint, Color.Transparent))))
        Column(
            modifier = Modifier.statusBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            RailTabs(selectedTab, onSelectTab, backdrop, accent, foreground)
            if (showSearchOrb) {
                LiquidGlassCircleButton(onClick = onSearchClick, backdrop = backdrop, size = 52.dp) {
                    Icon(Icons.Rounded.Search, "搜索", tint = foreground)
                }
            }
        }
    }
}

@Composable
private fun RailTabs(
    selectedTab: PrismTab,
    onSelectTab: (PrismTab) -> Unit,
    backdrop: LayerBackdrop,
    accent: Color,
    foreground: Color
) {
    val tabs = PrismTab.entries
    val density = LocalDensity.current
    val showLabels = density.fontScale <= 1.4f
    val geometry = remember(density) {
        with(density) {
            RailGeometry(RailItemSize.roundToPx(), RailGap.roundToPx(), RailInset.roundToPx(), tabs.size)
        }
    }
    val haptic = LocalHapticFeedback.current
    val select by rememberUpdatedState(onSelectTab)
    var finger by remember { mutableStateOf<Float?>(null) }
    val target = finger ?: selectedTab.ordinal.toFloat()
    val position by animateFloatAsState(
        target, if (finger != null) PrismSprings.Interactive else PrismSprings.Slide,
        visibilityThreshold = 0.001f, label = "railPosition"
    )
    val press by animateFloatAsState(
        if (finger != null) 1f else 0f, if (finger != null) PrismSprings.Press else PrismSprings.Bouncy,
        label = "railPress"
    )
    val optics = LocalGlassOptions.current
    val tabsBackdrop = rememberLayerBackdrop()

    Box(Modifier.pointerInput(geometry, selectedTab) {
        awaitEachGesture {
            // 在子项之前接管触摸，避免跨项拖动松手时又触发起点的点击。
            val down = awaitFirstDown(pass = PointerEventPass.Initial)
            down.consume()
            val start = geometry.positionAt(down.position.y)
            var preview = start.roundToInt()
            finger = start
            try {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (change.isConsumed || event.changes.any { it.id != down.id && it.pressed }) break
                    change.consume()
                    val next = geometry.positionAt(change.position.y)
                    val index = next.roundToInt()
                    if (index != preview) {
                        preview = index
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    if (!change.pressed) {
                        if (index != selectedTab.ordinal) select(tabs[index])
                        break
                    }
                    finger = next
                }
            } finally {
                // 取消、多指或窗口变化时回到已选项，不把预览写入页面返回栈。
                finger = null
            }
        }
    }) {
        // 透镜与采样层是兄弟节点，防止透镜录入自己的图层。
        LiquidGlassSurface(
            modifier = Modifier.glassSource(tabsBackdrop),
            backdrop = backdrop,
            shape = RoundedCornerShape(34.dp)
        ) {
            Column(
                modifier = Modifier.selectableGroup().padding(RailInset),
                verticalArrangement = Arrangement.spacedBy(RailGap)
            ) {
                tabs.forEachIndexed { index, tab ->
                    val color by animateColorAsState(
                        if (index == target.roundToInt()) accent else foreground, label = "railTint"
                    )
                    Column(
                        modifier = Modifier.size(RailItemSize)
                            .selectable(tab == selectedTab, role = Role.Tab, onClick = { select(tab) }),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(tab.icon, if (showLabels) null else tab.label, Modifier.size(23.dp), tint = color)
                        if (showLabels) {
                            Text(tab.label, color = color, fontSize = 11.sp, lineHeight = 14.sp, maxLines = 1)
                        }
                    }
                }
            }
        }

        val indicator = Modifier.align(Alignment.TopCenter).padding(top = RailInset).size(RailItemSize)
        if (optics.enabled) {
            Box(
                indicator.drawBackdrop(
                    backdrop = tabsBackdrop,
                    shape = { CircleShape },
                    effects = {
                        vibrancy()
                        if (optics.lens > 0f) lens(
                            refractionHeight = (6f + 3f * press).dp.toPx(),
                            refractionAmount = (8f + 6f * press).dp.toPx() * optics.lens,
                            depthEffect = false,
                            chromaticAberration = press > 0.02f
                        )
                    },
                    highlight = { Highlight(alpha = optics.light) },
                    shadow = { Shadow(radius = 12.dp, alpha = 0.14f + 0.08f * press) },
                    layerBlock = {
                        val stretch = abs(target - position).coerceAtMost(1f) * 0.14f
                        translationY = position * geometry.step
                        scaleX = 1f + 0.08f * press - stretch * 0.6f
                        scaleY = 1f + 0.10f * press + stretch
                    },
                    onDrawSurface = { drawRect(accent.copy(alpha = 0.10f + 0.06f * press)) }
                ).border(0.5.dp, accent.copy(alpha = 0.28f), CircleShape)
            )
        } else {
            Box(indicator.graphicsLayer { translationY = position * geometry.step }
                .background(accent.copy(alpha = 0.15f), CircleShape))
        }
    }
}
