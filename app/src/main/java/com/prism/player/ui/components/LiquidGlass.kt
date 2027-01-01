package com.prism.player.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.AnimationVector4D
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.TwoWayConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.window.Popup
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.zIndex
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.Shadow
import com.prism.player.ui.theme.LocalGlobalAmbientPalette
import com.prism.player.ui.theme.LocalIsDarkTheme
import com.prism.player.ui.theme.LocalVisualStyle
import com.prism.player.ui.theme.PrismColors
import com.prism.player.ui.theme.VisualStyle
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

enum class PrismTab(val label: String, val icon: ImageVector) {
    LIBRARY("首页", Icons.Rounded.Home),
    CONTINUE("观看", Icons.Rounded.SmartDisplay),
    RESOURCES("媒体库", Icons.Rounded.Cloud),
    SETTINGS("设置", Icons.Rounded.Settings)
}

enum class GlassMaterialTier {
    CLEAR_LIQUID,
    SOFT_LIQUID,
    FROSTED_MENU,
    TRANSLUCENT_CARD
}

/**
 * 棱镜统一弹簧物理 token（参考开源液态玻璃项目的 LiquidSpring / GlassSpring 参数）：
 * - [Bouncy] 松手回弹（ζ≈0.62 / k=260）：欠阻尼约 8~10% 过冲，这是「Q 弹」的来源；
 * - [Snappy] 利落入场（ζ≈0.80 / k=420）：快、只有一点点回弹；
 * - [Smooth] 平滑无过冲（ζ=1 / k=520）：收尾、淡入淡出类；
 * - [Interactive] 跟手追踪（ζ≈0.90 / k=900，约 150ms）：拖动中改目标用，配合 animateTo 默认保留当前速度；
 * - [Press] 按下瞬间（ζ≈0.55 / k=620）：快速吃进去并带一点点冲。
 */
object PrismSprings {
    val Bouncy = spring<Float>(dampingRatio = 0.62f, stiffness = 260f)
    val Snappy = spring<Float>(dampingRatio = 0.80f, stiffness = 420f)
    val Smooth = spring<Float>(dampingRatio = 1.0f, stiffness = 520f)
    val Interactive = spring<Float>(dampingRatio = 0.90f, stiffness = 900f)
    /** 按下瞬间（ζ≈0.50 / k=900）：约 60ms 就吃满并带一点点冲，保证轻点也看得见形变。 */
    val Press = spring<Float>(dampingRatio = 0.50f, stiffness = 900f)
    val Menu = spring<Float>(dampingRatio = 0.62f, stiffness = 460f)
    /** 选中透镜/果冻归位：一点过冲的滑移（ζ≈0.60 / k=360），比 Bouncy 稍快、比 Snappy 有弹性。 */
    val Slide = spring<Float>(dampingRatio = 0.82f, stiffness = 950f)
    /**
     * 液态膨胀按压（对齐 liquid_glass_widgets 的 GlassSpring.snappy(250ms, bounce 0.10)）：
     * 约 150ms 胀到顶、只带约 5% 过冲，约 250ms 稳在胀开态。
     */
    val PressExpand = spring<Float>(dampingRatio = 0.68f, stiffness = 800f)
    /**
     * 松手回弹（对齐 GlassSpring.bouncy(280ms, bounce 0.15) 的「一次干净下冲」）：
     * 约 70ms 冲过原位、只回缩一下（峰值约 −16% 行程），约 300ms 内弹稳回 1.0，不再来回抖。
     */
    val JellyOut = spring<Float>(dampingRatio = 0.50f, stiffness = 760f)

    /**
     * 参考库 GlassButton 的「固定像素膨胀」：按下时按钮最长边固定长 [growthPx]（不按百分比），
     * 小圆钮胀得多（44dp +12dp ≈ 1.27x）、大胶囊胀得少（约 100dp +12dp ≈ 1.12x），像玻璃被按鼓一圈；
     * 松手 v 冲成负值 → 按 [shrink] 轻微回缩一次再弹稳回原位。
     */
    fun liquidButtonScale(v: Float, longestSidePx: Float, growthPx: Float, shrink: Float = 0.16f): Float =
        if (v >= 0f) {
            if (longestSidePx > 0f) 1f + growthPx * v / longestSidePx else 1f
        } else {
            1f - shrink * (-v).coerceAtMost(0.6f)
        }

    /**
     * 液态按钮的驱动值 → 缩放映射：v=0 原位；v>0 按下胀开（1 + expand·v）；v<0 松手回缩（1 − shrink·|v|，|v| 封顶 0.6）。
     * 驱动值走 [PressExpand]/[JellyOut] 弹簧，松手时自然冲过 0 变成负值 → 就有了「胀开 → 回缩 → 回原位」的果冻过程。
     */
    fun buttonScale(v: Float, expand: Float = 0.065f, shrink: Float = 0.105f): Float =
        if (v >= 0f) 1f + expand * v else 1f - shrink * (-v).coerceAtMost(0.6f)
}

/**
 * 棱镜「无色清透玻璃」配方（替代原先的黑底压暗玻璃）：
 * 不再用黑色半透明去压暗背景，只保留极淡的乳白反光层托住文字，
 * 让背后的模糊 + 折射 + 增艳（vibrancy）自然透出来；亮色主题同理使用更轻的透白。
 */
object PrismGlassTint {
    /** 玻璃本体：近乎无色，仅极轻白色「牛奶感」。weight 可微调厚薄。 */
    fun base(isDark: Boolean, isPureGlass: Boolean = false, weight: Float = 1f): Color {
        val a = when {
            isPureGlass && isDark -> 0.05f
            isPureGlass -> 0.045f
            isDark -> 0.075f
            else -> 0.065f
        }
        return Color.White.copy(alpha = (a * weight).coerceIn(0f, 0.38f))
    }

    /** 悬浮菜单/气泡：与播放页烟熏玻璃基调统一，适度压暗柔和，避免过白刺眼并保留液态玻璃折射层次。 */
    fun menu(isDark: Boolean, isPureGlass: Boolean = false): Color =
        if (isDark) Color(0xFF0E131D).copy(alpha = if (isPureGlass) .68f else .78f) else Color(0xFFDCE3EE).copy(alpha = if (isPureGlass) .62f else .74f)

    /** 圆钮/胶囊按钮：近乎透明，仅轻微提亮。 */
    fun control(isDark: Boolean, isPureGlass: Boolean = false): Color =
        base(isDark, isPureGlass)
}

/**
 * 棱镜统一非均匀光学玻璃厚度描边：左上角柔亮高光 → 中段近透明 → 右下微弱反光，
 * 彻底消除整圈均匀刺眼白边。
 */
fun prismGlassRimBrush(
    isDark: Boolean,
    isPureGlass: Boolean,
    topLeftAlpha: Float = if (isPureGlass) (if (isDark) 0.38f else 0.40f) else (if (isDark) 0.34f else 0.36f)
): Brush {
    // 清透玻璃没有暗底托着，靠「左上追光边」把玻璃轮廓勾出来：顶部更亮、中段归零、右下一点回光。
    val startA = topLeftAlpha.coerceIn(0f, 0.46f) * .62f
    val endA = startA * .24f
    return Brush.linearGradient(
        0.00f to Color.White.copy(alpha = startA),
        0.48f to Color.White.copy(alpha = 0f),
        1.00f to Color.White.copy(alpha = endA),
        start = Offset.Zero,
        end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
    )
}

private val prismGlowClipPath = ThreadLocal<Path>()

val PrismJellyReleaseSpring = PrismSprings.Bouncy
val PrismJellyPressSpring = PrismSprings.Press

/**
 * 「继续观看」卡片按压/快捷菜单态的高亮玻璃外框。
 * 外框始终占位但透明度为 0，激活时以弹簧曲线浮现 2dp 主题色玻璃边与柔和微光，避免布局抖动。
 */
internal data class GlassOptions(val enabled: Boolean = true, val light: Float = 0.38f, val blur: Int = 0, val lens: Float = 1f, val controlBlur: Int = 0)
internal val LocalGlassOptions = androidx.compose.runtime.compositionLocalOf { GlassOptions() }

@Composable
fun ContinueWatchingGlassFrame(
    highlighted: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(14.dp),
    content: @Composable BoxScope.() -> Unit
) {
    val intensity by animateFloatAsState(
        targetValue = if (highlighted) 1f else 0f,
        animationSpec = PrismSprings.Snappy,
        label = "continueWatchingHighlight"
    )
    val borderBrush = Brush.linearGradient(
        colors = listOf(
            accentColor.copy(alpha = 0.96f * intensity),
            Color.White.copy(alpha = 0.92f * intensity),
            accentColor.copy(alpha = 0.78f * intensity)
        ),
        start = Offset.Zero,
        end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
    )
    Box(
        modifier = modifier.shadow(
            elevation = 10.dp * intensity,
            shape = shape,
            clip = false,
            ambientColor = accentColor.copy(alpha = 0.55f * intensity),
            spotColor = accentColor.copy(alpha = 0.80f * intensity)
        )
    ) {
        content()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .border(0.7.dp, borderBrush, shape)
                .background(accentColor.copy(alpha = 0.10f * intensity))
        )
    }
}

