package com.prism.player.ui.screens

import java.net.URLDecoder
import kotlin.math.roundToInt

/** All dimensions are in dp, with a shared inset for the hero and scrolling rows. */
internal class TabletDetailLayout(width: Int) {
    val margin = (width * 0.038f).roundToInt().coerceIn(28, 64)
    val gap = 14
    private val content = width - margin * 2
    val episodeWidth = (content * 0.25f).roundToInt().coerceIn(244, 296)
    val episodeCenterOffset = ((content - episodeWidth) / 2).coerceAtLeast(0)
    private val peopleColumns = ((content + gap) / 158f).roundToInt().coerceAtLeast(1)
    val personSize = (content + gap) / peopleColumns - gap
    val panelWidth = (content * 0.36f).roundToInt().coerceIn(276, 408)
    val posterWidth = ((content + gap) / ((content + gap) / 182f).roundToInt().coerceAtLeast(1) - gap)
        .coerceIn(144, 184)
}

private val encodedBytes = Regex("(?:%[0-9a-fA-F]{2})+")

internal fun versionFileName(path: String?, fallback: String): String {
    val raw = path?.takeIf { it.isNotBlank() } ?: fallback
    val file = raw.substringBefore('?').substringBefore('#').trimEnd('/', '\\')
    // Decode path escapes only. A literal '+' in a release name is not a form space.
    val decoded = encodedBytes.replace(file) { URLDecoder.decode(it.value, "UTF-8") }
    return decoded.substringAfterLast('/').substringAfterLast('\\').trim().ifBlank { "默认版本" }
}

private val episodeNumber = Regex("""第\s*[0-9０-９]+\s*[集话話]""")

/** Keep the episode marker intact when a long display name wraps. Never change the path used to play it. */
internal fun keepEpisodeNumberTogether(text: String): String = episodeNumber.replace(text) { match ->
    match.value.filterNot { it.isWhitespace() }.toList().joinToString("\u2060")
}
