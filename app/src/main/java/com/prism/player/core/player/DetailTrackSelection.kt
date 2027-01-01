package com.prism.player.core.player

import com.prism.player.core.server.MediaStreamDetail

/** A choice belongs to this file only. Player track IDs are assigned after opening it. */
data class DetailTrackChoice(val stream: MediaStreamDetail, val ordinal: Int) {
    fun match(tracks: List<TrackInfo>): TrackInfo? {
        val available = tracks.filterNot { it.isOff }
        val candidates = available.map {
            TrackMatchingLogic.TrackCandidate(
                id = it.id, title = it.title, rawTitle = it.rawTitle,
                language = it.language, codec = it.codec, isOff = false
            )
        }
        val match = TrackMatchingLogic.matchTrack(
            candidates, stream.language.orEmpty(), stream.title.orEmpty(),
            stream.codec.orEmpty(), stream.displayTitle
        )
        if (match != null) return available.firstOrNull { it.id == match.id }

        // Two tracks can have identical metadata. Only use file order if the tags agree.
        val candidate = available.getOrNull(ordinal) ?: return null
        val language = TrackMatchingLogic.normalizeLanguage(stream.language.orEmpty())
        val actual = TrackMatchingLogic.normalizeLanguage(candidate.language)
        return candidate.takeIf { language.isEmpty() || actual.isEmpty() || language == actual }
    }
}

data class DetailTrackSelection(
    val audio: DetailTrackChoice? = null,
    val subtitle: DetailTrackChoice? = null,
    val subtitlesOff: Boolean = false
)