/**
 * 全站统一 Q 弹果冻按压：真「保体积」squash & stretch —— 按下时整体微缩的同时横向略鼓、纵向压扁，
 * 松手用更软的低阻尼弹簧（PrismSprings.Bouncy 0.62f / 260f）带过冲回弹。
 *
 * 按压态来源（双保险）：
 * 1) 可选 [interactionSource]（clickable / combinedClickable 自带）；传 null 也可以；
 * 2) 本修饰符自带一层「只观察不消费」的 pointerInput：按下即压扁并给一次触感，手指滑走（判定为列表滚动）或抬起即松开，
 *    这样无论外层用 combinedClickable、自定义手势还是别的点击实现，卡片都能稳定拿到按压态。
 * 按下用 90ms 快速进形（快而确定，轻点也看得见），松手才交给欠阻尼弹簧做回弹过冲。
 */
@Composable
fun Modifier.fluidGlassPress(
    interactionSource: MutableInteractionSource? = null,
    isWidePill: Boolean = false,
    pressedScale: Float = if (isWidePill) 0.96f else 0.95f,
    squash: Float = if (isWidePill) 0.035f else 0.045f,
    enabled: Boolean = true
): Modifier {
    val haptic = LocalHapticFeedback.current
    var pressedLocal by remember { mutableStateOf(false) }
    val pressed = if (interactionSource != null) {
        val fromSource by interactionSource.collectIsPressedAsState()
        fromSource || pressedLocal
    } else {
        pressedLocal
    }
    val active = pressed && enabled
    val spec: AnimationSpec<Float> = if (active) {
        tween(durationMillis = 90, easing = FastOutSlowInEasing)
    } else {
        PrismSprings.Bouncy
    }
    // 横向略伸、纵向压扁（体积近似守恒），视觉上像被手指「按扁的果冻」。
    val targetX = if (active) pressedScale * (1f + squash) else 1f
    val targetY = if (active) pressedScale * (1f - squash) else 1f
    val sx by animateFloatAsState(
        targetValue = targetX,
        animationSpec = spec,
        label = "fluidSx"
    )
    val sy by animateFloatAsState(
        targetValue = targetY,
        animationSpec = spec,
        label = "fluidSy"
    )
    return this
        .pointerInput(enabled) {
            if (!enabled) return@pointerInput
            val slop = viewConfiguration.touchSlop
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                pressedLocal = true
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                try {
                    while (true) {
                        val event = awaitPointerEvent()
                        val ch = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!ch.pressed) break
                        // 被父级（例如横向海报列表滚动）消费，或手指已滑出触摸阈值 → 视为取消按压
                        if (ch.isConsumed || (ch.position - down.position).getDistance() > slop) break
                    }
                } finally {
                    pressedLocal = false
                }
            }
        }
        .graphicsLayer {
            scaleX = sx
            scaleY = sy
        }
}

/**
 * 液态胶囊（Chip/标签）同款「胀开 → 回缩 → 回原位」按压（参考 liquid_glass_widgets GlassButton）：
 * 读取 interactionSource 按压态，按下用 [PrismSprings.PressExpand] 按「固定像素」胀开最长边 [growth]，
 * 松手用 [PrismSprings.JellyOut] 带着当前速度冲过原点回缩一次再弹回 1.0。
 */
@Composable
fun Modifier.liquidSwellPress(
    interactionSource: MutableInteractionSource,
    growth: Dp = 12.dp,
    shrink: Float = 0.16f,
    enabled: Boolean = true
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val anim = remember { Animatable(0f) }
    val growthPx = with(LocalDensity.current) { growth.toPx() }
    LaunchedEffect(pressed, enabled) {
        if (pressed && enabled) {
            anim.animateTo(1f, PrismSprings.PressExpand)
        } else {
            anim.animateTo(0f, PrismSprings.JellyOut)
        }
    }
    return this.graphicsLayer {
        val s = PrismSprings.liquidButtonScale(anim.value, maxOf(size.width, size.height), growthPx, shrink)
        scaleX = s
        scaleY = s
    }
}

/**
 * 纯视觉版液态按压缩放（供不可点的玻璃标签/分类胶囊等统一手感）：
 * 自带「只观察不消费」的 pointerInput，按下按固定像素 [growth] 胀开、松手回弹，不触发点击、不拦截列表滚动。
 */
@Composable
fun Modifier.liquidSwellTap(
    enabled: Boolean = true,
    growth: Dp = 6.dp,
    shrink: Float = 0.16f,
    haptic: Boolean = false
): Modifier {
    val hapticFeedback = LocalHapticFeedback.current
    var pressedLocal by remember { mutableStateOf(false) }
    val active = pressedLocal && enabled
    val anim = remember { Animatable(0f) }
    val growthPx = with(LocalDensity.current) { growth.toPx() }
    LaunchedEffect(active) {
        if (active) anim.animateTo(1f, PrismSprings.PressExpand)
        else anim.animateTo(0f, PrismSprings.JellyOut)
    }
    return this
        .pointerInput(enabled) {
            if (!enabled) return@pointerInput
            val slop = viewConfiguration.touchSlop
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                pressedLocal = true
                if (haptic) hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                try {
                    while (true) {
                        val event = awaitPointerEvent()
                        val ch = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!ch.pressed) break
                        if (ch.isConsumed || (ch.position - down.position).getDistance() > slop) break
                    }
                } finally {
                    pressedLocal = false
                }
            }
        }
        .graphicsLayer {
            val s = PrismSprings.liquidButtonScale(anim.value, maxOf(size.width, size.height), growthPx, shrink)
            scaleX = s
            scaleY = s
        }
}

