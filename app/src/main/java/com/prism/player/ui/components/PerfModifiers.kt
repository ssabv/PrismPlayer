package com.prism.player.ui.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer

/**
 * 模块三：滚动/转场性能辅助。
 * Compose 中每个 graphicsLayer 节点都会形成独立的重绘边界（等价 Flutter RepaintBoundary），
 * 让滚动列表项各自栅格化，滚动时无需反复重绘整个页面。
 */
fun Modifier.repaintBoundary(): Modifier = this.graphicsLayer { }