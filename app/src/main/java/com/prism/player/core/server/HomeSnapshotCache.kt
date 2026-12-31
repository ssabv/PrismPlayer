package com.prism.player.core.server

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class HomeSnapshotData(
    val heroItems: List<MediaItem>,
    val resumeItems: List<MediaItem>,
    val libraryShelves: List<MediaLibraryShelf>,
    val savedDayKey: String = ""
)

object HomeSnapshotCache {
    private fun snapshotFile(context: Context, serverId: String): File {
        val safe = serverId.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        return File(context.filesDir, "home_snapshot_$safe.json")
    }

    fun load(context: Context, serverId: String): HomeSnapshotData? {
        if (serverId.isBlank()) return null
        val file = snapshotFile(context, serverId)
        if (!file.exists()) return null
        return runCatching {
            val root = JSONObject(file.readText(Charsets.UTF_8))
            val heroes = parseItemArray(root.optJSONArray("heroItems"))
            val resumes = parseItemArray(root.optJSONArray("resumeItems"))
            val shelvesArr = root.optJSONArray("shelves") ?: JSONArray()
            val shelves = buildList {
                for (i in 0 until shelvesArr.length()) {
                    val so = shelvesArr.optJSONObject(i) ?: continue
                    val vo = so.optJSONObject("view") ?: continue
                    val view = MediaLibraryView(
                        id = vo.optString("id"),
                        name = vo.optString("name"),
                        collectionType = vo.optString("collectionType"),
                        imageUrl = vo.optString("imageUrl")
                    )
                    add(MediaLibraryShelf(view, so.optInt("totalCount", 0), parseItemArray(so.optJSONArray("items"))))
                }
            }
            if (heroes.isEmpty() && resumes.isEmpty() && shelves.isEmpty()) null
            else HomeSnapshotData(heroes, resumes, shelves, root.optString("savedDayKey", ""))
        }.getOrNull()
    }

    fun loadSavedDayKey(context: Context, serverId: String): String {
        if (serverId.isBlank()) return ""
        val file = snapshotFile(context, serverId)
        if (!file.exists()) return ""
        return runCatching {
            JSONObject(file.readText(Charsets.UTF_8)).optString("savedDayKey", "")
        }.getOrDefault("")
    }

    fun save(context: Context, serverId: String, data: HomeSnapshotData) {
        if (serverId.isBlank()) return
        runCatching {
            val root = JSONObject().apply {
                put("savedDayKey", data.savedDayKey)
                put("heroItems", toItemArray(data.heroItems))
                put("resumeItems", toItemArray(data.resumeItems))
                put("shelves", JSONArray().apply {
                    data.libraryShelves.forEach { shelf ->
                        put(JSONObject().apply {
                            put("totalCount", shelf.totalCount)
                            put("view", JSONObject().apply {
                                put("id", shelf.view.id)
                                put("name", shelf.view.name)
                                put("collectionType", shelf.view.collectionType)
                                put("imageUrl", shelf.view.imageUrl)
                            })
                            put("items", toItemArray(shelf.items))
                        })
                    }
                })
            }
            snapshotFile(context, serverId).writeText(root.toString(), Charsets.UTF_8)
        }
    }

    fun clearAll(context: Context) {
        runCatching {
            context.filesDir.listFiles()?.forEach { f ->
                if (f.name.startsWith("home_snapshot_") && f.name.endsWith(".json")) {
                    f.delete()
                }
            }
        }
    }