@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    backdrop: LayerBackdrop? = null,
    shape: Shape = RoundedCornerShape(24.dp),
    tier: GlassMaterialTier = GlassMaterialTier.SOFT_LIQUID,
    tintColor: Color? = null,
    blurRadius: Dp = 13.dp,
    refractionHeight: Dp = 9.dp,
    refractionAmount: Dp = 16.dp,
    enableLens: Boolean = true,
    chromaticAberration: Boolean = false,
    borderWidth: Dp = 0.55.dp,
    borderAlpha: Float = 0.28f,
    highlightPressed: Boolean = false,
    pressProgress: () -> Float = { 0f },
    touchOffset: () -> Offset = { Offset.Unspecified },
    pressGlowAlpha: Float = -1f,
    pressLensHeight: Dp = 0.dp,
    pressLensAmount: Dp = 0.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val isPureGlass = LocalVisualStyle.current == VisualStyle.PURE_GLASS
    val optics = LocalGlassOptions.current
    val autoTint = when (tier) {
        GlassMaterialTier.FROSTED_MENU -> PrismGlassTint.menu(isDark, isPureGlass)
        GlassMaterialTier.TRANSLUCENT_CARD -> PrismGlassTint.base(isDark, isPureGlass, 0.72f)
        else -> PrismGlassTint.base(isDark, isPureGlass)
    }
    val resolvedTint = tintColor ?: autoTint
    val resolvedGlowAlpha = if (pressGlowAlpha >= 0f) pressGlowAlpha else if (isDark) 0.20f else 0.30f
    // Keep moving glass clear. Only text-heavy menus and cards need diffusion.
    val effectiveBlur = when (tier) {
        GlassMaterialTier.FROSTED_MENU -> maxOf(14.dp, optics.blur.dp)
        GlassMaterialTier.TRANSLUCENT_CARD -> minOf(blurRadius, optics.blur.dp, 8.dp)
        else -> optics.controlBlur.dp
    }
    val effectiveBorderAlpha = when (tier) {
        GlassMaterialTier.CLEAR_LIQUID -> minOf(borderAlpha, 0.16f)
        GlassMaterialTier.SOFT_LIQUID -> minOf(borderAlpha, 0.16f)
        GlassMaterialTier.FROSTED_MENU -> minOf(maxOf(borderAlpha, 0.20f), 0.28f)
        GlassMaterialTier.TRANSLUCENT_CARD -> minOf(borderAlpha, 0.18f)
    }
    val shadowRadius = when (tier) {
        GlassMaterialTier.CLEAR_LIQUID -> 14.dp
        GlassMaterialTier.SOFT_LIQUID -> 18.dp
        GlassMaterialTier.FROSTED_MENU -> 22.dp
        GlassMaterialTier.TRANSLUCENT_CARD -> 8.dp
    }
    val shadowAlpha = when (tier) {
        GlassMaterialTier.CLEAR_LIQUID -> if (isDark) 0.20f else 0.10f
        GlassMaterialTier.SOFT_LIQUID -> if (isDark) 0.18f else 0.08f
        GlassMaterialTier.FROSTED_MENU -> if (isDark) 0.24f else 0.12f
        GlassMaterialTier.TRANSLUCENT_CARD -> if (isDark) 0.14f else 0.05f
    }
    val rimBrush = remember(isDark, isPureGlass, effectiveBorderAlpha) {
        prismGlassRimBrush(
            isDark = isDark,
            isPureGlass = isPureGlass,
            topLeftAlpha = effectiveBorderAlpha
        )
    }
    // 清透玻璃：顶部内高光比原来更亮一档，是「透亮感」的主要来源。
    val innerSpecular = remember(highlightPressed, isDark, tier) {
        val topA = when {
            highlightPressed -> 0.34f
            tier == GlassMaterialTier.CLEAR_LIQUID -> if (isDark) 0.28f else 0.34f
            tier == GlassMaterialTier.TRANSLUCENT_CARD -> if (isDark) 0.08f else 0.12f
            tier == GlassMaterialTier.FROSTED_MENU -> if (isDark) 0.20f else 0.26f
            else -> if (isDark) 0.20f else 0.26f
        }
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = topA * .60f),
                Color.White.copy(alpha = if (highlightPressed) 0.08f else 0.035f),
                Color.Transparent
            ),
            start = Offset.Zero,
            end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
        )
    }
    // 底部暗边在清透配方里大幅减弱，只保留一丝厚度暗示，不再把玻璃「压黑」。
    val bottomEdgeDepth = remember(isDark, tier) {
        val edgeDark = when (tier) {
            GlassMaterialTier.CLEAR_LIQUID -> if (isDark) 0.09f else 0.05f
            GlassMaterialTier.FROSTED_MENU -> if (isDark) 0.07f else 0.03f
            GlassMaterialTier.TRANSLUCENT_CARD -> 0.02f
            GlassMaterialTier.SOFT_LIQUID -> if (isDark) 0.06f else 0.03f
        }
        Brush.verticalGradient(
            0.00f to Color.Transparent,
            0.72f to Color.Transparent,
            1.00f to Color.Black.copy(alpha = edgeDark)
        )
    }

    val glassModifier = if (backdrop != null && optics.enabled) {
        modifier
            .drawBackdrop(
                backdrop = backdrop,
                shape = { shape },
                effects = {
                    vibrancy()
                    if (effectiveBlur.value > 0) blur(effectiveBlur.toPx())
                    if (enableLens && optics.lens > 0f) {
                        val swell = pressProgress().coerceAtLeast(0f)
                        lens(
                            refractionHeight = (refractionHeight + pressLensHeight * swell).toPx(),
                            refractionAmount = (refractionAmount + pressLensAmount * swell).toPx() * optics.lens,
                            depthEffect = true,
                            chromaticAberration = chromaticAberration
                        )
                    }
                },
                highlight = { Highlight(alpha = optics.light) },
                shadow = { Shadow(radius = shadowRadius, alpha = shadowAlpha) },
                onDrawSurface = {
                    drawRect(resolvedTint)
                    val pa = pressProgress().coerceIn(0f, 1f)
                    if (pa > 0.01f) {
                        // 整面环境提亮（参考库 ambientBaseLight）：按住时整块玻璃亮一档，而不只是触摸点
                        drawRect(Color.White.copy(alpha = (if (isDark) 0.085f else 0.16f) * pa))
                    }
                    drawRect(innerSpecular, alpha = (optics.light / 0.38f).coerceAtMost(1f))
                    drawRect(bottomEdgeDepth)
                },
                onDrawFront = {
                    val p = pressProgress().coerceIn(0f, 1f)
                    if (p > 0.01f) {
                        val touch = touchOffset()
                        val center = if (touch != Offset.Unspecified) touch else Offset(size.width * 0.5f, size.height * 0.5f)
                        val outline = shape.createOutline(size, layoutDirection, this)
                        val path = prismGlowClipPath.get() ?: Path().also { prismGlowClipPath.set(it) }
                        path.reset()
                        path.addOutline(outline)
                        clipPath(path) {
                            drawRect(
                                brush = Brush.radialGradient(
                                    0.00f to Color.White.copy(alpha = (resolvedGlowAlpha * p).coerceIn(0f, 1f)),
                                    0.45f to Color.White.copy(alpha = (resolvedGlowAlpha * p * 0.45f).coerceIn(0f, 1f)),
                                    1.00f to Color.Transparent,
                                    center = center,
                                    // 参考库 GlassGlow：触摸光斑半径约 1.6× 最短边，中心亮、向外奶油般柔和衰减
                                    radius = (size.minDimension * 1.6f).coerceAtLeast(1f)
                                ),
                                blendMode = BlendMode.Plus
                            )
                        }
                    }
                }
            )
            .then(if (optics.light > 0f) Modifier.border(borderWidth, rimBrush, shape) else Modifier)
    } else {
        modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        resolvedTint.copy(alpha = (resolvedTint.alpha * 1.06f).coerceIn(0f, 1f)),
                        resolvedTint.copy(alpha = (resolvedTint.alpha * 0.78f).coerceIn(0f, 1f))
                    ),
                    start = Offset.Zero,
                    end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
                )
            )
            .background(innerSpecular)
            .background(bottomEdgeDepth)
            .drawBehind {
                val pa = pressProgress().coerceIn(0f, 1f)
                if (pa > 0.01f) {
                    drawRect(Color.White.copy(alpha = (if (isDark) 0.085f else 0.16f) * pa))
                }
            }
            .then(if (optics.light > 0f) Modifier.border(borderWidth, rimBrush, shape) else Modifier)
            .drawWithContent {
                drawContent()
                val p = pressProgress().coerceIn(0f, 1f)
                if (p > 0.01f) {
                    val touch = touchOffset()
                    val center = if (touch != Offset.Unspecified) touch else Offset(size.width * 0.5f, size.height * 0.5f)
                    val outline = shape.createOutline(size, layoutDirection, this)
                    val path = prismGlowClipPath.get() ?: Path().also { prismGlowClipPath.set(it) }
                    path.reset()
                    path.addOutline(outline)
                    clipPath(path) {
                        drawRect(
                            brush = Brush.radialGradient(
                                0.00f to Color.White.copy(alpha = (resolvedGlowAlpha * p).coerceIn(0f, 1f)),
                                0.45f to Color.White.copy(alpha = (resolvedGlowAlpha * p * 0.45f).coerceIn(0f, 1f)),
                                1.00f to Color.Transparent,
                                center = center,
                                radius = (size.minDimension * 1.6f).coerceAtLeast(1f)
                            ),
                            blendMode = BlendMode.Plus
                        )
                    }
                }
            }
    }

    Box(modifier = glassModifier, content = content)
}

/**
 * 圆形高透液态玻璃按钮（CLEAR_LIQUID 材质 + 液态膨胀果冻：按下胀开 → 松手回缩一下 → 弹回原位 + 严格 shape 内径向触摸高光）。
 */
@Composable
fun LiquidGlassCircleButton(
    onClick: () -> Unit,
    backdrop: LayerBackdrop? = null,
    size: Dp = 44.dp,
    tintColor: Color? = null,
    enabled: Boolean = true,
    blurRadius: Dp = 10.dp,
    refractionHeight: Dp = 10.dp,
    refractionAmount: Dp = 18.dp,
    borderWidth: Dp = 0.55.dp,
    borderAlpha: Float = 0.40f,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val isPureGlass = LocalVisualStyle.current == VisualStyle.PURE_GLASS
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    // 驱动值：0=原位，+1=按下胀开，松手回弹时会冲成负值（=回缩一下）
    val pressAnim = remember { Animatable(0f) }
    var touchPoint by remember { mutableStateOf(Offset.Unspecified) }
    // 无色清透玻璃底（原先是黑色半透明压暗）
    val resolvedTint = tintColor ?: PrismGlassTint.control(isDark, isPureGlass)
    val highlighted by remember { derivedStateOf { pressAnim.value > 0.12f } }
    // 参考库 nativePressGrowth：按下时最长边固定长 12dp（44dp 圆钮 ≈ 1.27x）
    val growthPx = with(LocalDensity.current) { 12.dp.toPx() }

    LiquidGlassSurface(
        backdrop = backdrop,
        shape = CircleShape,
        tier = GlassMaterialTier.CLEAR_LIQUID,
        tintColor = resolvedTint,
        blurRadius = blurRadius,
        // 胀开时折射更强：像一枚玻璃被按鼓起来、边缘弯得更明显
        refractionHeight = refractionHeight,
        refractionAmount = refractionAmount,
        pressLensHeight = 3.dp,
        pressLensAmount = 7.dp,
        borderWidth = borderWidth,
        borderAlpha = borderAlpha,
        highlightPressed = highlighted,
        pressProgress = { pressAnim.value },
        touchOffset = { touchPoint },
        pressGlowAlpha = if (isDark) 0.30f else 0.36f,
        modifier = modifier
            .size(size)
            .graphicsLayer {
                // 固定像素膨胀（不按百分比）：按下胀开最长边、松手一次干净回缩再弹稳
                val s = PrismSprings.liquidButtonScale(pressAnim.value, maxOf(this.size.width, this.size.height), growthPx)
                scaleX = s
                scaleY = s
            }
            .pointerInput(onClick, enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    touchPoint = down.position
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    scope.launch {
                        // 按下：快速胀开（约 1.07x，带一点过冲稳住）
                        pressAnim.animateTo(1f, PrismSprings.PressExpand)
                    }
                    var cancelled = false
                    while (true) {
                        val event = awaitPointerEvent()
                        val ch = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!ch.pressed) {
                            ch.consume()
                            break
                        }
                        touchPoint = ch.position
                        if (ch.position.x < -24f || ch.position.y < -24f || ch.position.x > this.size.width + 24f || ch.position.y > this.size.height + 24f) {
                            cancelled = true
                        }
                    }
                    scope.launch {
                        // 松手：低阻尼果冻弹簧带着当前速度回 0 → 先回缩（约 0.96x）再弹回 1.0
                        pressAnim.animateTo(0f, PrismSprings.JellyOut)
                    }
                    if (!cancelled) onClick()
                }
            }
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center, content = content)
    }
}

/**
 * 胶囊高透液态玻璃按钮（液态膨胀果冻：按下胀开 → 松手回缩一下 → 弹回原位 + 触摸点内部高光，零默认灰黑水波纹）。
 * 外层 Box 承载布局与坐标测量，内层玻璃面独立执行按压缩放，保证 onGloballyPositioned 转场坐标不偏移。
 */
