package com.prism.player.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration

val LocalTabletModeEnabled = compositionLocalOf { false }

enum class PrismWidthClass {
    COMPACT,
    MEDIUM,
    EXPANDED
}

@Immutable
data class PrismAdaptiveInfo(
    val widthClass: PrismWidthClass,
    val screenWidthDp: Int,
    val screenHeightDp: Int,
    val smallestWidthDp: Int,
    val tabletModeEnabled: Boolean = false
) {
    val isTabletDevice: Boolean get() = smallestWidthDp >= 600
    val isLandscape: Boolean get() = screenWidthDp > screenHeightDp
    val isTabletActive: Boolean get() = tabletModeEnabled && (screenWidthDp >= 600 || isTabletDevice)
    val isExpanded: Boolean get() = tabletModeEnabled && widthClass == PrismWidthClass.EXPANDED
    val useSplitPane: Boolean get() = tabletModeEnabled && screenWidthDp >= 840
}

@Composable
fun rememberPrismAdaptiveInfo(
    tabletModeEnabled: Boolean = LocalTabletModeEnabled.current
): PrismAdaptiveInfo {
    val config = LocalConfiguration.current
    val w = config.screenWidthDp
    val h = config.screenHeightDp
    val sw = config.smallestScreenWidthDp
    return remember(w, h, sw, tabletModeEnabled) {
        val widthClass = when {
            w >= 840 -> PrismWidthClass.EXPANDED
            w >= 600 -> PrismWidthClass.MEDIUM
            else -> PrismWidthClass.COMPACT
        }
        PrismAdaptiveInfo(
            widthClass = widthClass,
            screenWidthDp = w,
            screenHeightDp = h,
            smallestWidthDp = sw,
            tabletModeEnabled = tabletModeEnabled
        )
    }
}
