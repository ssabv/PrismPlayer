package com.prism.player.core.metadata

import com.prism.player.core.network.PRISM_CORE_USER_AGENT
import com.prism.player.core.player.FeiniuSkipSegmentLogic
import com.prism.player.core.player.MediaSource
import com.prism.player.core.server.FeiniuMediaClient
import com.prism.player.core.settings.PrismSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import com.prism.player.core.server.ServerSessions
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit

enum class SegmentType(val label: String) {
    INTRO("片头"),
    OUTRO("片尾")
}

data class MediaSegment(
    val type: SegmentType,
    val startMs: Long,
    val endMs: Long,
    val source: String
)

object SkipSegmentProvider {
    private val http = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val cache = object : LinkedHashMap<String, List<MediaSegment>>(32, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, List<MediaSegment>>?): Boolean =
            size > 48
    }

    suspend fun fetchSegments(source: MediaSource, settings: PrismSettings): List<MediaSegment> =
        withContext(Dispatchers.IO) {
            if (!settings.skipSegmentsEnabled) return@withContext emptyList()
            val cacheKey = "${settings.enableTodbFallback}|${settings.todbBaseUrl}|${settings.enableTheIntroDbFallback}|${settings.introBase}|${source.serverId}|${source.mediaItemId ?: source.uri}"
            synchronized(cache) {
                cache[cacheKey]?.let { return@withContext it }
            }

            val found = mutableListOf<MediaSegment>()

            // 1. Native Feiniu / Jellyfin / Emby Media Segments, IntroSkipper Plugin, or Chapters/MarkerType
            if (!source.serverBaseUrl.isNullOrBlank() && !source.mediaItemId.isNullOrBlank()) {
                if (source.serverProtocol.equals("FEINIU", ignoreCase = true)) {
                    found.addAll(fetchFeiniuNativeSegments(source))
                } else {
                    found.addAll(fetchNativeSegments(source))
                    if (found.isEmpty()) {
                        found.addAll(fetchIntroSkipperPluginSegments(source))
                    }
                    if (found.isEmpty()) {
                        found.addAll(fetchChaptersFallback(source))
                    }
                }
            }

            // 2. TODB fallback (user-configurable base URL)
            if (found.isEmpty() && settings.enableTodbFallback && settings.todbBaseUrl.isNotBlank()) {
                found.addAll(fetchTodbSegments(source, settings.todbBaseUrl))
            }

            // 3. TheIntroDB fallback
            if (found.isEmpty() && settings.enableTheIntroDbFallback) {
                found.addAll(fetchTheIntroDbSegments(source, settings.introBase))
            }

            val result = found
                .filter { it.endMs > it.startMs + 2000L }
                .distinctBy { it.type }

            if (result.isNotEmpty()) {
                synchronized(cache) {
                    cache[cacheKey] = result
                }
            }
            result
        }

    private suspend fun fetchFeiniuNativeSegments(source: MediaSource): List<MediaSegment> {
        val base = source.serverBaseUrl?.trimEnd('/') ?: return emptyList()
        val itemId = source.mediaItemId?.takeIf { it.isNotBlank() } ?: return emptyList()
        val raw = runCatching {
            FeiniuMediaClient(http).fetchNativePlayInfoRaw(base, source.serverAccessToken.orEmpty(), itemId)
        }.getOrNull() ?: return emptyList()
        return FeiniuSkipSegmentLogic.parseSkipSegmentsFromJson(raw).mapNotNull { (typeStr, startMs, endMs) ->
            val segType = when (typeStr) {
                "INTRO" -> SegmentType.INTRO
                "OUTRO" -> SegmentType.OUTRO
                else -> return@mapNotNull null
            }
            MediaSegment(segType, startMs, endMs, "飞牛原生")
        }
    }

    private fun Request.Builder.authorizeSource(source: MediaSource, token: String) {
        val server = ServerSessions.repo.servers.value.firstOrNull {
            it.id == source.serverId && it.accessToken == token
        }
        if (server != null) ServerSessions.authorize(this, server) else header("X-Emby-Token", token)
    }

    private fun fetchNativeSegments(source: MediaSource): List<MediaSegment> {
        val base = source.serverBaseUrl?.trimEnd('/') ?: return emptyList()
        val token = source.serverAccessToken.orEmpty()
        val url = "$base/MediaSegments/${source.mediaItemId}?api_key=$token"
        val req = Request.Builder().url(url).apply {
            if (token.isNotBlank()) {
                authorizeSource(source, token)
            }
        }.get().build()

        return runCatching {
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val root = JSONObject(resp.body?.string().orEmpty())
                val arr = root.optJSONArray("Items") ?: return@use emptyList()
                buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val rawType = o.optString("Type").uppercase(Locale.US)
                        val type = when {
                            rawType.contains("INTRO") || rawType.contains("OPENING") -> SegmentType.INTRO
                            rawType.contains("OUTRO") || rawType.contains("CREDIT") -> SegmentType.OUTRO
                            else -> continue
                        }
                        val startMs = o.optLong("StartTicks", 0L) / 10_000L
                        val endMs = o.optLong("EndTicks", 0L) / 10_000L
                        if (endMs > startMs) add(MediaSegment(type, startMs, endMs, "媒体库原生"))
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun fetchIntroSkipperPluginSegments(source: MediaSource): List<MediaSegment> {
        val base = source.serverBaseUrl?.trimEnd('/') ?: return emptyList()
        val token = source.serverAccessToken.orEmpty()
        val urls = listOf(
            "$base/Episode/${source.mediaItemId}/IntroSkipperSegments?api_key=$token",
            "$base/Episode/${source.mediaItemId}/IntroTimestamps?api_key=$token"
        )
        for (url in urls) {
            val req = Request.Builder().url(url).apply {
                if (token.isNotBlank()) {
                    authorizeSource(source, token)
                }
            }.get().build()
            val found = runCatching {
                http.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use emptyList<MediaSegment>()
                    val raw = resp.body?.string().orEmpty().trim()
                    if (raw.isEmpty() || raw == "null") return@use emptyList<MediaSegment>()
                    val obj = JSONObject(raw)
                    val out = mutableListOf<MediaSegment>()
                    fun parseIntroSkipperObj(block: JSONObject?, type: SegmentType) {
                        if (block == null) return
                        val sSec = when {
                            block.has("IntroStart") -> block.optDouble("IntroStart", -1.0)
                            block.has("Start") -> block.optDouble("Start", -1.0)
                            else -> -1.0
                        }
                        val eSec = when {
                            block.has("IntroEnd") -> block.optDouble("IntroEnd", -1.0)
                            block.has("End") -> block.optDouble("End", -1.0)
                            else -> -1.0
                        }
                        if (sSec >= 0.0 && eSec > sSec + 2.0) {
                            out.add(MediaSegment(type, (sSec * 1000.0).toLong(), (eSec * 1000.0).toLong(), "IntroSkipper"))
                        }
                    }
                    parseIntroSkipperObj(obj.optJSONObject("Introduction"), SegmentType.INTRO)
                    parseIntroSkipperObj(obj.optJSONObject("Intro"), SegmentType.INTRO)
                    parseIntroSkipperObj(obj.optJSONObject("Credits"), SegmentType.OUTRO)
                    parseIntroSkipperObj(obj.optJSONObject("Outro"), SegmentType.OUTRO)
                    if (out.isEmpty() && obj.has("IntroStart") && obj.has("IntroEnd")) {
                        parseIntroSkipperObj(obj, SegmentType.INTRO)
                    }
                    out
                }
            }.getOrDefault(emptyList())
            if (found.isNotEmpty()) return found
        }
        return emptyList()
    }

    private fun fetchChaptersFallback(source: MediaSource): List<MediaSegment> {
        val base = source.serverBaseUrl?.trimEnd('/') ?: return emptyList()
        val userId = source.serverUserId ?: return emptyList()
        val token = source.serverAccessToken.orEmpty()
        val url = "$base/Users/$userId/Items/${source.mediaItemId}?Fields=Chapters&api_key=$token"
        val req = Request.Builder().url(url).apply {
            if (token.isNotBlank()) authorizeSource(source, token)
        }.get().build()

        return runCatching {
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val o = JSONObject(resp.body?.string().orEmpty())
                val durMs = o.optLong("RunTimeTicks", 0L) / 10_000L
                val chapters = o.optJSONArray("Chapters") ?: return@use emptyList()
                parseChapterMarkers(chapters, durMs)
            }
        }.getOrDefault(emptyList())
    }

    private fun parseChapterMarkers(chapters: JSONArray, durMs: Long): List<MediaSegment> {
        val out = mutableListOf<MediaSegment>()
        var introStartMs: Long? = null
        var introEndMs: Long? = null
        var creditsStartMs: Long? = null
        for (i in 0 until chapters.length()) {
            val ch = chapters.optJSONObject(i) ?: continue
            val marker = ch.optString("MarkerType").trim()
            val posMs = ch.optLong("StartPositionTicks", 0L) / 10_000L
            when {
                marker.equals("IntroStart", true) -> introStartMs = posMs
                marker.equals("IntroEnd", true) -> introEndMs = posMs
                marker.equals("CreditsStart", true) -> creditsStartMs = posMs
            }
        }
        if (introStartMs != null && introEndMs != null && introEndMs > introStartMs + 2000L) {
            out.add(MediaSegment(SegmentType.INTRO, introStartMs, introEndMs, "媒体库标记"))
        }
        if (creditsStartMs != null && durMs > creditsStartMs + 2000L) {
            out.add(MediaSegment(SegmentType.OUTRO, creditsStartMs, durMs, "媒体库标记"))
        }
        if (out.isNotEmpty()) return out

        for (i in 0 until chapters.length()) {
            val ch = chapters.optJSONObject(i) ?: continue
            val name = ch.optString("Name").trim().lowercase(Locale.US)
            val startMs = ch.optLong("StartPositionTicks", 0L) / 10_000L
            val nextStartMs = if (i + 1 < chapters.length()) {
                chapters.optJSONObject(i + 1)?.optLong("StartPositionTicks", 0L)?.div(10_000L) ?: durMs
            } else durMs
            val isIntro = name == "op" || name.startsWith("op ") || name.endsWith(" op") ||
                name.contains("intro") || name.contains("opening") || name.contains("片头")
            val isOutro = name == "ed" || name.startsWith("ed ") || name.endsWith(" ed") ||
                name.contains("outro") || name.contains("credit") || name.contains("ending") || name.contains("片尾")
            if (isIntro) {
                out.add(MediaSegment(SegmentType.INTRO, startMs, nextStartMs.coerceAtMost(startMs + 240_000L), "章节"))
            } else if (isOutro) {
                out.add(MediaSegment(SegmentType.OUTRO, startMs, if (nextStartMs > startMs) nextStartMs else durMs, "章节"))
            }
        }
        return out
    }

    private fun fetchTodbSegments(source: MediaSource, baseUrl: String): List<MediaSegment> {
        val imdb = source.imdbId?.takeIf { it.isNotBlank() }
        val tmdb = source.tmdbId?.takeIf { it.isNotBlank() }
        if (imdb == null && tmdb == null) return emptyList()
        val base = baseUrl.trim().trimEnd('/')
        val query = buildList {
            if (imdb != null) add("imdb_id=$imdb")
            if (tmdb != null) add("tmdb_id=$tmdb")
            source.seasonNumber?.let { add("season=$it") }
            source.episodeNumber?.let { add("episode=$it") }
        }.joinToString("&")
        val url = "$base/api/v1/segments?$query"
        return fetchExternalJsonSegments(url, "TODB")
    }

    private fun fetchTheIntroDbSegments(source: MediaSource, baseUrl: String): List<MediaSegment> {
        val imdb = source.imdbId?.takeIf { it.isNotBlank() }
        val tmdb = source.tmdbId?.takeIf { it.isNotBlank() }
        if (imdb == null && tmdb == null) return emptyList()
        val query = buildList {
            if (tmdb != null) add("tmdb_id=$tmdb")
            else if (imdb != null) add("imdb_id=$imdb")
            source.seasonNumber?.let { add("season=$it") }
            source.episodeNumber?.let { add("episode=$it") }
        }.joinToString("&")
        if (baseUrl.isBlank()) return emptyList()
        val url = "${baseUrl.trim().trimEnd('/')}/v1/media?$query"
        return fetchExternalJsonSegments(url, "TheIntroDB")
    }

    private fun fetchExternalJsonSegments(url: String, sourceLabel: String): List<MediaSegment> {
        val req = Request.Builder().url(url).header("User-Agent", PRISM_CORE_USER_AGENT).get().build()
        return runCatching {
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val text = resp.body?.string().orEmpty()
                val out = mutableListOf<MediaSegment>()
                if (text.trim().startsWith("[")) {
                    val arr = JSONArray(text)
                    parseSegmentArray(arr, sourceLabel, out)
                } else {
                    val obj = JSONObject(text)
                    obj.optJSONArray("segments")?.let { parseSegmentArray(it, sourceLabel, out) }
                    obj.optJSONArray("items")?.let { parseSegmentArray(it, sourceLabel, out) }
                    parseNamedBlock(obj.optJSONObject("intro"), SegmentType.INTRO, sourceLabel)?.let { out.add(it) }
                    parseNamedBlock(obj.optJSONObject("outro"), SegmentType.OUTRO, sourceLabel)?.let { out.add(it) }
                }
                out
            }
        }.getOrDefault(emptyList())
    }

    private fun parseSegmentArray(arr: JSONArray, sourceLabel: String, out: MutableList<MediaSegment>) {
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val t = o.optString("type").lowercase(Locale.US)
            val segType = when {
                t.contains("intro") || t.contains("open") -> SegmentType.INTRO
                t.contains("outro") || t.contains("credit") || t.contains("end") -> SegmentType.OUTRO
                else -> continue
            }
            parseNamedBlock(o, segType, sourceLabel)?.let { out.add(it) }
        }
    }

    private fun parseNamedBlock(o: JSONObject?, type: SegmentType, sourceLabel: String): MediaSegment? {
        if (o == null) return null
        val startMs = when {
            o.has("start_ms") -> o.optLong("start_ms", 0L)
            o.has("startMs") -> o.optLong("startMs", 0L)
            o.has("start_sec") -> (o.optDouble("start_sec", 0.0) * 1000.0).toLong()
            o.has("start") -> (o.optDouble("start", 0.0) * 1000.0).toLong()
            else -> 0L
        }
        val endMs = when {
            o.has("end_ms") -> o.optLong("end_ms", 0L)
            o.has("endMs") -> o.optLong("endMs", 0L)
            o.has("end_sec") -> (o.optDouble("end_sec", 0.0) * 1000.0).toLong()
            o.has("end") -> (o.optDouble("end", 0.0) * 1000.0).toLong()
            else -> 0L
        }
        return if (endMs > startMs) MediaSegment(type, startMs, endMs, sourceLabel) else null
    }
}
