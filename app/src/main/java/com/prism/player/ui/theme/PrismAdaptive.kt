package com.prism.player.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import com.prism.player.core.settings.TabletMode

val LocalTabletModeEnabled = compositionLocalOf { false }

internal fun TabletMode.enabledForWindow(width: Int, height: Int, smallestWidth: Int): Boolean = when (this) {
    TabletMode.ON -> true
    TabletMode.OFF -> false
    TabletMode.AUTO -> smallestWidth >= 600 || minOf(width, height) >= 600 || (width >= 840 && height >= 480)
}

@Composable
internal fun rememberTabletModeEnabled(mode: TabletMode): Boolean {
    val config = LocalConfiguration.current
    return mode.enabledForWindow(config.screenWidthDp, config.screenHeightDp, config.smallestScreenWidthDp)
}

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
    val isTabletActive: Boolean get() = tabletModeEnabled && screenWidthDp >= 600
    val isExpanded: Boolean get() = tabletModeEnabled && widthClass == PrismWidthClass.EXPANDED
    // 竖屏平板也保留侧栏。紧凑窗口和高度不足的分屏窗口沿用手机底栏。
    val useNavigationRail: Boolean get() = isTabletActive && screenHeightDp >= 480
    private val fitsTwoColumns: Boolean get() = isTabletActive && screenWidthDp >= 760 && screenHeightDp >= 480
    val useSplitPane: Boolean get() = fitsTwoColumns && (isExpanded || isLandscape)

    val episodeListColumns: Int get() = if (isTabletActive) 2 else 1
    /** Width in dp for the player's single row of 16:9 episode previews. */
    val playerEpisodeCardWidth: Int
        get() {
            if (!isTabletActive) return 156
            // Leave room for the header, captions and system bars in a short split window.
            val heightLimit = ((screenHeightDp - 180) * 16 / 9).coerceAtLeast(156)
            return (screenWidthDp / 4).coerceIn(244, 296).coerceAtMost(heightLimit)
        }

    /** Both poster grids have 16dp outer margins and 10dp gutters. */
    fun posterColumns(preferred: Int = 3): Int {
        val base = preferred.coerceIn(2, 4)
        return if (isTabletActive) ((screenWidthDp - 32 + 10) / (132 + 10)).coerceAtLeast(base) else base
    }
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
        prismAdaptiveInfo(w, h, sw, tabletModeEnabled)
    }
}

internal fun prismAdaptiveInfo(w: Int, h: Int, sw: Int, tabletModeEnabled: Boolean): PrismAdaptiveInfo =
    PrismAdaptiveInfo(
        widthClass = when {
            w >= 840 -> PrismWidthClass.EXPANDED
            w >= 600 -> PrismWidthClass.MEDIUM
            else -> PrismWidthClass.COMPACT
        },
        screenWidthDp = w,
        screenHeightDp = h,
        smallestWidthDp = sw,
        tabletModeEnabled = tabletModeEnabled
    )