@Composable
fun LiquidGlassCapsuleButton(
    onClick: () -> Unit,
    backdrop: LayerBackdrop? = null,
    shape: Shape = CircleShape,
    tier: GlassMaterialTier = GlassMaterialTier.CLEAR_LIQUID,
    tintColor: Color? = null,
    blurRadius: Dp = 13.dp,
    refractionHeight: Dp = 8.dp,
    refractionAmount: Dp = 14.dp,
    borderWidth: Dp = 0.6.dp,
    borderAlpha: Float = 0.34f,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val isPureGlass = LocalVisualStyle.current == VisualStyle.PURE_GLASS
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    // 驱动值：0=原位，+1=按下胀开，松手回弹时会冲成负值（=回缩一下）
    val pressAnim = remember { Animatable(0f) }
    var touchPoint by remember { mutableStateOf(Offset.Unspecified) }
    // 无色清透玻璃底（原先是黑色半透明压暗）
    val resolvedTint = tintColor ?: PrismGlassTint.control(isDark, isPureGlass)
    val highlighted by remember { derivedStateOf { pressAnim.value > 0.12f } }
    // 参考库 nativePressGrowth：按下时最长边固定长 12dp（约 100dp 宽的胶囊 ≈ 1.12x，小按钮胀得多、大胶囊胀得少）
    val growthPx = with(LocalDensity.current) { 12.dp.toPx() }

    Box(
        modifier = modifier
            .pointerInput(onClick, enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    touchPoint = down.position
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    scope.launch {
                        // 按下：快速胀开（约 1.065x，带一点过冲稳住）
                        pressAnim.animateTo(1f, PrismSprings.PressExpand)
                    }
                    var cancelled = false
                    while (true) {
                        val event = awaitPointerEvent()
                        val ch = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!ch.pressed) {
                            ch.consume()
                            break
                        }
                        touchPoint = ch.position
                        if (ch.position.x < -28f || ch.position.y < -28f ||
                            ch.position.x > this.size.width + 28f || ch.position.y > this.size.height + 28f
                        ) {
                            cancelled = true
                        }
                    }
                    scope.launch {
                        // 松手：低阻尼果冻弹簧带着当前速度回 0 → 先回缩（约 0.96x）再弹回 1.0
                        pressAnim.animateTo(0f, PrismSprings.JellyOut)
                    }
                    if (!cancelled) onClick()
                }
            },
        contentAlignment = Alignment.Center
    ) {
        LiquidGlassSurface(
            backdrop = backdrop,
            shape = shape,
            tier = tier,
            tintColor = resolvedTint,
            blurRadius = blurRadius,
            // 胀开时折射更强：玻璃被按鼓、边缘弯得更明显
            refractionHeight = refractionHeight,
            refractionAmount = refractionAmount,
            pressLensHeight = 2.dp,
            pressLensAmount = 6.dp,
            borderWidth = borderWidth,
            borderAlpha = borderAlpha,
            highlightPressed = highlighted,
            pressProgress = { pressAnim.value },
            touchOffset = { touchPoint },
            pressGlowAlpha = if (isDark) 0.28f else 0.34f,
            modifier = Modifier
                .graphicsLayer {
                    // 固定像素膨胀（不按百分比）：按下胀开最长边、松手一次干净回缩再弹稳
                    val s = PrismSprings.liquidButtonScale(pressAnim.value, maxOf(size.width, size.height), growthPx)
                    scaleX = s
                    scaleY = s
                },
            content = content
        )
    }
}

private val PrismMenuExitEasing = CubicBezierEasing(0.22f, 0.02f, 0.16f, 1f)

/**
 * 锚定菜单的「高亮跟随手指」状态：菜单项用 [liquidMenuRow] 登记自己的位置与点击动作，
 * 手指按下后高亮胶囊跟着手指在选项间滑动（带一点果冻拉伸），松手时触发手指所在那一项。
 */
@Stable
class LiquidMenuRowTracker {
    internal var finger by mutableStateOf(Offset.Zero)
    internal var root: LayoutCoordinates? = null
    private val coords = mutableMapOf<Int, LayoutCoordinates>()
    internal val bounds = mutableStateMapOf<Int, Rect>()
    internal val handlers = mutableStateMapOf<Int, () -> Unit>()
    private var nextId = 0
    var activeId by mutableIntStateOf(-1)
        internal set

    internal fun allocate(): Int = nextId++

    internal fun updateRoot(c: LayoutCoordinates) {
        root = c
        recompute()
    }

    internal fun updateRow(id: Int, c: LayoutCoordinates) {
        coords[id] = c
        recompute()
    }

    internal fun removeRow(id: Int) {
        coords.remove(id)
        bounds.remove(id)
        handlers.remove(id)
    }

    private fun recompute() {
        val r = root ?: return
        if (!r.isAttached) return
        coords.forEach { (id, c) ->
            if (c.isAttached) {
                val p = r.localPositionOf(c, Offset.Zero)
                val rect = Rect(p.x, p.y, p.x + c.size.width, p.y + c.size.height)
                if (bounds[id] != rect) bounds[id] = rect
            }
        }
    }

    internal fun rowAt(pos: Offset): Int? =
        bounds.entries.firstOrNull { it.value.contains(pos) }?.key
}

val LocalLiquidMenuTracker = compositionLocalOf<LiquidMenuRowTracker?> { null }

/**
 * 菜单项统一触摸：登记到当前 [LiquidGlassAnchoredMenuPopup] 的高亮跟随系统（父级接管触摸、松手触发手指所在项）；
 * 不在菜单里时退化为普通 clickable。保留 clickable 以维持无障碍语义。
 */
@Composable
fun Modifier.liquidMenuRow(onClick: () -> Unit): Modifier {
    val tracker = LocalLiquidMenuTracker.current
    if (tracker == null) return this.clickable(onClick = onClick)
    val id = remember { tracker.allocate() }
    val currentOnClick by rememberUpdatedState(onClick)
    DisposableEffect(tracker, id) {
        tracker.handlers[id] = { currentOnClick() }
        onDispose { tracker.removeRow(id) }
    }
    return this
        .onGloballyPositioned { c -> tracker.updateRow(id, c) }
        .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = { currentOnClick() }
        )
}

private val MenuRectConverter = TwoWayConverter<Rect, AnimationVector4D>(
    convertToVector = { AnimationVector4D(it.left, it.top, it.right, it.bottom) },
    convertFromVector = { Rect(it.v1, it.v2, it.v3, it.v4) }
)

/** 选项高亮框：在菜单玻璃面上跟手滑动，移动时沿纵向轻微拉伸、横向略收（果冻形变）。 */
@Composable
private fun BoxScope.MenuHighlightCanvas(tracker: LiquidMenuRowTracker, isDark: Boolean) {
    val activeId = tracker.activeId
    val target = if (activeId >= 0) tracker.bounds[activeId] else null
    val rect = remember { Animatable(Rect.Zero, MenuRectConverter) }
    LaunchedEffect(target) {
        if (target != null) {
            if (rect.value.width <= 0f || rect.value.height <= 0f) rect.snapTo(target)
            rect.animateTo(target, spring<Rect>(dampingRatio = 0.82f, stiffness = 950f))
        }
    }
    val alpha by animateFloatAsState(
        targetValue = if (target != null) 1f else 0f,
        animationSpec = tween(150),
        label = "menuHighlightAlpha"
    )
    val density = LocalDensity.current
    val insetX = with(density) { 4.dp.toPx() }
    val insetY = with(density) { 1.5.dp.toPx() }
    val cornerPx = with(density) { 32.dp.toPx() }
    val borderPx = with(density) { 0.8.dp.toPx() }
    val topColor = Color.White.copy(alpha = if (isDark) 0.20f else 0.46f)
    val bottomColor = Color.White.copy(alpha = if (isDark) 0.10f else 0.28f)
    val rimTop = Color.White.copy(alpha = if (isDark) 0.36f else 0.72f)
    val rimBottom = Color.White.copy(alpha = 0.14f)
    Canvas(modifier = Modifier.matchParentSize()) {
        val a = alpha
        if (a <= 0.01f) return@Canvas
        val r = rect.value
        if (r.width <= 0f || r.height <= 0f) return@Canvas
        // 还没滑到位时（当前位置偏离目标行）按偏移量拉伸，追上目标后形变自然回到 0
        val travel = r.center.y - (target?.center?.y ?: r.center.y)
        val stretch = (abs(travel) / r.height.coerceAtLeast(1f) * 0.55f).coerceIn(0f, 0.14f)
        val w = ((r.width - insetX * 2f) * (1f - stretch * 0.45f)).coerceAtLeast(1f)
        val h = ((r.height - insetY * 2f) * (1f + stretch)).coerceAtLeast(1f)
        val drift = if (target != null) tracker.finger - target.center else Offset.Zero
        val topLeft = Offset(r.center.x - w / 2f + drift.x * .035f, r.center.y - h / 2f + drift.y * .32f)
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(topColor, bottomColor), startY = topLeft.y, endY = topLeft.y + h),
            topLeft = topLeft,
            size = Size(w, h),
            cornerRadius = CornerRadius(cornerPx, cornerPx),
            alpha = a
        )
        drawRoundRect(
            brush = Brush.verticalGradient(
                listOf(rimTop.copy(alpha = rimTop.alpha * a), rimBottom.copy(alpha = rimBottom.alpha * a)),
                startY = topLeft.y,
                endY = topLeft.y + h
            ),
            topLeft = topLeft,
            size = Size(w, h),
            cornerRadius = CornerRadius(cornerPx, cornerPx),
            style = Stroke(width = borderPx)
        )
    }
}

