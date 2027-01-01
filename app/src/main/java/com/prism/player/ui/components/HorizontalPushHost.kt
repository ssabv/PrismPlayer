package com.prism.player.ui.components

import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

internal val LocalPredictiveBackEnabled = compositionLocalOf { true }

private val PushEmphasizedEasing = CubicBezierEasing(0.22f, 1.0f, 0.36f, 1.0f)

// Count overlapping slides so the whole tablet window resumes glass only after the last one.
internal val LocalTabletSlides = compositionLocalOf<MutableIntState?> { null }

/** Foreground and parent share one progress value including predictive back. */
@Composable
fun HorizontalPushHost(
    visible: Boolean,
    onDismissFinished: () -> Unit,
    modifier: Modifier = Modifier,
    backEnabled: Boolean = true,
    durationMs: Int = 320,
    parent: PushParent? = null,
    onEntered: () -> Unit = {},
    content: @Composable (requestClose: () -> Unit) -> Unit
) {
    val scope = rememberCoroutineScope()
    val bgColor = MaterialTheme.colorScheme.background
    val latestDismiss by rememberUpdatedState(onDismissFinished)

    var isRendered by remember { mutableStateOf(visible) }
    var isClosing by remember { mutableStateOf(false) }

    val slideProgress = remember { Animatable(0f) } // 0 = offscreen right, 1 = onscreen
    val backProgress = remember { Animatable(0f) }

    LaunchedEffect(visible) {
        if (visible) {
            isClosing = false
            isRendered = true
            backProgress.snapTo(0f)
            slideProgress.snapTo(0f)
            slideProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = durationMs.coerceIn(160, 1000),
                    easing = PushEmphasizedEasing
                )
            )
            onEntered()
        } else if (isRendered && !isClosing) {
            isClosing = true
            slideProgress.animateTo(
                targetValue = 0f,
                animationSpec = tween(
                    durationMillis = durationMs.coerceIn(160, 1000),
                    easing = FastOutSlowInEasing
                )
            )
            backProgress.snapTo(0f)
            isRendered = false
            isClosing = false
        }
    }

    val performClose: () -> Unit = {
        if (!isClosing && isRendered) {
            isClosing = true
            scope.launch {
                try {
                    slideProgress.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(
                            durationMillis = durationMs.coerceIn(160, 1000),
                            easing = FastOutSlowInEasing
                        )
                    )
                } finally {
                    backProgress.snapTo(0f)
                    isRendered = false
                    isClosing = false
                    latestDismiss()
                }
            }
        }
    }

    if (!isRendered) return

    val slides = LocalTabletSlides.current
    if (slides != null) {
        val moving by remember {
            derivedStateOf {
                isClosing || slideProgress.isRunning || slideProgress.value < 1f ||
                    backProgress.isRunning || backProgress.value > 0f
            }
        }
        if (moving) {
            DisposableEffect(slides) {
                slides.intValue++
                onDispose { slides.intValue-- }
            }
        }
    }

    BackHandler(enabled = backEnabled && isClosing) { /* keep back on the outgoing page */ }
    val predictive = LocalPredictiveBackEnabled.current
    val canClose = visible && backEnabled && !isClosing
    BackHandler(enabled = canClose && !predictive, onBack = performClose)
    PredictiveBackHandler(enabled = canClose && predictive) { progressFlow ->
        try {
            progressFlow.collect { ev ->
                backProgress.snapTo(ev.progress.coerceIn(0f, 1f))
            }
            performClose()
        } catch (_: CancellationException) {
            backProgress.animateTo(
                targetValue = 0f,
                animationSpec = spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow)
            )
        }
    }

    DisposableEffect(parent) {
        val offset = { slideProgress.value.coerceIn(0f, 1f) * (1f - backProgress.value.coerceIn(0f, 1f)) }
        parent?.fraction = offset
        onDispose { if (parent != null && parent.fraction === offset) parent.fraction = null }
    }
    Box(modifier = modifier.fillMaxSize().graphicsLayer {
        val progress = slideProgress.value.coerceIn(0f, 1f) * (1f - backProgress.value.coerceIn(0f, 1f))
        translationX = size.width * (1f - progress)
    }.background(bgColor)) {
        content(performClose)
    }
}

class PushParent {
    internal var fraction by mutableStateOf<(() -> Float)?>(null)
    internal val covered by derivedStateOf { fraction?.invoke() == 1f }
    val modifier: Modifier get() = Modifier.graphicsLayer {
        translationX = -size.width * (fraction?.invoke() ?: 0f)
    }
}
