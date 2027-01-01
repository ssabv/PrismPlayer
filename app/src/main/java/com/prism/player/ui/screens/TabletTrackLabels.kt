package com.prism.player.ui.screens

import com.prism.player.core.player.InitialTracks
import com.prism.player.core.player.TrackChoice
import com.prism.player.core.player.TrackMatchingLogic
import com.prism.player.core.server.MediaStreamDetail
import com.prism.player.core.settings.SeriesTrackPreference
import java.util.Locale

// Presentation only. Never send the localized labels or a guessed index to either engine.
internal fun MediaStreamDetail.languageName(): String {
    val tag = sequenceOf(language, displayLanguage)
        .filterNotNull().map { it.trim().lowercase(Locale.ROOT) }
        .firstOrNull { TrackMatchingLogic.normalizeLanguage(it).isNotEmpty() }.orEmpty()
    val text = "$tag ${displayLanguage.orEmpty()} $displayTitle ${title.orEmpty()}".lowercase(Locale.ROOT)
    val base = when (tag.replace('_', '-')) {
        "zh-cn", "zh-hans", "zh-hans-cn", "chs" -> "简体中文"
        "zh-tw", "zh-hant", "zh-hant-tw", "cht" -> "繁体中文"
        "yue", "yue-hk", "cantonese" -> "粤语"
        else -> when (TrackMatchingLogic.normalizeLanguage(tag)) {
            "zh", "chinese" -> when {
                "粤语" in text || "粵語" in text || "cantonese" in text -> "粤语"
                "简体" in text || "简中" in text || "simplified" in text -> "简体中文"
                "繁体" in text || "繁中" in text || "traditional" in text -> "繁体中文"
                else -> "中文"
            }
            "en", "english" -> "英文"
            "ja", "japanese" -> "日语"
            "ko", "korean" -> "韩语"
            "fr", "french" -> "法语"
            "de", "german" -> "德语"
            "es", "spanish" -> "西班牙语"
            "it", "italian" -> "意大利语"
            "ru", "russian" -> "俄语"
            else -> null
        }
    }
    return base ?: when {
        "chinese" in text || "中文" in text || "国语" in text || "中英" in text -> "中文"
        "english" in text || "英语" in text || "英文" in text -> "英文"
        "japanese" in text || "日语" in text -> "日语"
        "korean" in text || "韩语" in text -> "韩语"
        "简体" in text || "简中" in text || "simplified" in text -> "简体中文"
        "繁体" in text || "繁中" in text || "traditional" in text -> "繁体中文"
        "粤语" in text || "粵語" in text || "cantonese" in text -> "粤语"
        else -> Locale.forLanguageTag(TrackMatchingLogic.normalizeLanguage(tag))
            .getDisplayLanguage(Locale.SIMPLIFIED_CHINESE).ifBlank { tag.ifBlank { "未标注语言" } }
    }
}

internal fun MediaStreamDetail.trackLabel(): String {
    val language = languageName()
    val info = displayTitle.trim().takeUnless {
        it.isBlank() || it == "Audio" || it == "Subtitle" || it == "自动" || it.equals("auto", true)
    } ?: listOfNotNull(title, codec, channels).joinToString(" ")
    return when {
        info.isBlank() -> language
        info.startsWith(language) -> info
        language == "英文" && info.startsWith("英语") -> "英文" + info.removePrefix("英语")
        else -> "$language · $info"
    }
}

// Use raw server metadata for preference matching, independently of the translated labels.
internal fun List<MediaStreamDetail>.preferredTrackIndex(
    saved: SeriesTrackPreference?,
    preference: String,
    subtitles: Boolean
): Int {
    if (isEmpty() || (subtitles && (saved?.subOff == true || preference == "off"))) return -1
    if (saved != null) {
        val candidates = mapIndexed { index, stream ->
            TrackMatchingLogic.TrackCandidate(
                index.toString(), stream.displayTitle, stream.title.orEmpty(),
                stream.language.orEmpty(), stream.codec.orEmpty()
            )
        }
        TrackMatchingLogic.matchTrack(
            candidates,
            if (subtitles) saved.subLang else saved.audioLang,
            if (subtitles) saved.subTitle else saved.audioTitle,
            if (subtitles) saved.subCodec else saved.audioCodec
        )?.let { return it.id.toInt() }
    }
    if (subtitles && preference != "auto") {
        val scores = map { TrackMatchingLogic.subtitlePreferenceScore(preference, it.language.orEmpty(), it.title.orEmpty()) }
        scores.indices.maxByOrNull { scores[it] }?.takeIf { scores[it] > 0 }?.let { return it }
    } else if (!subtitles) {
        val language = TrackMatchingLogic.normalizeLanguage(preference)
        if (language.isNotEmpty()) {
            val matches = indices.filter { TrackMatchingLogic.normalizeLanguage(get(it).language.orEmpty()) == language }
            matches.firstOrNull { get(it).isDefault }?.let { return it }
            matches.firstOrNull()?.let { return it }
        }
    }
    val default = indexOfFirst { it.isDefault }
    if (default >= 0) return default
    return if (subtitles) indexOfFirst { it.isForced } else 0
}

internal fun List<MediaStreamDetail>.availableSubtitles(
    embedded: Boolean,
    external: Boolean
): List<MediaStreamDetail> = filter {
    it.type.equals("Subtitle", true) && if (it.isExternal) external && it.serverIndex != null else embedded
}

internal fun List<MediaStreamDetail>.choiceAt(index: Int): TrackChoice? = getOrNull(index)?.let {
    TrackChoice(
        it.language.orEmpty(), it.title ?: it.displayTitle, it.codec.orEmpty(), index,
        count = count { stream -> !stream.isExternal },
        embeddedPosition = take(index).count { stream -> !stream.isExternal },
        externalIndex = if (it.isExternal) it.serverIndex else null
    )
}

// Both the panel checkmark and playback use this choice. An empty stream list
// can mean metadata is still loading, so do not turn that into an explicit off.
internal fun InitialTracks.withDefaultSubtitle(
    subtitles: List<MediaStreamDetail>,
    saved: SeriesTrackPreference?,
    preference: String
): InitialTracks {
    if (subtitle != null || subtitlesOff || subtitles.isEmpty()) return this
    val index = subtitles.preferredTrackIndex(saved, preference, subtitles = true)
    return copy(subtitle = subtitles.choiceAt(index), subtitlesOff = index < 0)
}