/**
 * 统一源点弹性展开 / 柔和缩回液态玻璃弹出菜单。
 * - 展开：从原点弹性放大（轻微过冲）+ 淡入；
 * - 收起：内容先淡出，玻璃框用约 380ms 的缓出曲线柔和缩回（不再 170ms 硬收）；
 * - 选项：手指在菜单里按下会亮起一块高亮胶囊并跟着手指滑动、带果冻拉伸，松手触发手指所在项（参考 App 的菜单手感）。
 * 通过 MutableTransitionState 保活 Popup 直到退出动画结束，外留 6dp 安全边距避免弹簧过冲与外阴影被裁切。
 */
@Composable
fun LiquidGlassAnchoredMenuPopup(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    transformOrigin: TransformOrigin = TransformOrigin(0f, 0f),
    alignment: Alignment = Alignment.TopStart,
    offset: IntOffset = IntOffset.Zero,
    backdrop: LayerBackdrop? = null,
    width: Dp = 220.dp,
    shape: Shape = RoundedCornerShape(24.dp),
    tintColor: Color? = null,
    blurRadius: Dp = 10.dp,
    refractionHeight: Dp = 10.dp,
    refractionAmount: Dp = 16.dp,
    borderWidth: Dp = 0.55.dp,
    borderAlpha: Float = 0.30f,
    content: @Composable ColumnScope.() -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val resolvedTint = tintColor ?: PrismGlassTint.menu(isDark, LocalVisualStyle.current == VisualStyle.PURE_GLASS)
    val visibleState = remember { MutableTransitionState(false) }
    visibleState.targetState = expanded

    if (visibleState.currentState || visibleState.targetState) {
        Popup(
            alignment = alignment,
            offset = offset,
            onDismissRequest = onDismissRequest,
            properties = PopupProperties(focusable = true, clippingEnabled = true)
        ) {
            AnimatedVisibility(
                visibleState = visibleState,
                enter = fadeIn(tween(150)) + scaleIn(
                    animationSpec = PrismSprings.Menu,
                    initialScale = 0.80f,
                    transformOrigin = transformOrigin
                ),
                exit = fadeOut(
                    animationSpec = tween(durationMillis = 170, delayMillis = 0, easing = LinearOutSlowInEasing)
                ) + scaleOut(
                    animationSpec = tween(220, easing = PrismMenuExitEasing),
                    targetScale = 0.86f,
                    transformOrigin = transformOrigin
                )
            ) {
                val tracker = remember { LiquidMenuRowTracker() }
                val pressed = tracker.activeId >= 0
                val flex by animateFloatAsState(if (pressed) 1f else 0f, spring(dampingRatio = .56f, stiffness = 545f), label = "menuFlex")
                val haptic = LocalHapticFeedback.current
                Box(modifier = Modifier.padding(6.dp).graphicsLayer {
                    val y = (tracker.finger.y / size.height.coerceAtLeast(1f) - .5f).coerceIn(-.5f,.5f)
                    scaleX = 1f + .022f * flex
                    scaleY = 1f + (.028f + abs(y)*.04f) * flex
                    translationY = y * 9.dp.toPx() * flex
                }) {
                    LiquidGlassSurface(
                        backdrop = backdrop,
                        shape = shape,
                        tier = GlassMaterialTier.FROSTED_MENU,
                        tintColor = resolvedTint,
                        blurRadius = blurRadius,
                        refractionHeight = refractionHeight,
                        refractionAmount = refractionAmount,
                        borderWidth = borderWidth,
                        borderAlpha = borderAlpha,
                        modifier = Modifier.width(width)
                    ) {
                        CompositionLocalProvider(LocalLiquidMenuTracker provides tracker) {
                            Box(
                                modifier = Modifier
                                    .onGloballyPositioned { tracker.updateRoot(it) }
                                    .pointerInput(tracker) {
                                        awaitEachGesture {
                                            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                            val hit = tracker.rowAt(down.position)
                                            if (hit != null) {
                                                // 父级接管：高亮跟手滑动，松手触发手指所在那一项（滑出菜单则取消）
                                                down.consume()
                                                tracker.finger = down.position
                                                tracker.activeId = hit
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                while (true) {
                                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                                    val ch = event.changes.firstOrNull { it.id == down.id } ?: break
                                                    if (!ch.pressed) {
                                                        val target = tracker.rowAt(ch.position)
                                                        tracker.activeId = -1
                                                        if (target != null) tracker.handlers[target]?.invoke()
                                                        break
                                                    }
                                                    ch.consume()
                                                    tracker.finger = ch.position
                                                    val row = tracker.rowAt(ch.position)
                                                    if (row == null) tracker.activeId = -1 else if (row != tracker.activeId) {
                                                        tracker.activeId = row
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    }
                                                }
                                                tracker.activeId = -1
                                            }
                                        }
                                    }
                            ) {
                                MenuHighlightCanvas(tracker, isDark)
                                Column(
                                    modifier = Modifier.padding(vertical = 6.dp),
                                    content = content
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Slim 56dp Fluid Draggable + Scroll-Collapsible Liquid Glass 4 + 1 Bottom Dock.
 *
 * - Rest: crystal-clear frosted pill with radial/linear specular active bubble.
 * - Drag: real-time horizontal jelly stretch (scaleX 1.0 -> 1.12, scaleY 1.0 -> 0.92),
 *   boundary/upward rubber pull affecting both main bar & detached search orb,
 *   releasing with Spring.DampingRatioMediumBouncy.
 * - Collapse: smoothly morphs left into a 56dp circular liquid glass orb showing the active tab icon.
 */
@Composable
fun PrismBottomDock(
    selectedTab: PrismTab,
    onSelectTab: (PrismTab) -> Unit,
    showSearchOrb: Boolean,
    onSearchClick: () -> Unit,
    backdrop: LayerBackdrop,
    modifier: Modifier = Modifier,
    enableLiquidGlass: Boolean = true,
    collapsed: Boolean = false,
    onExpandFromCollapsed: () -> Unit = {}
) {
    val isDark = LocalIsDarkTheme.current
    val isPureGlass = LocalVisualStyle.current == VisualStyle.PURE_GLASS
    val tabs = PrismTab.entries
    val tabCount = tabs.size
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val optics = LocalGlassOptions.current
    val barWithTabsBackdrop = rememberLayerBackdrop()

    var innerWidthPx by remember { mutableFloatStateOf(0f) }
    val innerPadPx = with(density) { 4.dp.toPx() }
    val tabWidthPx = if (tabCount > 0) innerWidthPx / tabCount else 0f
    val tabWidthDp = with(density) { tabWidthPx.toDp() }

    val selectedIndex = tabs.indexOf(selectedTab).coerceAtLeast(0)
    val currentSelectedIndex by rememberUpdatedState(selectedIndex)
    val currentOnSelectTab by rememberUpdatedState(onSelectTab)
    val currentCollapsed by rememberUpdatedState(collapsed)
    val currentOnExpand by rememberUpdatedState(onExpandFromCollapsed)

    val dragOffsetPx = remember { Animatable(0f) }
    val pressProgress = remember { Animatable(0f) }
    val velocityStretch = remember { Animatable(0f) }
    val rubberTx = remember { Animatable(0f) }
    val rubberTy = remember { Animatable(0f) }
    // 果冻 anchor：选中透镜的中心会朝手指方向轻微偏移（松手回弹归零）
    val anchorTx = remember { Animatable(0f) }
    var isPressed by remember { mutableStateOf(false) }
    var lastHapticIndex by remember { mutableIntStateOf(selectedIndex) }
    var lastTouchX by remember { mutableFloatStateOf(0f) }
    var lastEventTime by remember { mutableLongStateOf(0L) }

    val collapseAnim by animateFloatAsState(
        targetValue = if (collapsed) 1f else 0f,
        animationSpec = PrismSprings.Smooth,
        label = "dockCollapse"
    )

    LaunchedEffect(selectedIndex, tabWidthPx, collapsed) {
        if (!isPressed && tabWidthPx > 0f && !collapsed) {
            // 选中透镜滑移：带过冲的弹簧滑到新 Tab（而不是硬切/生硬到位）
            dragOffsetPx.animateTo(
                targetValue = selectedIndex * tabWidthPx,
                animationSpec = spring(dampingRatio = 0.68f, stiffness = 780f)
            )
        }
    }

    val activeVisualIndex by remember(tabWidthPx, selectedIndex) {
        derivedStateOf {
            if (tabWidthPx > 0f) {
                (dragOffsetPx.value / tabWidthPx).roundToInt().coerceIn(0, tabCount - 1)
            } else selectedIndex
        }
    }

    val dockHeight = 60.dp
    val orbGap = 10.dp
    // 海报墙滚到导航下方时，为图标和文字提供稳定对比度。
    val frostedTint = (if (isDark) Color(0xFF0E131D) else Color.White)
        .copy(alpha = if (isPureGlass) .36f else .48f)
    val dockInnerSpecular = remember(isDark, isPureGlass) {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = if (isDark) 0.11f else (if (isPureGlass) 0.12f else 0.14f)),
                Color.White.copy(alpha = 0.04f),
                Color.Transparent
            ),
            start = Offset.Zero,
            end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
        )
    }
    val activeAccent = if (isDark) Color(0xFF7DD3FC) else Color(0xFF007AFF)
    val restingPillBrush = remember(isDark, activeAccent, isPureGlass) {
        Brush.linearGradient(
            colors = if (isDark) {
                listOf(
                    Color.White.copy(alpha = if (isPureGlass) 0.15f else 0.18f),
                    activeAccent.copy(alpha = 0.14f),
                    Color.White.copy(alpha = 0.05f)
                )
            } else {
                listOf(
                    Color.White.copy(alpha = if (isPureGlass) 0.28f else 0.34f),
                    activeAccent.copy(alpha = 0.10f),
                    Color.White.copy(alpha = 0.12f)
                )
            },
            start = Offset.Zero,
            end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
        )
    }
    val restingPillRim = remember(isDark, isPureGlass) {
        prismGlassRimBrush(
            isDark = isDark,
            isPureGlass = isPureGlass,
            topLeftAlpha = if (isDark) 0.24f else 0.26f
        )
    }
    val inactiveColor = if (isDark) Color(0xE0F1F5F9) else Color(0xFF1E293B)
    val barRimBrush = remember(isDark, isPureGlass) {
        prismGlassRimBrush(
            isDark = isDark,
            isPureGlass = isPureGlass,
            topLeftAlpha = if (isDark) 0.36f else 0.38f
        )
    }

    BoxWithConstraints(
        modifier = modifier
            .widthIn(max = 460.dp)
            .fillMaxWidth()
            .padding(horizontal = 18.dp)
            .height(dockHeight)
    ) {
        val totalW = maxWidth
        val expandedBarW = if (showSearchOrb) (totalW - dockHeight - orbGap).coerceAtLeast(dockHeight) else totalW
        val barWidthDp = dockHeight + (expandedBarW - dockHeight) * (1f - collapseAnim)
        val expandedContentAlpha = (1f - collapseAnim * 1.6f).coerceIn(0f, 1f)
        val collapsedIconAlpha = ((collapseAnim - 0.38f) / 0.62f).coerceIn(0f, 1f)

        // 4-tab capsule (left-aligned when collapsing into a 56dp orb)
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .width(barWidthDp)
                .height(dockHeight)
                .graphicsLayer {
                    val p = pressProgress.value
                    translationX = rubberTx.value
                    translationY = rubberTy.value
                    scaleX = 1f + 0.025f * p
                    scaleY = 1f + 0.025f * p
                }
                .pointerInput(tabCount, tabWidthPx, innerPadPx) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        if (currentCollapsed) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            scope.launch { pressProgress.animateTo(1f, PrismSprings.Press) }
                            while (true) {
                                val event = awaitPointerEvent()
                                val ch = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!ch.pressed) {
                                    ch.consume()
                                    break
                                }
                            }
                            scope.launch {
                                pressProgress.animateTo(0f, PrismSprings.Bouncy)
                            }
                            currentOnExpand()
                            return@awaitEachGesture
                        }

                        if (tabWidthPx <= 0f) return@awaitEachGesture
                        isPressed = true
                        val localDownX = (down.position.x - innerPadPx).coerceIn(0f, innerWidthPx)
                        val downY = down.position.y
                        lastTouchX = localDownX
                        val maxOffset = (tabCount - 1) * tabWidthPx

                        scope.launch {
                            // 按下：稍带冲劲地「吃进去」
                            pressProgress.animateTo(
                                targetValue = 1f,
                                animationSpec = PrismSprings.Press
                            )
                        }

                        val downTarget = (localDownX - tabWidthPx / 2f).coerceIn(0f, maxOffset)
                        scope.launch {
                            dragOffsetPx.animateTo(
                                targetValue = downTarget,
                                animationSpec = PrismSprings.Interactive
                            )
                        }
                        val downIdx = (localDownX / tabWidthPx).toInt().coerceIn(0, tabCount - 1)
                        lastHapticIndex = downIdx
                        lastEventTime = down.uptimeMillis
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)

                        var currentX = localDownX
                        val touchSlopPx = viewConfiguration.touchSlop
                        var dragged = false

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                change.consume()
                                break
                            }
                            val newX = change.position.x - innerPadPx
                            val dx = newX - lastTouchX
                            val dy = change.position.y - downY
                            val dtMs = (change.uptimeMillis - lastEventTime).coerceAtLeast(1L)
                            lastTouchX = newX
                            lastEventTime = change.uptimeMillis
                            currentX = newX
                            if (abs(currentX - localDownX) > touchSlopPx || abs(dy) > touchSlopPx) {
                                dragged = true
                                change.consume()
                            }

                            val raw = currentX - tabWidthPx / 2f
                            val damped = when {
                                raw < 0f -> raw * 0.22f
                                raw > maxOffset -> maxOffset + (raw - maxOffset) * 0.22f
                                else -> raw
                            }
                            val pullX = when {
                                raw < 0f -> (raw * 0.14f).coerceAtLeast(-16f)
                                raw > maxOffset -> ((raw - maxOffset) * 0.14f).coerceAtMost(16f)
                                else -> 0f
                            }
                            val pullY = (dy * 0.14f).coerceIn(-14f, 10f)
                            // 速度驱动的果冻形变：手指划得越快，透镜沿拖动方向拉得越长、垂直方向压得越扁（上限 +16% / -10%）
                            val vx = dx / dtMs * 1000f
                            val stretchTarget = (abs(vx) / 5200f).coerceIn(0f, 0.16f)
                            // anchor：透镜中心朝手指方向轻偏，像被手指「拽着走」
                            val lensCenterX = dragOffsetPx.value + tabWidthPx / 2f
                            val anchorTarget = ((currentX - lensCenterX) * 0.10f).coerceIn(-6f, 6f)
                            // 全部用 Interactive 弹簧 + 速度保留追踪（animateTo 默认以当前速度为初速），拖动不再生硬 snapTo
                            scope.launch { dragOffsetPx.animateTo(damped, PrismSprings.Interactive) }
                            scope.launch { velocityStretch.animateTo(stretchTarget, PrismSprings.Interactive) }
                            scope.launch { rubberTx.animateTo(pullX, PrismSprings.Interactive) }
                            scope.launch { rubberTy.animateTo(pullY, PrismSprings.Interactive) }
                            scope.launch { anchorTx.animateTo(anchorTarget, PrismSprings.Interactive) }

                            val hoverIdx = (currentX / tabWidthPx).toInt().coerceIn(0, tabCount - 1)
                            if (hoverIdx != lastHapticIndex) {
                                lastHapticIndex = hoverIdx
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        }

                        isPressed = false
                        val targetIndex = (currentX / tabWidthPx).toInt().coerceIn(0, tabCount - 1)

                        // 松手：带着当前拖动速度切到更软的弹簧 → 果冻回弹过冲（velocityStretch 会先冲成负数=反向压扁再回正）
                        scope.launch {
                            velocityStretch.animateTo(
                                targetValue = 0f,
                                animationSpec = spring(dampingRatio = 0.52f, stiffness = 335f)
                            )
                        }
                        scope.launch {
                            anchorTx.animateTo(0f, PrismSprings.Bouncy)
                        }
                        scope.launch {
                            rubberTx.animateTo(0f, PrismSprings.Bouncy)
                        }
                        scope.launch {
                            rubberTy.animateTo(0f, PrismSprings.Bouncy)
                        }
                        scope.launch {
                            dragOffsetPx.animateTo(
                                targetValue = targetIndex * tabWidthPx,
                                animationSpec = spring(dampingRatio = 0.68f, stiffness = 780f)
                            )
                        }
                        scope.launch {
                            pressProgress.animateTo(
                                targetValue = 0f,
                                animationSpec = PrismSprings.Bouncy
                            )
                        }
                        if (targetIndex != currentSelectedIndex) {
                            currentOnSelectTab(tabs[targetIndex])
                        }
                    }
                }
        ) {
            val showLens = enableLiquidGlass && !collapsed && collapseAnim < 0.1f && tabWidthPx > 0f
            // LAYER 1: frosted pill + tabs row
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (showLens) Modifier.layerBackdrop(barWithTabsBackdrop) else Modifier)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            if (enableLiquidGlass) {
                                Modifier.drawBackdrop(
                                    backdrop = backdrop,
                                    shape = { CircleShape },
                                    effects = {
                                        vibrancy()
                                        if (optics.controlBlur > 0) blur(optics.controlBlur.dp.toPx())
                                        if (optics.lens > 0f) lens(
                                            refractionHeight = 10.dp.toPx(),
                                            refractionAmount = 12.dp.toPx() * optics.lens,
                                            depthEffect = true,
                                            chromaticAberration = false
                                        )
                                    },
                                    highlight = { Highlight(alpha = optics.light) },
                                    shadow = { Shadow(radius = 18.dp, alpha = if (isDark) 0.18f else 0.08f) },
                                    onDrawSurface = {
                                        drawRect(frostedTint)
                                        drawRect(dockInnerSpecular)
                                    }
                                )
                            } else {
                                Modifier
                                    .clip(CircleShape)
                                    .background(if (isDark) Color(0xEC161B28) else Color(0xF2F7F9FC))
                            }
                        )
                        .border(0.65.dp, barRimBrush, CircleShape)
                        .padding(4.dp)
                        .onSizeChanged { sz ->
                            val w = sz.width.toFloat()
                            if (collapseAnim < 0.05f && w > 0f && abs(w - innerWidthPx) > 0.5f) {
                                innerWidthPx = w
                                val tw = w / tabCount
                                scope.launch { dragOffsetPx.snapTo(selectedIndex * tw) }
                            }
                        }
                ) {
                    if (expandedContentAlpha > 0.01f) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer { alpha = expandedContentAlpha }
                        ) {
                            // 仅降级模式（关闭液态玻璃）用高光药丸当选中态；正常模式下由 LAYER 2 常驻的折射「选中透镜」负责。
                            if (!enableLiquidGlass && tabWidthPx > 0f) {
                                Box(
                                    modifier = Modifier
                                        .width(tabWidthDp)
                                        .fillMaxHeight()
                                        .graphicsLayer {
                                            val p = pressProgress.value
                                            val stretch = velocityStretch.value
                                            translationX = dragOffsetPx.value
                                            scaleX = 1f + stretch
                                            scaleY = 1f - stretch * 0.65f
                                            alpha = (1f - p * 0.62f).coerceIn(0f, 1f)
                                        }
                                        .clip(CircleShape)
                                        .background(restingPillBrush)
                                        .border(0.55.dp, restingPillRim, CircleShape)
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxSize(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                tabs.forEachIndexed { idx, tab ->
                                    val isActive = idx == activeVisualIndex
                                    val tint by animateColorAsState(
                                        targetValue = if (isActive) activeAccent else inactiveColor,
                                        animationSpec = spring<Color>(dampingRatio = 0.80f, stiffness = 420f),
                                        label = "tabTint"
                                    )
                                    // 选中瞬间图标先「弹一下」再回弹（果冻感）
                                    val iconBounce = remember { Animatable(1f) }
                                    LaunchedEffect(isActive) {
                                        if (isActive) {
                                            iconBounce.animateTo(1.13f, PrismSprings.Press)
                                            iconBounce.animateTo(1f, PrismSprings.Bouncy)
                                        } else {
                                            iconBounce.animateTo(1f, PrismSprings.Smooth)
                                        }
                                    }
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight(),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = tab.icon,
                                            contentDescription = tab.label,
                                            tint = tint,
                                            modifier = Modifier
                                                .size(23.dp)
                                                .graphicsLayer {
                                                    scaleX = iconBounce.value
                                                    scaleY = iconBounce.value
                                                }
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = tab.label,
                                            lineHeight = 12.sp,
                                            color = tint,
                                            fontSize = 10.5.sp,
                                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Collapsed 56dp orb icon
                    if (collapsedIconAlpha > 0.01f) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    alpha = collapsedIconAlpha
                                    scaleX = 0.8f + 0.2f * collapsedIconAlpha
                                    scaleY = 0.8f + 0.2f * collapsedIconAlpha
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = selectedTab.icon,
                                contentDescription = selectedTab.label,
                                tint = activeAccent,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                }
            }

            // LAYER 2: 常驻「选中透镜」—— 选中 Tab 上始终浮着一枚真实折射的液态玻璃透镜，切换/拖动时带果冻形变滑移
            if (showLens) {
                val dropletRim = remember(isDark) {
                    Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (isDark) 0.56f else 0.60f),
                            Color.White.copy(alpha = 0.16f),
                            Color(0xFF38BDF8).copy(alpha = 0.30f),
                            Color.White.copy(alpha = 0.34f)
                        )
                    )
                }
                Box(
                    modifier = Modifier
                        .zIndex(10f)
                        .padding(4.dp)
                        .width(tabWidthDp)
                        .fillMaxHeight()
                        .drawBackdrop(
                            backdrop = barWithTabsBackdrop,
                            shape = { CircleShape },
                            effects = {
                                vibrancy()
                                val p = pressProgress.value
                                if (optics.lens > 0f) lens(
                                    refractionHeight = (6f + 3f * p).dp.toPx(),
                                    refractionAmount = (8f + 6f * p).dp.toPx() * optics.lens,
                                    depthEffect = false,
                                    // 静止时保持图标文字清晰；一按住/拖动才亮出色散棱边
                                    chromaticAberration = p > 0.02f
                                )
                            },
                            highlight = { Highlight(alpha = optics.light) },
                            shadow = { Shadow(radius = 12.dp, alpha = if (pressProgress.value > 0.05f) 0.22f else 0.14f) },
                            layerBlock = {
                                // 静止：严丝合缝停在选中 Tab 上；按住：略膨胀；拖动：速度驱动拉长/压扁 + anchor 朝手指偏移
                                val p = pressProgress.value
                                val stretch = velocityStretch.value
                                translationX = dragOffsetPx.value + anchorTx.value
                                translationY = rubberTy.value * 0.12f
                                transformOrigin = TransformOrigin.Center
                                scaleX = (1.045f + 0.095f * p + stretch).coerceAtMost(1.24f)
                                scaleY = (1.10f + 0.14f * p - stretch * 0.62f).coerceAtLeast(0.90f)
                                alpha = 1f
                            },
                            onDrawSurface = {
                                val p = pressProgress.value
                                drawRect(
                                    Brush.radialGradient(
                                        colors = listOf(
                                            Color.White.copy(alpha = 0.10f + 0.16f * p),
                                            activeAccent.copy(alpha = 0.05f + 0.06f * p),
                                            Color.Transparent
                                        )
                                    )
                                )
                            }
                        )
                        .border(0.50.dp, dropletRim, CircleShape)
                )
            }
        }

        // Detached 56dp Liquid Glass Search Orb (stays anchored on the right, subtly echoes rubber pull!)
        if (showSearchOrb) {
            val orbPress = remember { Animatable(0f) }
            // 56dp 搜索球同款固定像素膨胀（+12dp ≈ 1.21x）
            val orbGrowthPx = with(density) { 12.dp.toPx() }
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .size(dockHeight)
                    .graphicsLayer {
                        // 搜索球同款液态膨胀果冻：按下胀开 → 松手回缩一下 → 弹回原位
                        val s = PrismSprings.liquidButtonScale(orbPress.value, maxOf(size.width, size.height), orbGrowthPx) + 0.02f * pressProgress.value
                        scaleX = s
                        scaleY = s
                        translationY = rubberTy.value * 0.45f
                        translationX = rubberTx.value * 0.35f
                    }
                    .then(
                        if (enableLiquidGlass) {
                            Modifier.drawBackdrop(
                                backdrop = backdrop,
                                shape = { CircleShape },
                                effects = {
                                    vibrancy()
                                    if (optics.controlBlur > 0) blur(optics.controlBlur.dp.toPx())
                                    if (optics.lens > 0f) lens(
                                        refractionHeight = (10f + 5f * orbPress.value).dp.toPx(),
                                        refractionAmount = (18f + 10f * orbPress.value).dp.toPx() * optics.lens,
                                        depthEffect = true,
                                        chromaticAberration = orbPress.value > 0.1f
                                    )
                                },
                                highlight = { Highlight(alpha = optics.light) },
                                shadow = { Shadow(radius = 18.dp, alpha = if (isDark) 0.20f else 0.08f) },
                                onDrawSurface = {
                                    drawRect(frostedTint)
                                    drawRect(dockInnerSpecular)
                                }
                            )
                        } else {
                            Modifier
                                .clip(CircleShape)
                                .background(if (isDark) Color(0xEC161B28) else Color(0xF2F7F9FC))
                        }
                    )
                    .border(0.65.dp, barRimBrush, CircleShape)
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            scope.launch {
                                orbPress.animateTo(1f, PrismSprings.PressExpand)
                            }
                            while (true) {
                                val event = awaitPointerEvent()
                                val ch = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!ch.pressed) break
                            }
                            scope.launch {
                                orbPress.animateTo(0f, PrismSprings.JellyOut)
                            }
                            onSearchClick()
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "搜索",
                    tint = if (isDark) Color.White else Color(0xFF111827),
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