    private fun toItemArray(items: List<MediaItem>): JSONArray {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(JSONObject().apply {
                put("id", item.id)
                put("name", item.name)
                put("type", item.type)
                put("overview", item.overview)
                item.year?.let { put("year", it) }
                item.episodeCount?.let { put("episodeCount", it) }
                put("posterUpdateCount", item.posterUpdateCount)
                item.providerIds.imdbId?.let { put("imdb", it) }
                item.providerIds.tmdbId?.let { put("tmdb", it) }
                item.providerIds.doubanId?.let { put("douban", it) }
                item.criticRating?.let { put("critic", it) }
                item.rating?.let { put("rating", it) }
                put("runTimeTicks", item.runTimeTicks)
                put("playbackPositionTicks", item.playbackPositionTicks)
                item.seriesId?.let { put("seriesId", it) }
                item.seriesName?.let { put("seriesName", it) }
                item.seasonNumber?.let { put("seasonNumber", it) }
                item.episodeNumber?.let { put("episodeNumber", it) }
                put("backdropUrl", item.backdropUrl)
                put("heroBackdropUrl", item.heroBackdropUrl)
                put("primaryUrl", item.primaryUrl)
                put("heroPrimaryUrl", item.heroPrimaryUrl)
                item.logoUrl?.let { put("logoUrl", it) }
                item.primaryTag?.let { put("primaryTag", it) }
                item.backdropTag?.let { put("backdropTag", it) }
                item.logoTag?.let { put("logoTag", it) }
                item.officialRating?.let { put("officialRating", it) }
                put("serverId", item.serverId)
                put("genres", JSONArray(item.genres))
                put("lastPlayedAtMs", item.lastPlayedAtMs)
                put("isPlayed", item.isPlayed)
                put("isFavorite", item.isFavorite)
            })
        }
        return arr
    }

    private fun parseItemArray(arr: JSONArray?): List<MediaItem> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id")
                if (id.isBlank()) continue
                val genresArr = o.optJSONArray("genres")
                val genres = buildList {
                    if (genresArr != null) {
                        for (g in 0 until genresArr.length()) add(genresArr.optString(g))
                    }
                }
                add(
                    MediaItem(
                        id = id,
                        name = o.optString("name"),
                        type = o.optString("type", "Movie"),
                        overview = o.optString("overview"),
                        year = if (o.has("year")) o.optInt("year") else null,
                        episodeCount = o.optInt("episodeCount").takeIf { it > 0 },
                        posterUpdateCount = o.optInt("posterUpdateCount", 0),
                        providerIds = MediaProviderIds(o.optString("imdb").ifBlank { null },
                            o.optString("tmdb").ifBlank { null }, o.optString("douban").ifBlank { null }),
                        criticRating = o.optInt("critic", -1).takeIf { it in 0..100 },
                        rating = if (o.has("rating")) o.optDouble("rating") else null,
                        runTimeTicks = o.optLong("runTimeTicks", 0L),
                        playbackPositionTicks = o.optLong("playbackPositionTicks", 0L),
                        seriesId = o.optString("seriesId").takeIf { it.isNotBlank() },
                        seriesName = o.optString("seriesName").takeIf { it.isNotBlank() },
                        seasonNumber = if (o.has("seasonNumber")) o.optInt("seasonNumber") else null,
                        episodeNumber = if (o.has("episodeNumber")) o.optInt("episodeNumber") else null,
                        backdropUrl = com.prism.player.core.player.PosterQualityLogic.upgradeEmbyImageUrl(
                            o.optString("backdropUrl"),
                            com.prism.player.core.player.PosterQualityLogic.CARD_BACKDROP_MAX_WIDTH,
                            90
                        ),
                        heroBackdropUrl = com.prism.player.core.player.PosterQualityLogic.upgradeEmbyImageUrl(
                            o.optString("heroBackdropUrl"),
                            com.prism.player.core.player.PosterQualityLogic.HERO_BACKDROP_MAX_WIDTH,
                            92
                        ),
                        primaryUrl = com.prism.player.core.player.PosterQualityLogic.upgradeEmbyImageUrl(
                            o.optString("primaryUrl"),
                            com.prism.player.core.player.PosterQualityLogic.CARD_PRIMARY_MAX_WIDTH,
                            90
                        ),
                        heroPrimaryUrl = com.prism.player.core.player.PosterQualityLogic.resolveHeroPrimaryUrl(
                            o.optString("heroPrimaryUrl"),
                            o.optString("primaryUrl")
                        ),
                        logoUrl = o.optString("logoUrl").takeIf { it.isNotBlank() },
                        primaryTag = o.optString("primaryTag").takeIf { it.isNotBlank() },
                        backdropTag = o.optString("backdropTag").takeIf { it.isNotBlank() },
                        logoTag = o.optString("logoTag").takeIf { it.isNotBlank() },
                        officialRating = o.optString("officialRating").takeIf { it.isNotBlank() },
                        serverId = o.optString("serverId"),
                        genres = genres,
                        lastPlayedAtMs = o.optLong("lastPlayedAtMs", 0L),
                        isPlayed = o.optBoolean("isPlayed", false),
                        isFavorite = o.optBoolean("isFavorite", false)
                    )
                )
            }
        }
    }
}
