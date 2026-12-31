package com.prism.player.core.server

import java.time.Instant
import java.time.OffsetDateTime

/**
 * Pure Kotlin continue-watching ordering, deduplication, and promotion logic.
 * Zero Android dependencies so it can be unit-tested directly on JVM.
 */
object ContinueWatchingLogic {
    private const val COMPLETION_RATIO_THRESHOLD = 0.90
    private const val TICKS_PER_MS = 10_000L
    const val DEFAULT_PIN_GRACE_MS = 60_000L

    data class CardCoverSelection(
        val url: String,
        val imageType: String,
        val imageTag: String?
    )

    /**
     * Ordered, deduplicated fallback list of cover candidates for Continue Watching cards.
     * Episodes prioritize their own episode still (primaryTag-backed primary / episodeBackdrop),
     * then gracefully fall back to parent series 16:9 backdrop, then series poster.
     */
    fun resolveCardCoverCandidates(item: MediaItem): List<CardCoverSelection> {
        val raw = if (item.type.equals("Episode", ignoreCase = true)) {
            buildList {
                if (!item.primaryTag.isNullOrBlank() && item.primaryUrl.isNotBlank()) {
                    add(CardCoverSelection(item.primaryUrl, "primary", item.primaryTag))
                }
                if (item.episodeBackdrop.isNotBlank()) {
                    add(CardCoverSelection(item.episodeBackdrop, "backdrop", null))
                }
                if (item.backdropUrl.isNotBlank()) {
                    add(CardCoverSelection(item.backdropUrl, "backdrop", item.backdropTag))
                }
                if (item.seriesPoster.isNotBlank()) {
                    add(CardCoverSelection(item.seriesPoster, "primary", null))
                }
                if (item.primaryUrl.isNotBlank()) {
                    add(CardCoverSelection(item.primaryUrl, "primary", item.primaryTag))
                }
            }
        } else {
            buildList {
                if (item.backdropUrl.isNotBlank()) {
                    add(CardCoverSelection(item.backdropUrl, "backdrop", item.backdropTag))
                }
                if (item.primaryUrl.isNotBlank()) {
                    add(CardCoverSelection(item.primaryUrl, "primary", item.primaryTag))
                }
                if (item.seriesPoster.isNotBlank()) {
                    add(CardCoverSelection(item.seriesPoster, "primary", null))
                }
            }
        }
        return raw.distinctBy { it.url }
    }

    /**
     * For Continue Watching cards, episodes prioritize their own episode still (primary/episodeBackdrop)
     * so each episode looks distinct instead of repeating the series poster.
     */
    fun resolveCardCover(item: MediaItem): CardCoverSelection {
        return resolveCardCoverCandidates(item).firstOrNull() ?: CardCoverSelection("", "primary", null)
    }

    /**
     * Short-lived optimistic pin created when exiting playback so a race with Emby/Jellyfin's
     * asynchronous `/Sessions/Playing/Stopped` DB commit (or `< 5%` MinResumePct threshold)
     * cannot wipe out or demote the item that was just promoted to index 0.
     */
    data class OptimisticResumePin(
        val groupKey: String,
        val promotedItem: MediaItem?,
        val completedItemId: String?,
        val pinnedAtMs: Long
    )

    fun buildOptimisticPin(
        watchedItem: MediaItem,
        positionMs: Long,
        durationMs: Long,
        touchMs: Long,
        nextEpisodeHint: MediaItem? = null
    ): OptimisticResumePin {
        val completed = isEpisodeCompleted(positionMs, durationMs)
        val effectiveDurationMs = if (durationMs > 0L) durationMs else watchedItem.durationMs
        val promoted: MediaItem? = if (completed) {
            nextEpisodeHint?.copy(
                playbackPositionTicks = 0L,
                isPlayed = false,
                lastPlayedAtMs = touchMs
            )
        } else {
            watchedItem.copy(
                playbackPositionTicks = positionMs.coerceAtLeast(0L) * TICKS_PER_MS,
                runTimeTicks = if (effectiveDurationMs > 0L) effectiveDurationMs * TICKS_PER_MS else watchedItem.runTimeTicks,
                isPlayed = false,
                lastPlayedAtMs = touchMs
            )
        }
        return OptimisticResumePin(
            groupKey = seriesGroupKey(watchedItem),
            promotedItem = promoted,
            completedItemId = if (completed) watchedItem.id else null,
            pinnedAtMs = touchMs
        )
    }