internal val LocalChipBackground = compositionLocalOf<LayerBackdrop?> { null }

@Composable
fun GlassChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = PrismColors.AccentBlue
) {
    val isDark = LocalIsDarkTheme.current
    val isPureGlass = LocalVisualStyle.current == VisualStyle.PURE_GLASS
    val interactionSource = remember { MutableInteractionSource() }
    val shape = CircleShape
    val bg = when {
        !isDark && selected -> Color(0xFF18181B)
        !isDark && !selected -> Color(0xFF18181B).copy(alpha = 0.085f)
        isDark && selected -> Color.White.copy(alpha = 0.24f)
        else -> PrismGlassTint.control(true, isPureGlass)
    }
    val textColor = when {
        !isDark && selected -> Color.White
        !isDark && !selected -> Color(0xFF1F2937)
        isDark && selected -> Color.White
        else -> PrismColors.TextSecondary
    }
    val chipBorderAlpha = when {
        !isDark && selected -> 0.14f
        !isDark && !selected -> 0.34f
        isDark && selected -> 0.44f
        else -> 0.26f
    }

    LiquidGlassSurface(
        backdrop = LocalChipBackground.current, shape = shape, tintColor = bg,
        tier = GlassMaterialTier.CLEAR_LIQUID, refractionHeight = 5.dp, refractionAmount = 7.dp,
        borderAlpha = chipBorderAlpha,
        modifier = modifier
            .liquidSwellPress(interactionSource, growth = 7.dp)
            .clip(shape)
            .pointerInput(onClick) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val press = androidx.compose.foundation.interaction.PressInteraction.Press(down.position)
                    interactionSource.tryEmit(press)
                    var cancelled = false
                    while (true) {
                        val event = awaitPointerEvent()
                        val ch = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!ch.pressed) {
                            ch.consume()
                            break
                        }
                        if (ch.position.x < -20f || ch.position.y < -20f || ch.position.x > size.width + 20f || ch.position.y > size.height + 20f) {
                            cancelled = true
                        }
                    }
                    interactionSource.tryEmit(
                        if (cancelled) androidx.compose.foundation.interaction.PressInteraction.Cancel(press)
                        else androidx.compose.foundation.interaction.PressInteraction.Release(press)
                    )
                    if (!cancelled) onClick()
                }
            }
    ) {
        Text(
            modifier = Modifier.align(Alignment.Center).padding(horizontal = 12.dp, vertical = 7.dp),
            text = text,
            color = textColor,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1
        )
    }
}

