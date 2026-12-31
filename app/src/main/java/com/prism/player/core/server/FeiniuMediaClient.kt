package com.prism.player.core.server

import android.os.SystemClock
import com.prism.player.core.player.MediaSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.random.Random

/**
 * 飞牛影视（fnOS Trim Media）协议客户端。
 * 支持 /v/api/v1/user/loginByPassword?channel=v2（SHA-256）与旧版 /v/api/v1/login 自动回退，
 * 实现 authx MD5 签名、媒体库浏览、继续观看、剧集分季、详情、原画流直连与播放进度上报。
 */
object FeiniuAuthRegistry {
    private val hostTokens = ConcurrentHashMap<String, String>()

    fun register(baseUrl: String, token: String) {
        if (token.isBlank()) return
        hostKey(baseUrl)?.let { hostTokens[it] = token }
    }

    fun tokenForUrl(url: String): String? {
        val key = hostKey(url) ?: return null
        return hostTokens[key]
    }

    private fun hostKey(url: String): String? = runCatching {
        val u = URI(url)
        val host = u.host?.lowercase() ?: return@runCatching null
        val port = if (u.port > 0) u.port else if (u.scheme.equals("https", true)) 443 else 80
        "$host:$port"
    }.getOrNull()
}

class FeiniuMediaClient(
    private val httpClient: OkHttpClient
) {
    private val jsonType = "application/json; charset=utf-8".toMediaType()
    private val probeClient = httpClient.newBuilder().callTimeout(4, TimeUnit.SECONDS).build()

    companion object {
        private val SIGN_SECRET = com.prism.player.BuildConfig.FEINIU_SIGN_SECRET
        private val API_KEY = com.prism.player.BuildConfig.FEINIU_API_KEY
        private const val CLIENT_HEADER = "web"
        private const val CLIENT_VERSION = "631"

        fun computeAuthx(apiPathRaw: String, bodyOrQuery: String?): String {
            check(SIGN_SECRET.isNotBlank() && API_KEY.isNotBlank()) {
                "此构建未配置飞牛接入参数，请使用已配置的版本"
            }
            val apiPath = if (apiPathRaw.startsWith("/v")) apiPathRaw else "/v$apiPathRaw"
            val nonce = Random.nextInt(100000, 999999).toString()
            val ts = System.currentTimeMillis().toString()
            val dataHash = md5Hex(bodyOrQuery.orEmpty())
            val signInput = listOf(SIGN_SECRET, apiPath, nonce, ts, dataHash, API_KEY).joinToString("_")
            val sign = md5Hex(signInput)
            return "nonce=$nonce&timestamp=$ts&sign=$sign"
        }

        fun md5Hex(input: String): String {
            val digest = MessageDigest.getInstance("MD5").digest(input.toByteArray(Charsets.UTF_8))
            return digest.joinToString("") { "%02x".format(it) }
        }

        fun sha256Hex(input: String): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
            return digest.joinToString("") { "%02x".format(it) }
        }

        fun normalizeHost(raw: String): String {
            var s = raw.trim().trimEnd('/')
            if (!s.startsWith("http://", true) && !s.startsWith("https://", true)) {
                s = "http://$s"
            }
            return s.trimEnd('/')
        }

        fun apiRoot(baseUrl: String): String {
            val norm = normalizeHost(baseUrl)
            return if (norm.endsWith("/v", ignoreCase = true)) norm else "$norm/v"
        }

        fun buildImageUrl(baseUrl: String, imgPath: String?): String {
            if (imgPath.isNullOrBlank()) return ""
            if (imgPath.startsWith("http://", true) || imgPath.startsWith("https://", true)) return imgPath
            val clean = if (imgPath.startsWith("/")) imgPath else "/$imgPath"
            return "${apiRoot(baseUrl)}/api/v1/sys/img$clean"
        }
    }

    private fun executeApi(
        baseUrl: String,
        token: String,
        endpoint: String,
        method: String = "GET",
        queryParams: Map<String, String>? = null,
        bodyJson: String? = null,
        useProbeTimeout: Boolean = false
    ): JSONObject? {
        val root = apiRoot(baseUrl)
        val ep = if (endpoint.startsWith("/")) endpoint else "/$endpoint"
        val apiPath = "/v/api/v1$ep"
        val queryStringRaw = queryParams?.entries?.joinToString("&") { "${it.key}=${it.value}" }
        val queryStringEncoded = queryParams?.entries?.joinToString("&") {
            "${URLEncoder.encode(it.key, "UTF-8")}=${URLEncoder.encode(it.value, "UTF-8")}"
        }
        val fullUrl = buildString {
            append(root)
            append("/api/v1")
            append(ep)
            if (!queryStringEncoded.isNullOrBlank()) {
                append(if (ep.contains("?")) "&" else "?")
                append(queryStringEncoded)
            }
        }
        val signPath = apiPath.substringBefore("?")
        val signPayload = when {
            bodyJson != null -> bodyJson
            !queryStringRaw.isNullOrBlank() -> queryStringRaw
            apiPath.contains("?") -> apiPath.substringAfter("?")
            else -> ""
        }
        val authx = computeAuthx(signPath, signPayload)
        val reqBuilder = Request.Builder()
            .url(fullUrl)
            .header("User-Agent", "PrismPlayer/Android")
            .header("X-Trim-Client", CLIENT_HEADER)
            .header("X-Trim-Client-Version", CLIENT_VERSION)
            .header("authx", authx)
        if (token.isNotBlank()) {
            reqBuilder.header("Authorization", token)
        }
        if (method.equals("POST", ignoreCase = true)) {
            reqBuilder.post((bodyJson ?: "{}").toRequestBody(jsonType))
        } else {
            reqBuilder.get()
        }
        val cli = if (useProbeTimeout) probeClient else httpClient
        return runCatching {
            cli.newCall(reqBuilder.build()).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val txt = resp.body?.string().orEmpty()
                if (txt.isBlank()) return@use null
                JSONObject(txt)
            }
        }.getOrNull()
    }

    suspend fun probeLatency(rawBaseUrl: String): Long? = withContext(Dispatchers.IO) {
        val start = SystemClock.elapsedRealtime()
        val resp = executeApi(rawBaseUrl, "", "/sys/version", "GET", useProbeTimeout = true)
        if (resp != null && resp.optInt("code", -1) == 0) {
            (SystemClock.elapsedRealtime() - start).coerceAtLeast(1L)
        } else {
            null
        }
    }

    suspend fun authenticate(
        rawBaseUrl: String,
        displayName: String,
        username: String,
        password: String
    ): MediaServerConfig = withContext(Dispatchers.IO) {
        val workingBase = normalizeHost(rawBaseUrl)
        val user = username.trim()

        // 1. 优先尝试新版 v2 登录（SHA-256 密码摘要）
        val v2Body = JSONObject().apply {
            put("username", user)
            put("password", sha256Hex(password))
            put("app_name", "trimemedia-web")
        }.toString()
        var loginResp = executeApi(workingBase, "", "/user/loginByPassword?channel=v2", "POST", bodyJson = v2Body)
        var token = loginResp?.takeIf { it.optInt("code", -1) == 0 }?.optJSONObject("data")?.optString("token").orEmpty()

        // 2. 回退旧版 /v/api/v1/login
        if (token.isBlank()) {
            val v1Body = JSONObject().apply {
                put("username", user)
                put("password", password)
                put("app_name", "trimemedia-web")
            }.toString()
            loginResp = executeApi(workingBase, "", "/login", "POST", bodyJson = v1Body)
            token = loginResp?.takeIf { it.optInt("code", -1) == 0 }?.optJSONObject("data")?.optString("token").orEmpty()
        }

        if (token.isBlank()) {
            val errMsg = loginResp?.optString("msg").orEmpty().ifBlank { "请检查飞牛影视地址、端口（默认 5666）与账号密码" }
            throw IllegalStateException("飞牛影视登录失败：$errMsg")
        }

        FeiniuAuthRegistry.register(workingBase, token)

        val userInfo = executeApi(workingBase, token, "/user/info", "GET")?.optJSONObject("data")
        val userGuid = userInfo?.optString("guid").orEmpty().ifBlank { user }
        val finalName = displayName.trim().ifBlank { "飞牛影视" }

        MediaServerConfig(
            id = UUID.randomUUID().toString(),
            name = finalName,
            publicServerId = "feiniu_${md5Hex(apiRoot(workingBase)).take(12)}",
            protocol = ServerProtocol.FEINIU,
            baseUrl = workingBase,
            username = user,
            userId = userGuid,
            accessToken = token
        )
    }

    suspend fun pingAndStats(original: MediaServerConfig): MediaServerConfig = withContext(Dispatchers.IO) {
        FeiniuAuthRegistry.register(original.effectiveBaseUrl(), original.accessToken)
        val ping = probeLatency(original.effectiveBaseUrl()) ?: com.prism.player.core.player.ServerPingSummaryLogic.PING_UNREACHABLE
        val sumData = executeApi(original.effectiveBaseUrl(), original.accessToken, "/mediadb/sum", "GET")
            ?.takeIf { it.optInt("code", -1) == 0 }
            ?.optJSONObject("data")
        original.copy(
            lastPingMs = ping,
            movieCount = sumData?.optInt("movie", original.movieCount) ?: original.movieCount,
            seriesCount = sumData?.optInt("tv", original.seriesCount) ?: original.seriesCount
        )
    }

    suspend fun fetchViews(server: MediaServerConfig): List<MediaLibraryView> = withContext(Dispatchers.IO) {
        FeiniuAuthRegistry.register(server.effectiveBaseUrl(), server.accessToken)
        val base = server.effectiveBaseUrl()
        val resp = executeApi(base, server.accessToken, "/mediadb/list", "GET")
            ?.takeIf { it.optInt("code", -1) == 0 }
            ?: executeApi(base, server.accessToken, "/mdb/list", "GET")
                ?.takeIf { it.optInt("code", -1) == 0 }
            ?: return@withContext emptyList()
        val arr = resp.optJSONArray("data") ?: return@withContext emptyList()
        val out = ArrayList<MediaLibraryView>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val guid = o.optString("guid").trim()
            if (guid.isBlank()) continue
            val name = o.optString("title").ifBlank { o.optString("name") }.ifBlank { "媒体库" }
            val cat = o.optString("category", "Mix")
            if (cat.equals("Others", ignoreCase = true)) continue
            val collectionType = when {
                cat.equals("Movie", ignoreCase = true) -> "movies"
                cat.equals("TV", ignoreCase = true) -> "tvshows"
                else -> "mixed"
            }
            val postersArr = o.optJSONArray("posters")
            val firstPoster = postersArr?.optString(0).orEmpty()
            out.add(
                MediaLibraryView(
                    id = guid,
                    name = name,
                    collectionType = collectionType,
                    imageUrl = buildImageUrl(base, firstPoster)
                )
            )
        }
        out
    }

    suspend fun fetchResumeItems(server: MediaServerConfig, limit: Int = 24): List<MediaItem> = withContext(Dispatchers.IO) {
        FeiniuAuthRegistry.register(server.effectiveBaseUrl(), server.accessToken)
        val resp = executeApi(server.effectiveBaseUrl(), server.accessToken, "/play/list", "GET")
            ?.takeIf { it.optInt("code", -1) == 0 } ?: return@withContext emptyList()
        val arr = resp.optJSONArray("data") ?: return@withContext emptyList()
        val out = ArrayList<MediaItem>(minOf(arr.length(), limit))
        for (i in 0 until arr.length()) {
            if (out.size >= limit) break
            val o = arr.optJSONObject(i) ?: continue
            parseItem(server, o)?.let { out.add(it) }
        }
        out
    }

    suspend fun fetchItemsInView(
        server: MediaServerConfig,
        parentId: String?,
        limit: Int = 40,
        startIndex: Int = 0
    ): PagedMediaResult = withContext(Dispatchers.IO) {
        FeiniuAuthRegistry.register(server.effectiveBaseUrl(), server.accessToken)
        val pageSize = limit.coerceIn(1, 200)
        val page = (startIndex / pageSize) + 1
        val body = JSONObject().apply {
            if (!parentId.isNullOrBlank()) put("ancestor_guid", parentId)
            put("tags", JSONObject().apply {
                put("type", JSONArray().apply {
                    put("Movie")
                    put("TV")
                })
            })
            put("sort_type", "DESC")
            put("sort_column", "create_time")
            put("page", page)
            put("page_size", pageSize)
            put("exclude_grouped_video", 1)
        }.toString()
        val resp = executeApi(server.effectiveBaseUrl(), server.accessToken, "/item/list", "POST", bodyJson = body)
            ?.takeIf { it.optInt("code", -1) == 0 } ?: return@withContext PagedMediaResult(emptyList(), 0)
        val data = resp.optJSONObject("data") ?: return@withContext PagedMediaResult(emptyList(), 0)
        val arr = data.optJSONArray("list") ?: JSONArray()
        val total = data.optInt("total", arr.length())
        val out = ArrayList<MediaItem>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            parseItem(server, o)?.let { out.add(it) }
        }
        PagedMediaResult(out, total.coerceAtLeast(out.size))
    }

    suspend fun fetchItemDetail(server: MediaServerConfig, itemId: String): MediaItem? = withContext(Dispatchers.IO) {
        FeiniuAuthRegistry.register(server.effectiveBaseUrl(), server.accessToken)
        val resp = executeApi(server.effectiveBaseUrl(), server.accessToken, "/item/$itemId", "GET")
            ?.takeIf { it.optInt("code", -1) == 0 } ?: return@withContext null
        val data = resp.optJSONObject("data") ?: return@withContext null
        parseItem(server, data)
    }

    suspend fun fetchSeasons(server: MediaServerConfig, seriesId: String): List<MediaSeason> = withContext(Dispatchers.IO) {
        FeiniuAuthRegistry.register(server.effectiveBaseUrl(), server.accessToken)
        val resp = executeApi(server.effectiveBaseUrl(), server.accessToken, "/season/list/$seriesId", "GET")
            ?.takeIf { it.optInt("code", -1) == 0 } ?: return@withContext emptyList()
        val arr = resp.optJSONArray("data") ?: return@withContext emptyList()
        val out = ArrayList<MediaSeason>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val guid = o.optString("guid").trim()
            if (guid.isBlank()) continue
            val num = o.optInt("season_number", i + 1)
            val title = o.optString("title").ifBlank { "第 $num 季" }
            val epCount = o.optInt("episode_count", o.optInt("child_count", 0))
            out.add(MediaSeason(id = guid, name = title, indexNumber = num, episodeCount = epCount))
        }
        out.sortedBy { it.indexNumber }
    }

    suspend fun fetchEpisodes(server: MediaServerConfig, seriesId: String, seasonId: String?): List<MediaItem> = withContext(Dispatchers.IO) {
        FeiniuAuthRegistry.register(server.effectiveBaseUrl(), server.accessToken)
        val targetSeasonId = seasonId?.takeIf { it.isNotBlank() }
            ?: fetchSeasons(server, seriesId).firstOrNull()?.id
            ?: return@withContext emptyList()
        val resp = executeApi(server.effectiveBaseUrl(), server.accessToken, "/episode/list/$targetSeasonId", "GET")
            ?.takeIf { it.optInt("code", -1) == 0 } ?: return@withContext emptyList()
        val arr = resp.optJSONArray("data") ?: return@withContext emptyList()
        val out = ArrayList<MediaItem>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            parseItem(server, o, fallbackSeriesId = seriesId)?.let { out.add(it) }
        }
        out.sortedBy { it.episodeNumber ?: Int.MAX_VALUE }
    }

    suspend fun search(server: MediaServerConfig, query: String, strict: Boolean = false): List<MediaItem> = withContext(Dispatchers.IO) {
        FeiniuAuthRegistry.register(server.effectiveBaseUrl(), server.accessToken)
        val resp = executeApi(server.effectiveBaseUrl(), server.accessToken, "/search/list", "GET", queryParams = mapOf("q" to query.trim()))
            ?.takeIf { it.optInt("code", -1) == 0 } ?: if (strict) error("搜索请求失败") else return@withContext emptyList()
        val arr = resp.optJSONArray("data") ?: if (strict) error("搜索响应异常") else return@withContext emptyList()
        val out = ArrayList<MediaItem>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            parseItem(server, o)?.let { out.add(it) }
        }
        out
    }

    suspend fun resolvePlaySource(server: MediaServerConfig, item: MediaItem): MediaSource = withContext(Dispatchers.IO) {
        FeiniuAuthRegistry.register(server.effectiveBaseUrl(), server.accessToken)
        val base = server.effectiveBaseUrl()
        val infoBody = JSONObject().apply { put("item_guid", item.id) }.toString()
        val infoResp = executeApi(base, server.accessToken, "/play/info", "POST", bodyJson = infoBody)
            ?.takeIf { it.optInt("code", -1) == 0 }
            ?.optJSONObject("data")

        val mediaGuid = infoResp?.optString("media_guid").orEmpty()
            .ifBlank { infoResp?.optJSONObject("item")?.optString("media_guid").orEmpty() }
            .ifBlank { item.id }

        val streamUrl = "${apiRoot(base)}/api/v1/media/range/$mediaGuid"
        val displayTitle = if (!item.seriesName.isNullOrBlank() && item.episodeNumber != null) {
            "${item.seriesName} · 第${item.episodeNumber}集 ${item.name}".trim()
        } else {
            item.name
        }
        MediaSource(
            uri = streamUrl,
            displayName = displayTitle,
            entryUri = streamUrl,
            userAgent = "PrismPlayer/Android",
            authorization = server.accessToken,
            serverId = server.id,
            serverName = server.displayName,
            mediaItemId = item.id,
            mediaSourceId = mediaGuid,
            seriesId = item.seriesId,
            seasonNumber = item.seasonNumber,
            episodeNumber = item.episodeNumber,
            imdbId = item.providerIds.imdbId,
            tmdbId = item.providerIds.tmdbId,
            serverBaseUrl = base,
            serverAccessToken = server.accessToken,
            serverUserId = server.userId,
            serverProtocol = ServerProtocol.FEINIU.name,
            thumbnailUrl = item.backdropUrl.ifBlank { item.primaryUrl }
        )
    }

    suspend fun fetchNativePlayInfoRaw(baseUrl: String, accessToken: String, itemGuid: String): String? =
        withContext(Dispatchers.IO) {
            if (baseUrl.isBlank() || itemGuid.isBlank()) return@withContext null
            FeiniuAuthRegistry.register(baseUrl, accessToken)
            val body = JSONObject().put("item_guid", itemGuid).toString()
            executeApi(baseUrl, accessToken, "/play/info", "POST", bodyJson = body)?.toString()
        }

    suspend fun reportProgress(server: MediaServerConfig, itemId: String, mediaSourceId: String?, positionMs: Long, durationMs: Long) {
        withContext(Dispatchers.IO) {
            val body = JSONObject().apply {
                put("item_guid", itemId)
                if (!mediaSourceId.isNullOrBlank()) put("media_guid", mediaSourceId)
                put("ts", (positionMs / 1000L).coerceAtLeast(0L))
                if (durationMs > 0L) put("duration", durationMs / 1000L)
            }.toString()
            executeApi(server.effectiveBaseUrl(), server.accessToken, "/play/record", "POST", bodyJson = body)
        }
    }

    suspend fun setPlayedStatus(server: MediaServerConfig, itemId: String, played: Boolean): Boolean =
        withContext(Dispatchers.IO) {
            runCatching {
                val body = JSONObject().put("item_guid", itemId).toString()
                val resp = executeApi(
                    server.effectiveBaseUrl(),
                    server.accessToken,
                    "/watched",
                    if (played) "POST" else "DELETE",
                    bodyJson = body
                )
                resp?.optInt("code", -1) == 0
            }.getOrDefault(false)
        }

    private fun parseItem(server: MediaServerConfig, o: JSONObject, fallbackSeriesId: String? = null): MediaItem? {
        val guid = o.optString("guid").trim()
        if (guid.isBlank()) return null
        val base = server.effectiveBaseUrl()
        val rawType = o.optString("type", "Video")
        val type = when {
            rawType.equals("Movie", true) -> "Movie"
            rawType.equals("TV", true) -> "Series"
            rawType.equals("Episode", true) -> "Episode"
            rawType.equals("Season", true) -> "Season"
            else -> "Movie"
        }
        val title = o.optString("title").ifBlank { o.optString("original_title") }.ifBlank { "未命名" }
        val tvTitle = o.optString("tv_title").takeIf { it.isNotBlank() }
        val rawPoster = o.optString("poster").ifBlank { o.optString("posters") }
        val rawBackdrop = o.optString("backdrops").ifBlank { o.optString("backdrop") }
        val primaryUrl = buildImageUrl(base, rawPoster)
        val backdropUrl = buildImageUrl(base, rawBackdrop).ifBlank { primaryUrl }
        val release = o.optString("release_date").ifBlank { o.optString("air_date") }
        val year = release.take(4).toIntOrNull()
        val vote = o.optString("vote_average").toDoubleOrNull()?.takeIf { it > 0.0 }
        val durationSec = o.optLong("duration", 0L).coerceAtLeast(0L)
        val tsSec = o.optLong("ts", 0L).coerceAtLeast(0L)
        val watched = o.optInt("watched", 0) == 1
        val trimId = o.optString("trim_id")
        val tmdbId = if (trimId.startsWith("tt") || trimId.startsWith("tm")) trimId.drop(2) else null
        val imdbId = o.optString("imdb_id").takeIf { it.isNotBlank() }
        val seasonNum = if (o.has("season_number") && !o.isNull("season_number")) o.optInt("season_number") else null
        val episodeNum = if (o.has("episode_number") && !o.isNull("episode_number")) o.optInt("episode_number") else null

        return MediaItem(
            id = guid,
            name = title,
            type = type,
            year = year,
            overview = o.optString("overview"),
            rating = vote,
            primaryUrl = primaryUrl,
            heroPrimaryUrl = primaryUrl,
            backdropUrl = backdropUrl,
            heroBackdropUrl = backdropUrl,
            seriesId = o.optString("parent_guid").takeIf { it.isNotBlank() && type == "Episode" } ?: fallbackSeriesId,
            seriesName = tvTitle,
            seriesPoster = primaryUrl,
            seasonNumber = seasonNum,
            episodeNumber = episodeNum,
            runTimeTicks = durationSec * 10_000_000L,
            playbackPositionTicks = tsSec * 10_000_000L,
            isPlayed = watched,
            premiereDate = release.takeIf { it.isNotBlank() },
            serverId = server.id,
            providerIds = MediaProviderIds(tmdbId = tmdbId, imdbId = imdbId)
        )
    }
}