    /**
     * Maps a cross-server watched version back onto an item belonging to [activeServerId]
     * (via [originActiveItem] or matching series/provider IDs in [activeResumeList]) so
     * cross-server playback still optimistically promotes on the active home screen.
     */
    fun resolveCandidateForActiveServer(
        activeServerId: String,
        watchedItem: MediaItem?,
        originActiveItem: MediaItem?,
        activeResumeList: List<MediaItem>
    ): MediaItem? {
        if (activeServerId.isBlank()) return null
        if (watchedItem != null && watchedItem.serverId == activeServerId) {
            val existing = activeResumeList.firstOrNull {
                it.id == watchedItem.id || seriesGroupKey(it) == seriesGroupKey(watchedItem)
            }
            return enrichArtworkFromExisting(watchedItem, existing ?: originActiveItem)
        }
        if (originActiveItem != null && originActiveItem.serverId == activeServerId) {
            val existing = activeResumeList.firstOrNull {
                it.id == originActiveItem.id || seriesGroupKey(it) == seriesGroupKey(originActiveItem)
            }
            val base = if (originActiveItem.type.equals("Series", ignoreCase = true) && existing != null) {
                existing
            } else {
                originActiveItem
            }
            return enrichArtworkFromExisting(base, existing)
        }
        if (watchedItem != null) {
            val normWatchedName = (watchedItem.seriesName ?: watchedItem.name).trim().lowercase()
            val matched = activeResumeList.firstOrNull { cand ->
                val sameTmdb = !watchedItem.providerIds.tmdbId.isNullOrBlank() &&
                    watchedItem.providerIds.tmdbId == cand.providerIds.tmdbId
                val sameImdb = !watchedItem.providerIds.imdbId.isNullOrBlank() &&
                    watchedItem.providerIds.imdbId.equals(cand.providerIds.imdbId, ignoreCase = true)
                val candName = (cand.seriesName ?: cand.name).trim().lowercase()
                sameTmdb || sameImdb || (normWatchedName.isNotEmpty() && normWatchedName == candName)
            }
            if (matched != null) return matched
        }
        return null
    }

    private fun enrichArtworkFromExisting(target: MediaItem, donor: MediaItem?): MediaItem {
        if (donor == null) return target
        return target.copy(
            backdropUrl = target.backdropUrl.ifBlank { donor.backdropUrl },
            backdropTag = target.backdropTag ?: donor.backdropTag,
            primaryUrl = target.primaryUrl.ifBlank { donor.primaryUrl },
            primaryTag = target.primaryTag ?: donor.primaryTag,
            seriesPoster = target.seriesPoster.ifBlank { donor.seriesPoster }
        )
    }

    fun parseIso8601ToEpochMs(raw: String?): Long {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return 0L
        return runCatching {
            Instant.parse(trimmed).toEpochMilli()
        }.recoverCatching {
            OffsetDateTime.parse(trimmed).toInstant().toEpochMilli()
        }.getOrDefault(0L)
    }

    fun seriesGroupKey(item: MediaItem): String =
        item.seriesId?.takeIf { it.isNotBlank() } ?: item.id

    fun isEpisodeCompleted(positionMs: Long, durationMs: Long): Boolean =
        durationMs > 0L && positionMs.toDouble() / durationMs.toDouble() >= COMPLETION_RATIO_THRESHOLD

    fun effectiveTimestamp(item: MediaItem, localTouchMs: Map<String, Long>): Long {
        val groupKey = seriesGroupKey(item)
        return maxOf(
            item.lastPlayedAtMs,
            localTouchMs[groupKey] ?: 0L,
            localTouchMs[item.id] ?: 0L
        )
    }

    private data class QueueCandidate(
        val item: MediaItem,
        val effectiveTs: Long,
        val isResume: Boolean,
        val originalOrder: Int
    )