@Composable
fun CapabilityBadge(
    label: String,
    supported: Boolean?,
    modifier: Modifier = Modifier,
    falseLabel: String = "缺失"
) {
    val isDark = LocalIsDarkTheme.current
    val (color, lightTextColor, statusText) = when (supported) {
        true -> Triple(PrismColors.Success, Color(0xFF047857), "支持")
        false -> if (falseLabel == "缺失") {
            Triple(PrismColors.Danger, Color(0xFFB91C1C), falseLabel)
        } else {
            Triple(Color(0xFF64748B), Color(0xFF475569), falseLabel)
        }
        null -> Triple(PrismColors.Warning, Color(0xFFB45309), "探测中")
    }
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(color.copy(alpha = if (isDark) 0.16f else 0.14f))
            .border(0.75.dp, color.copy(alpha = if (isDark) 0.50f else 0.55f), CircleShape)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(if (isDark) color else lightTextColor)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = "$label · $statusText",
            color = if (isDark) Color.White else lightTextColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
    }
}

/**
 * 棱镜旗舰级光轨加载动效：冰蓝流光双环轨道 + 柔和拖尾光点，下方可选粗体实时网速读数。
 * 纯 Canvas 驱动、零重组，在亮/暗封面与视频画面上均清晰精致。
 */
