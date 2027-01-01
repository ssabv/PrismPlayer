package com.prism.player.core.player

/** Selections from a single detail-page launch. A null choice keeps normal player preferences. */
data class InitialTracks(
    val audio: TrackChoice? = null,
    val subtitle: TrackChoice? = null,
    val subtitlesOff: Boolean = false
)

data class TrackChoice(
    val language: String,
    val title: String,
    val codec: String,
    val position: Int,
    val count: Int,
    val embeddedPosition: Int = position,
    val externalIndex: Int? = null
) {
    fun resolve(tracks: List<TrackInfo>): TrackInfo? {
        if (externalIndex != null) return null
        val available = tracks.filterNot { it.isOff }
        val candidates = available.map {
            TrackMatchingLogic.TrackCandidate(it.id, it.title, it.rawTitle, it.language, it.codec)
        }
        val match = TrackMatchingLogic.matchTrack(candidates, language, title, codec)
        if (match != null) return available.firstOrNull { it.id == match.id }

        // Same-language duplicates can have identical metadata. Only use their order
        // if the engine exposed the complete set and the language tags agree.
        if (available.size != count) return null
        val byPosition = available.getOrNull(embeddedPosition) ?: return null
        val expected = TrackMatchingLogic.normalizeLanguage(language)
        val actual = TrackMatchingLogic.normalizeLanguage(byPosition.language)
        return byPosition.takeIf { expected.isEmpty() || actual.isEmpty() || actual == expected }
    }
}