    /**
     * Merges server Resume items with NextUp items, deduplicates by seriesGroupKey,
     * applies local touch timestamps (so a newly finished Ep1 hands off to NextUp Ep2 at index 0),
     * and orders by descending effective timestamp.
     */
    fun mergeContinueWatchingQueue(
        resumeItems: List<MediaItem>,
        nextUpItems: List<MediaItem>,
        localTouchMs: Map<String, Long>,
        maxItems: Int = 24,
        optimisticPin: OptimisticResumePin? = null,
        nowMs: Long = 0L,
        pinGraceMs: Long = DEFAULT_PIN_GRACE_MS
    ): List<MediaItem> {
        val activePin = optimisticPin?.takeIf { pin ->
            pin.pinnedAtMs > 0L && (nowMs <= 0L || (nowMs - pin.pinnedAtMs) in 0L..pinGraceMs)
        }
        val byGroup = LinkedHashMap<String, QueueCandidate>()
        var orderCounter = 0

        resumeItems.forEach { item ->
            if (item.isPlayed && item.playbackPositionTicks <= 0L) return@forEach
            if (activePin?.completedItemId != null && item.id == activePin.completedItemId) {
                return@forEach
            }
            val key = seriesGroupKey(item)
            val ts = maxOf(
                effectiveTimestamp(item, localTouchMs),
                if (activePin?.groupKey == key) activePin.pinnedAtMs else 0L
            )
            val candidate = QueueCandidate(
                item = if (ts > item.lastPlayedAtMs) item.copy(lastPlayedAtMs = ts) else item,
                effectiveTs = ts,
                isResume = true,
                originalOrder = orderCounter++
            )
            val existing = byGroup[key]
            if (existing == null || candidate.effectiveTs > existing.effectiveTs) {
                byGroup[key] = candidate
            }
        }

        nextUpItems.forEach { item ->
            if (activePin?.completedItemId != null && item.id == activePin.completedItemId) {
                return@forEach
            }
            val key = seriesGroupKey(item)
            if (byGroup.containsKey(key)) return@forEach
            val ts = maxOf(
                effectiveTimestamp(item, localTouchMs),
                if (activePin?.groupKey == key) activePin.pinnedAtMs else 0L
            )
            byGroup[key] = QueueCandidate(
                item = if (ts > item.lastPlayedAtMs) item.copy(lastPlayedAtMs = ts) else item,
                effectiveTs = ts,
                isResume = false,
                originalOrder = orderCounter++
            )
        }

        if (activePin?.promotedItem != null) {
            val pinned = activePin.promotedItem
            val pKey = activePin.groupKey
            val serverCand = byGroup[pKey]
            val mergedPinned = if (serverCand != null) {
                // If server already returned the exact same episode/movie with updated metadata,
                // keep server artwork/fields while preserving pinned progress if server hasn't caught up yet.
                if (serverCand.item.id == pinned.id) {
                    val bestTicks = if (pinned.playbackPositionTicks > 0L && serverCand.item.playbackPositionTicks == 0L) {
                        pinned.playbackPositionTicks
                    } else if (activePin.pinnedAtMs > serverCand.item.lastPlayedAtMs && pinned.playbackPositionTicks > 0L) {
                        pinned.playbackPositionTicks
                    } else {
                        serverCand.item.playbackPositionTicks
                    }
                    enrichArtworkFromExisting(serverCand.item, pinned).copy(
                        playbackPositionTicks = bestTicks,
                        isPlayed = false,
                        lastPlayedAtMs = maxOf(serverCand.effectiveTs, activePin.pinnedAtMs)
                    )
                } else {
                    // Server returned a stale different episode (e.g. NextUp Ep1 when user just watched Ep8 < 5%):
                    // keep user's actual watched/next episode during the grace window!
                    enrichArtworkFromExisting(pinned, serverCand.item).copy(
                        lastPlayedAtMs = maxOf(pinned.lastPlayedAtMs, activePin.pinnedAtMs)
                    )
                }
            } else {
                pinned.copy(lastPlayedAtMs = maxOf(pinned.lastPlayedAtMs, activePin.pinnedAtMs))
            }
            byGroup[pKey] = QueueCandidate(
                item = mergedPinned,
                effectiveTs = maxOf(mergedPinned.lastPlayedAtMs, activePin.pinnedAtMs),
                isResume = true,
                originalOrder = -1
            )
        }

        val sorted = byGroup.values.sortedWith(
            compareByDescending<QueueCandidate> { if (it.effectiveTs > 0L) 1 else 0 }
                .thenByDescending { it.effectiveTs }
                .thenByDescending { if (it.isResume) 1 else 0 }
                .thenBy { it.originalOrder }
        )
        return sorted.take(maxItems.coerceAtLeast(1)).map { it.item }
    }

    /**
     * Optimistically promotes a watched item (or its next episode if completed) to index 0.
     */
    fun promoteItemToFront(
        currentList: List<MediaItem>,
        watchedItem: MediaItem,
        positionMs: Long,
        durationMs: Long,
        touchMs: Long,
        nextEpisodeHint: MediaItem? = null,
        maxItems: Int = 24
    ): List<MediaItem> {
        val watchedGroupKey = seriesGroupKey(watchedItem)
        val filtered = currentList.filterNot {
            it.id == watchedItem.id || seriesGroupKey(it) == watchedGroupKey
        }
        val completed = isEpisodeCompleted(positionMs, durationMs)
        val promoted: MediaItem? = if (completed) {
            when {
                nextEpisodeHint != null -> nextEpisodeHint.copy(
                    playbackPositionTicks = 0L,
                    isPlayed = false,
                    lastPlayedAtMs = touchMs
                )
                watchedItem.type.equals("Episode", ignoreCase = true) -> watchedItem.copy(
                    playbackPositionTicks = positionMs.coerceAtLeast(0L) * TICKS_PER_MS,
                    runTimeTicks = if (durationMs > 0L) durationMs * TICKS_PER_MS else watchedItem.runTimeTicks,
                    lastPlayedAtMs = touchMs
                )
                else -> null
            }
        } else {
            watchedItem.copy(
                playbackPositionTicks = positionMs.coerceAtLeast(0L) * TICKS_PER_MS,
                runTimeTicks = if (durationMs > 0L) durationMs * TICKS_PER_MS else watchedItem.runTimeTicks,
                isPlayed = false,
                lastPlayedAtMs = touchMs
            )
        }
        val merged = if (promoted != null) listOf(promoted) + filtered else filtered
        return merged.take(maxItems.coerceAtLeast(1))
    }
}