@Composable
fun PrismLoadingIndicator(
    modifier: Modifier = Modifier,
    speedText: String = "",
    showSpeedLabel: Boolean = true
) {
    val transition = rememberInfiniteTransition(label = "prismOrbitalLoader")
    val outerAngle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1080, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "prismOuterAngle"
    )
    val innerAngle by transition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1680, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "prismInnerAngle"
    )
    val pulse by transition.animateFloat(
        initialValue = 0.72f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "prismCorePulse"
    )

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Canvas(modifier = Modifier.size(64.dp)) {
            val center = Offset(size.width * 0.5f, size.height * 0.5f)
            val haloR = size.minDimension * 0.52f
            // 极柔径向暗晕托底，确保亮色海报/白底动画画面下光环依然清晰
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.Black.copy(alpha = 0.34f), Color.Transparent),
                    center = center,
                    radius = haloR
                ),
                radius = haloR,
                center = center
            )

            val outerR = 21.dp.toPx()
            val outerStroke = 3.2.dp.toPx()
            val outerTopLeft = Offset(center.x - outerR, center.y - outerR)
            val outerSize = Size(outerR * 2f, outerR * 2f)

            // 玻璃底轨圆环
            drawCircle(
                color = Color.White.copy(alpha = 0.14f),
                radius = outerR,
                center = center,
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = outerStroke)
            )

            // 主光轨旋转扫光弧（冰青 → 纯白流光渐变）
            rotate(degrees = outerAngle, pivot = center) {
                drawArc(
                    brush = Brush.sweepGradient(
                        0.00f to Color.Transparent,
                        0.18f to Color(0x447DD3FC),
                        0.52f to Color(0xCC7DD3FC),
                        0.72f to Color.White,
                        0.76f to Color.Transparent,
                        center = center
                    ),
                    startAngle = 0f,
                    sweepAngle = 270f,
                    useCenter = false,
                    topLeft = outerTopLeft,
                    size = outerSize,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(
                        width = outerStroke,
                        cap = androidx.compose.ui.graphics.StrokeCap.Round
                    )
                )
                // 弧首高光彗星头（位于 270° = 12 点方向）
                val headCenter = Offset(center.x, center.y - outerR)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = 0.85f * pulse), Color(0x557DD3FC), Color.Transparent),
                        center = headCenter,
                        radius = 7.5.dp.toPx()
                    ),
                    radius = 7.5.dp.toPx(),
                    center = headCenter
                )
                drawCircle(
                    color = Color.White,
                    radius = 2.1.dp.toPx(),
                    center = headCenter
                )
            }

            // 反向内环棱镜微光弧，增加层次感与精致度
            val innerR = 13.5.dp.toPx()
            val innerStroke = 1.9.dp.toPx()
            rotate(degrees = innerAngle, pivot = center) {
                drawArc(
                    brush = Brush.sweepGradient(
                        0.00f to Color.Transparent,
                        0.32f to Color(0x88BAE6FD),
                        0.50f to Color.White.copy(alpha = 0.72f),
                        0.55f to Color.Transparent,
                        center = center
                    ),
                    startAngle = 0f,
                    sweepAngle = 190f,
                    useCenter = false,
                    topLeft = Offset(center.x - innerR, center.y - innerR),
                    size = Size(innerR * 2f, innerR * 2f),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(
                        width = innerStroke,
                        cap = androidx.compose.ui.graphics.StrokeCap.Round
                    )
                )
            }
        }

        if (showSpeedLabel) {
            val label = speedText.ifBlank { "0 KB/s" }
            Text(
                text = label,
                color = Color.White.copy(alpha = 0.94f),
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.3.sp,
                style = androidx.compose.ui.text.TextStyle(
                    fontFeatureSettings = "tnum",
                    shadow = androidx.compose.ui.graphics.Shadow(
                        color = Color.Black.copy(alpha = 0.62f),
                        offset = Offset(0f, 1.5f),
                        blurRadius = 6f
                    )
                )
            )
        }
    }
}

/**
 * 精致横置胶囊电池图标（适配播放器右上角 HUD，比例清晰、支持充电绿/低电红状态）。
 */
@Composable
fun PrismBatteryIcon(
    level: Int,
    isCharging: Boolean = false,
    tint: Color = Color.White.copy(alpha = 0.86f),
    modifier: Modifier = Modifier
) {
    val pct = level.coerceIn(0, 100) / 100f
    val fillColor = when {
        isCharging -> Color(0xFF4ADE80)
        level in 0..15 -> Color(0xFFF87171)
        else -> tint
    }
    Canvas(modifier = modifier.size(width = 24.dp, height = 13.dp)) {
        val strokePx = 1.3.dp.toPx()
        val capWidth = 2.2.dp.toPx()
        val capGap = 1.4.dp.toPx()
        val bodyWidth = size.width - capWidth - capGap
        val bodyHeight = size.height
        val corner = 3.2.dp.toPx()

        // 电池外框
        drawRoundRect(
            color = tint.copy(alpha = tint.alpha * 0.88f),
            topLeft = Offset(strokePx * 0.5f, strokePx * 0.5f),
            size = Size(bodyWidth - strokePx, bodyHeight - strokePx),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(corner, corner),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = strokePx)
        )

        // 右侧电极帽
        val capH = bodyHeight * 0.44f
        drawRoundRect(
            color = tint.copy(alpha = tint.alpha * 0.85f),
            topLeft = Offset(bodyWidth + capGap, (bodyHeight - capH) * 0.5f),
            size = Size(capWidth, capH),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(1.2.dp.toPx(), 1.2.dp.toPx())
        )

        // 内部电量填充条
        val pad = strokePx + 1.3.dp.toPx()
        val innerMaxW = (bodyWidth - pad * 2f).coerceAtLeast(1f)
        val innerH = (bodyHeight - pad * 2f).coerceAtLeast(1f)
        val fillW = (innerMaxW * pct).coerceAtLeast(if (level > 0) 2.dp.toPx() else 0f)
        if (fillW > 0f) {
            drawRoundRect(
                color = fillColor,
                topLeft = Offset(pad, pad),
                size = Size(fillW, innerH),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(1.6.dp.toPx(), 1.6.dp.toPx())
            )
        }
    }
}

internal val PrismRailWidth = 80.dp

/**
 * 平板与大屏左侧悬浮液态玻璃导航栏（Navigation Rail）：
 * 与手机端 PrismBottomDock 共用 PrismTab（首页、观看、媒体库、设置）与液态玻璃视觉语言，
 * 释放宽屏纵向空间，并保留全局搜索球入口。
 */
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
    val showLabels = LocalDensity.current.fontScale <= 1.4f
    val palette = LocalGlobalAmbientPalette.current
    val tint = (palette?.primaryGlow ?: accent).copy(alpha = 0.12f)
    val backdrop = rememberLayerBackdrop()
    Box(modifier.width(PrismRailWidth).fillMaxHeight(), contentAlignment = Alignment.Center) {
        // Only the rail needs a backdrop. Avoid recording the entire tablet window.
        Box(Modifier.matchParentSize().glassSource(backdrop)
            .background(Brush.verticalGradient(listOf(Color.Transparent, tint, Color.Transparent))))
        Column(
            modifier = Modifier.statusBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            LiquidGlassSurface(backdrop = backdrop, shape = RoundedCornerShape(34.dp)) {
                Column(
                    modifier = Modifier.selectableGroup().padding(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    PrismTab.entries.forEach { tab ->
                        val selected = tab == selectedTab
                        val color = if (selected) accent else foreground
                        Column(
                            modifier = Modifier.size(56.dp).clip(CircleShape)
                                .background(if (selected) accent.copy(alpha = 0.15f) else Color.Transparent)
                                .selectable(selected, role = Role.Tab, onClick = { onSelectTab(tab) }),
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
            if (showSearchOrb) {
                LiquidGlassCircleButton(onClick = onSearchClick, backdrop = backdrop, size = 52.dp) {
                    Icon(Icons.Rounded.Search, "搜索", tint = foreground)
                }
            }
        }
    }
}
