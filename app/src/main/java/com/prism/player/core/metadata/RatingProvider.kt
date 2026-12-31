package com.prism.player.core.metadata

import android.util.LruCache
import com.prism.player.core.server.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class MultiSourceRatings(
    val doubanScore: Double? = null,
    val doubanUrl: String? = null,
    val tmdbScore: Double? = null,
    val tmdbUrl: String? = null,
    val imdbScore: Double? = null,
    val imdbUrl: String? = null,
    val rottenTomatoesScore: Int? = null
) {
    val hasAny: Boolean
        get() = doubanScore != null || tmdbScore != null || imdbScore != null || rottenTomatoesScore != null
}

/** 详情页评分完整包：ratings 用于主评分行，extra 为 MDBList 的烂番茄/爆米花/Trakt/Letterboxd/MC 等百分比来源。 */
data class RatingBundle(
    val ratings: MultiSourceRatings,
    val extra: Map<String, Double> = emptyMap()
)

object RatingProvider {
    // 海报角标并发额度（与详情评分互不阻塞）
    private val posterSlots = kotlinx.coroutines.sync.Semaphore(2)
    private val activePriorityDoubanCount = java.util.concurrent.atomic.AtomicInteger(0)
    private const val BADGE_POSITIVE_TTL_MS = 24L * 60 * 60 * 1000L
    private const val BADGE_NEGATIVE_TTL_MS = 3L * 60 * 1000L
    private const val BADGE_DISK_TTL_MS = 24L * 60 * 60 * 1000L
    private const val BADGE_STALE_DISK_KEEP_MS = 30L * 24 * 60 * 60 * 1000L
    private val badgeCache = LruCache<String, Pair<Long, Double?>>(600)

    // 详情页评分持久缓存：TMDB/IMDb/豆瓣/MDBList 全部写入同一份磁盘快照，进详情先同步回填再后台刷新。
    private const val DETAIL_FRESH_MS = 12L * 60 * 60 * 1000L
    private const val DETAIL_KEEP_MS = 30L * 24 * 60 * 60 * 1000L
    private const val DOUBAN_FRESH_MS = 7L * 24 * 60 * 60 * 1000L
    private val detailCache = LruCache<String, Pair<Long, RatingBundle>>(400)
    // MDBList 在部分网络下不可达时不能让详情其他评分跟着干等，放后台补齐。
    private val backgroundScope = kotlinx.coroutines.CoroutineScope(
        kotlinx.coroutines.SupervisorJob() + Dispatchers.IO
    )

    private fun badgeKey(item: MediaItem, settings: com.prism.player.core.settings.PrismSettings): String =
        "${item.serverId}:${item.id}:${item.providerIds.doubanId.orEmpty()}:${item.providerIds.tmdbId.orEmpty()}:${settings.showDoubanRating}:${settings.tmdbApiKey.isNotEmpty()}:${settings.mdbListApiKey.isNotEmpty()}"

    private fun badgePrefs(context: android.content.Context) =
        context.applicationContext.getSharedPreferences("poster_badge_score_v1", android.content.Context.MODE_PRIVATE)

    private fun detailPrefs(context: android.content.Context) =
        context.applicationContext.getSharedPreferences("detail_rating_cache_v1", android.content.Context.MODE_PRIVATE)

    // The server ID and item ID are stable before ProviderIds arrive in the detail request.
    private fun detailKey(item: MediaItem): String =
        if (item.serverId.isNullOrBlank() || item.id.isBlank()) legacyKey(item)
        else "media|${item.serverId}|${item.id}"

    private val updates = LruCache<String, kotlinx.coroutines.flow.MutableStateFlow<RatingBundle?>>(500)
    @Synchronized
    private fun signal(key: String) = updates.get(key)
        ?: kotlinx.coroutines.flow.MutableStateFlow<RatingBundle?>(null).also { updates.put(key, it) }

    fun ratingUpdates(item: MediaItem): kotlinx.coroutines.flow.StateFlow<RatingBundle?> = signal(detailKey(item))

    @Synchronized
    fun clearDetailCache() {
        detailCache.evictAll()
        badgeCache.evictAll()
        MdbRatings.resetTransientState()
    }

    private fun legacyKey(item: MediaItem): String {
        val p = item.providerIds
        return listOf(
            p.doubanId.orEmpty(),
            p.tmdbId.orEmpty(),
            p.imdbId.orEmpty(),
            item.name.trim(),
            (item.year ?: 0).toString(),
            item.type.lowercase()
        ).joinToString("|")
    }

    private fun JSONObject.optScore(name: String): Double? {
        if (!has(name) || isNull(name)) return null
        val v = optDouble(name, Double.NaN)
        return v.takeIf { !it.isNaN() && it.isFinite() && it > 0.0 && it <= 100.0 }
    }

    private fun readDiskBadge(prefs: android.content.SharedPreferences, key: String): Pair<Long, Double?>? {
        val raw = prefs.getString(key.hashCode().toString(), null) ?: return null
        val o = runCatching { JSONObject(raw) }.getOrNull() ?: return null
        if (o.optString("key") != key) return null
        val time = o.optLong("time", 0L)
        val score = o.optDouble("score", Double.NaN).takeIf { !it.isNaN() && it > 0.0 && it <= 10.0 }
        return time to score
    }

    private fun writeDiskBadge(prefs: android.content.SharedPreferences, key: String, score: Double) {
        val editor = prefs.edit()
        val all = prefs.all
        if (all.size >= 450) {
            // 淘汰时间最久的一批记录，避免无界增长。
            val oldest = all.entries.mapNotNull { (k, v) ->
                val t = runCatching { JSONObject(v as? String ?: "").optLong("time", 0L) }.getOrDefault(0L)
                k to t
            }.sortedBy { it.second }.take(60)
            oldest.forEach { editor.remove(it.first) }
        }
        editor.putString(
            key.hashCode().toString(),
            JSONObject().put("key", key).put("score", score).put("time", System.currentTimeMillis()).toString()
        ).apply()
    }

    private fun readDiskDetail(prefs: android.content.SharedPreferences, key: String): Pair<Long, RatingBundle>? {
        val raw = prefs.getString(key.hashCode().toString(), null) ?: return null
        val o = runCatching { JSONObject(raw) }.getOrNull() ?: return null
        if (o.optString("key") != key) return null
        val time = o.optLong("time", 0L)
        val extraObj = o.optJSONObject("extra")
        val extra = buildMap {
            if (extraObj != null) {
                for (k in extraObj.keys()) extraObj.optScore(k)?.let { put(k, it) }
            }
        }
        val ratings = MultiSourceRatings(
            doubanScore = o.optScore("douban"),
            doubanUrl = o.optString("doubanUrl").ifBlank { null },
            tmdbScore = o.optScore("tmdb"),
            tmdbUrl = o.optString("tmdbUrl").ifBlank { null },
            imdbScore = o.optScore("imdb"),
            imdbUrl = o.optString("imdbUrl").ifBlank { null },
            rottenTomatoesScore = o.optScore("tomatoes")?.toInt()
        )
        return time to RatingBundle(ratings, extra)
    }

    private fun writeDiskDetail(prefs: android.content.SharedPreferences, key: String, bundle: RatingBundle, now: Long) {
        val editor = prefs.edit()
        val all = prefs.all
        if (all.size >= 500 && key.hashCode().toString() !in all.keys) {
            val oldest = all.entries.mapNotNull { (k, v) ->
                val t = runCatching { JSONObject(v as? String ?: "").optLong("time", 0L) }.getOrDefault(0L)
                k to t
            }.sortedBy { it.second }.take(60)
            oldest.forEach { editor.remove(it.first) }
        }
        val r = bundle.ratings
        val extraObj = JSONObject()
        bundle.extra.forEach { (k, v) -> if (v.isFinite() && v > 0.0) extraObj.put(k, v) }
        val o = JSONObject().put("key", key).put("time", now)
        r.doubanScore?.let { o.put("douban", it) }
        r.doubanUrl?.takeIf { it.isNotBlank() }?.let { o.put("doubanUrl", it) }
        r.tmdbScore?.let { o.put("tmdb", it) }
        r.tmdbUrl?.takeIf { it.isNotBlank() }?.let { o.put("tmdbUrl", it) }
        r.imdbScore?.let { o.put("imdb", it) }
        r.imdbUrl?.takeIf { it.isNotBlank() }?.let { o.put("imdbUrl", it) }
        if (extraObj.length() > 0) o.put("extra", extraObj)
        editor.putString(key.hashCode().toString(), o.toString()).apply()
        detailCache.put(key, now to bundle)
    }

    private fun mergeExtrasIntoCache(context: android.content.Context, item: MediaItem, extras: Map<String, Double>) {
        if (extras.isEmpty()) return
        val appCtx = context.applicationContext
        val key = detailKey(item)
        val now = System.currentTimeMillis()
        val existing = cachedBundle(appCtx, item)?.second ?: RatingBundle(MultiSourceRatings(), emptyMap())
        val r = existing.ratings
        val merged = RatingBundle(
            ratings = r.copy(
                tmdbScore = r.tmdbScore ?: extras["tmdb"],
                imdbScore = r.imdbScore ?: extras["imdb"]
            ),
            extra = existing.extra + extras
        )
        persistBundle(appCtx, key, merged, now)
    }

    /** 同步读取已缓存详情评分（内存优先，其次 SharedPreferences 持久缓存）；进入详情页/首页大图时零延迟先显示旧值。 */
    fun cachedBundle(context: android.content.Context, item: MediaItem): Pair<Long, RatingBundle>? {
        val key = detailKey(item)
        val mem = detailCache.get(key)
        if (mem != null) return mem
        val disk = readDiskDetail(detailPrefs(context), key) ?: readDiskDetail(detailPrefs(context), legacyKey(item)) ?: return null
        if (System.currentTimeMillis() - disk.first !in 0..DETAIL_KEEP_MS) return null
        detailCache.put(key, disk)
        return disk
    }

    @Synchronized
    private fun persistBundle(context: android.content.Context, key: String, bundle: RatingBundle, now: Long) {
        val old = detailCache.get(key)?.second
        val merged = if (old == null) bundle else RatingBundle(
            bundle.ratings.copy(
                doubanScore = bundle.ratings.doubanScore ?: old.ratings.doubanScore,
                doubanUrl = if (bundle.ratings.doubanScore != null) bundle.ratings.doubanUrl else old.ratings.doubanUrl ?: bundle.ratings.doubanUrl,
                tmdbScore = bundle.ratings.tmdbScore ?: old.ratings.tmdbScore,
                imdbScore = bundle.ratings.imdbScore ?: old.ratings.imdbScore
            ), old.extra + bundle.extra
        )
        detailCache.put(key, now to merged)
        signal(key).value = merged
        runCatching { writeDiskDetail(detailPrefs(context), key, merged, now) }
    }

    private fun posterBest(bundle: RatingBundle, settings: com.prism.player.core.settings.PrismSettings): Double? {
        val r = bundle.ratings
        return (if (settings.showDoubanRating) r.doubanScore else null)
            ?: r.tmdbScore
            ?: bundle.extra["tmdb"]
            ?: r.imdbScore ?: bundle.extra["imdb"]
    }

    // ---- 海报评分角标 ----

    /** 同步读取已缓存海报评分（内存优先，其次 SharedPreferences 持久缓存 / 详情评分快照），供列表滑回时立即恢复显示。 */
    fun cachedPosterScore(context: android.content.Context, item: MediaItem, settings: com.prism.player.core.settings.PrismSettings): Double? {
        val key = badgeKey(item, settings)
        val now = System.currentTimeMillis()
        cachedBundle(context, item)?.let { posterBest(it.second, settings) }?.let { return it }
        badgeCache.get(key)?.second?.let { return it }
        val disk = readDiskBadge(badgePrefs(context), key)
        if (disk != null && now - disk.first in 0..BADGE_STALE_DISK_KEEP_MS && disk.second != null) {
            badgeCache.put(key, disk)
            return disk.second
        }
        return disk?.second?.takeIf { now - disk.first in 0..BADGE_STALE_DISK_KEEP_MS }
    }

    suspend fun posterScore(context: android.content.Context, item: MediaItem, settings: com.prism.player.core.settings.PrismSettings): Double? {
        val appContext = context.applicationContext
        val key = badgeKey(item, settings)
        val prefs = badgePrefs(appContext)
        posterSlots.acquire()
        try {
            val now = System.currentTimeMillis()
            badgeCache.get(key)?.let { (t, cachedScore) ->
                val ttl = if (cachedScore != null) BADGE_POSITIVE_TTL_MS else BADGE_NEGATIVE_TTL_MS
                if (now - t in 0..ttl && cachedScore != null) return cachedScore
            }
            val disk = readDiskBadge(prefs, key)
            if (disk != null && disk.second != null && now - disk.first in 0..BADGE_DISK_TTL_MS) {
                badgeCache.put(key, disk)
                return disk.second
            }
            // 详情页已经拉过并持久化的评分：直接复用
            cachedBundle(appContext, item)?.let { (t, bundle) ->
                val best = posterBest(bundle, settings)
                if (best != null && now - t in 0..BADGE_DISK_TTL_MS) {
                    badgeCache.put(key, now to best)
                    runCatching { writeDiskBadge(prefs, key, best) }
                    return best
                }
            }
            val pid = item.providerIds
            val tmdbId = pid.tmdbId?.takeIf { it.isNotEmpty() && it.all(Char::isDigit) }
            val tmdbType = if (item.type.equals("Series", true)) "tv" else "movie"
            val canTmdb = settings.tmdbApiKey.isNotBlank() && tmdbId != null &&
                (item.type.equals("Movie", true) || item.type.equals("Series", true))
            val live = withContext(Dispatchers.IO) {
                coroutineScope {
                    val doubanJob = if (settings.showDoubanRating) async {
                        // 首页大图/详情页正在查豆瓣时，海报角标礼让一下再发请求，避免抢占限流额度
                        var waited = 0L
                        while (activePriorityDoubanCount.get() > 0 && waited < 1500L) {
                            kotlinx.coroutines.delay(120L)
                            waited += 120L
                        }
                        runCatching { queryDoubanCached(appContext, item, highPriority = false).first }.getOrNull()
                    } else null
                    val tmdbJob = if (canTmdb) async {
                        runCatching { tmdbScoreCached(tmdbType, tmdbId!!, settings.tmdbApiKey) }.getOrNull()
                    } else null
                    val d = doubanJob?.await()
                    val t = tmdbJob?.await()
                    Pair(d, t)
                }
            }
            val liveDouban = live.first
            val liveTmdb = live.second
            if (liveDouban != null || liveTmdb != null) {
                mergeIntoDetailCache(appContext, item, liveDouban, liveTmdb)
            }
            val best = (if (settings.showDoubanRating) liveDouban else null) ?: liveTmdb
            if (best != null && best.isFinite() && best > 0.0) {
                badgeCache.put(key, now to best)
                runCatching { writeDiskBadge(prefs, key, best) }
                return best
            }
            // 网络请求失败时不把已缓存的好分数抹成 null，继续沿用磁盘旧值（stale-while-revalidate）。
            val fallback = disk?.second ?: cachedBundle(appContext, item)?.let { posterBest(it.second, settings) }
            // 仅在非豆瓣全局冷却期才写入空结果缓存，避免被限流连累的片子在冷却结束后仍长时间不重试
            if (fallback != null || System.currentTimeMillis() >= globalDoubanCooldownUntilMs) {
                badgeCache.put(key, now to fallback)
            }
            return fallback
        } finally { posterSlots.release() }
    }

    /** 海报角标顺手拉到的分数并入详情评分快照，详情页打开即可直接显示，不用再等网络。 */
    private fun mergeIntoDetailCache(
        appContext: android.content.Context,
        item: MediaItem,
        douban: Double?,
        tmdb: Double?
    ) {
        if (douban == null && tmdb == null) return
        val key = detailKey(item)
        val now = System.currentTimeMillis()
        val existing = cachedBundle(appContext, item)?.second
            ?: RatingBundle(MultiSourceRatings(), emptyMap())
        val r = existing.ratings
        val merged = existing.copy(
            ratings = r.copy(
                doubanScore = r.doubanScore ?: douban,
                tmdbScore = r.tmdbScore ?: tmdb
            )
        )
        persistBundle(appContext, key, merged, now)
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    @Volatile private var sessionCookie = ""
    @Volatile private var cookieLoaded = false
    private val _cookieVersion = kotlinx.coroutines.flow.MutableStateFlow(0)
    val cookieVersion: kotlinx.coroutines.flow.StateFlow<Int> = _cookieVersion
    private fun ensureCookieLoaded(context: android.content.Context) {
        if (cookieLoaded) return
        cookieLoaded = true
        val saved = context.applicationContext
            .getSharedPreferences("prism_douban_prefs", android.content.Context.MODE_PRIVATE)
            .getString("douban_cookie", "")
            .orEmpty()
        if (saved.isNotBlank() && sessionCookie.isBlank()) {
            sessionCookie = saved
        }
    }
    fun setDoubanCookie(value: String, context: android.content.Context? = null) {
        val raw = value.replace("\r", "").replace("\n", "").replace("\t", " ").trim()
            .replaceFirst(Regex("^Cookie\\s*:\\s*", RegexOption.IGNORE_CASE), "")
            .trim()
        val clean = if (raw.isBlank()) {
            ""
        } else {
            raw.split(';')
                .mapNotNull { part ->
                    val seg = part.filter { c -> c.code in 32..126 }.trim()
                    seg.takeIf { it.isNotEmpty() }
                }
                .joinToString("; ")
                .take(16384)
        }
        sessionCookie = clean
        cookieLoaded = true
        cookieCooldownUntilMs = 0L
        globalDoubanCooldownUntilMs = 0L
        consecutiveDoubanBlocks = 0
        doubanMissCache.evictAll()
        context?.applicationContext?.let { appCtx ->
            appCtx.getSharedPreferences("prism_douban_prefs", android.content.Context.MODE_PRIVATE)
                .edit()
                .putString("douban_cookie", clean)
                .apply()
        }
        _cookieVersion.value = _cookieVersion.value + 1
    }
    fun hasCookie(context: android.content.Context? = null): Boolean {
        if (context != null) ensureCookieLoaded(context)
        return sessionCookie.isNotEmpty()
    }
    fun cookieCharCount(context: android.content.Context): Int {
        ensureCookieLoaded(context)
        return sessionCookie.length
    }

    fun exportCookie(context: android.content.Context): String {
        ensureCookieLoaded(context)
        return sessionCookie
    }

    fun importCookie(context: android.content.Context, value: String) {
        setDoubanCookie(value, context)
    }

    // 豆瓣限流保护：可取消协程 QPS 节流 + 403/418/429 熔断冷却 + Cookie 被拒自动回退免 Cookie 接口
    private val doubanPaceMutex = kotlinx.coroutines.sync.Mutex()
    @Volatile private var lastDoubanReqAtMs = 0L
    @Volatile private var cookieCooldownUntilMs = 0L
    @Volatile private var globalDoubanCooldownUntilMs = 0L
    @Volatile private var consecutiveDoubanBlocks = 0
    private val doubanMissCache = LruCache<String, Long>(300)
    private const val DOUBAN_MISS_TTL_MS = 2L * 60 * 1000L

    private data class DoubanHttpResult(
        val body: String? = null,
        val httpCode: Int = 0,
        val riskBlocked: Boolean = false,
        val networkError: Boolean = false
    )

    private data class DoubanScoreFetchResult(
        val score: Double? = null,
        val confirmedNoScore: Boolean = false,
        val blockedOrError: Boolean = false
    )

    private data class DoubanSearchResult(
        val hit: Pair<Double, String>? = null,
        val gotValidJson: Boolean = false,
        val confirmedNoScore: Boolean = false,
        val blockedOrError: Boolean = false
    )

    private data class DoubanQueryOutcome(
        val score: Double? = null,
        val url: String? = null,
        val blockedOrError: Boolean = false
    )

    private val doubanAnonClient = client.newBuilder().followRedirects(true).followSslRedirects(true).build()
    private val doubanCookieClient = client.newBuilder().followRedirects(true).followSslRedirects(true)
        .addInterceptor { chain ->
            val req = chain.request()
            val cookie = sessionCookie
            val attach = cookie.isNotBlank() && req.url.isHttps && req.url.port == 443 &&
                req.url.host in setOf("m.douban.com", "movie.douban.com", "www.douban.com")
            chain.proceed(if (attach) req.newBuilder().header("Cookie", cookie).build() else req)
        }.build()

    private fun isDoubanRiskResponse(code: Int, finalUrl: String, body: String): Boolean {
        if (code == 403 || code == 418 || code == 429) return true
        if (finalUrl.contains("sec.douban.com", ignoreCase = true) ||
            finalUrl.contains("accounts.douban.com", ignoreCase = true)) return true
        if (body.length < 4096 && (
                body.contains("sec.douban.com", ignoreCase = true) ||
                body.contains("检测到有异常请求") ||
                body.contains("禁止访问"))) return true
        return false
    }

    private suspend fun paceDoubanRequest(withCookie: Boolean) {
        val minGapMs = if (withCookie) 550L else 350L
        doubanPaceMutex.withLock {
            val now = System.currentTimeMillis()
            val waitMs = (lastDoubanReqAtMs + minGapMs) - now
            if (waitMs > 0L) {
                kotlinx.coroutines.delay(waitMs)
            }
            lastDoubanReqAtMs = System.currentTimeMillis()
        }
    }

    private suspend fun executeDoubanHttp(req: Request, bypassGlobalCooldown: Boolean = false): DoubanHttpResult {
        val now = System.currentTimeMillis()
        if (!bypassGlobalCooldown && now < globalDoubanCooldownUntilMs) {
            return DoubanHttpResult(riskBlocked = true)
        }

        val tryCookie = sessionCookie.isNotBlank() && now >= cookieCooldownUntilMs
        if (tryCookie) {
            paceDoubanRequest(withCookie = true)
            val cookieOutcome = runCatching {
                doubanCookieClient.newCall(req).execute().use { resp ->
                    val finalUrl = resp.request.url.toString()
                    val body = resp.body?.string().orEmpty()
                    Triple(resp.code, finalUrl, body)
                }
            }
            val triple = cookieOutcome.getOrNull()
            if (triple != null) {
                val (code, finalUrl, body) = triple
                if (code in 200..299 && !isDoubanRiskResponse(code, finalUrl, body)) {
                    consecutiveDoubanBlocks = 0
                    return DoubanHttpResult(body = body, httpCode = code)
                }
                if (isDoubanRiskResponse(code, finalUrl, body)) {
                    // Cookie 触发风控/失效：自动冷却 10 分钟，并立刻降级走免 Cookie 公共接口重试
                    cookieCooldownUntilMs = System.currentTimeMillis() + 10L * 60_000L
                } else {
                    return DoubanHttpResult(httpCode = code)
                }
            } else if (cookieOutcome.exceptionOrNull() is kotlinx.coroutines.CancellationException) {
                throw cookieOutcome.exceptionOrNull()!!
            }
        }

        // 免 Cookie 公共接口（或 Cookie 被拒后的自动降级）
        val anonNow = System.currentTimeMillis()
        if (!bypassGlobalCooldown && anonNow < globalDoubanCooldownUntilMs) {
            return DoubanHttpResult(riskBlocked = true)
        }
        paceDoubanRequest(withCookie = false)
        val anonOutcome = runCatching {
            doubanAnonClient.newCall(req).execute().use { resp ->
                val finalUrl = resp.request.url.toString()
                val body = resp.body?.string().orEmpty()
                Triple(resp.code, finalUrl, body)
            }
        }
        val anonTriple = anonOutcome.getOrNull()
        if (anonTriple == null) {
            val ex = anonOutcome.exceptionOrNull()
            if (ex is kotlinx.coroutines.CancellationException) throw ex
            return DoubanHttpResult(networkError = true)
        }
        val (code, finalUrl, body) = anonTriple
        if (isDoubanRiskResponse(code, finalUrl, body)) {
            consecutiveDoubanBlocks = (consecutiveDoubanBlocks + 1).coerceAtMost(4)
            val backoffMs = when (consecutiveDoubanBlocks) {
                1 -> 60_000L
                2 -> 180_000L
                else -> 600_000L
            }
            globalDoubanCooldownUntilMs = System.currentTimeMillis() + backoffMs
            return DoubanHttpResult(httpCode = code, riskBlocked = true)
        }
        if (code in 200..299) {
            consecutiveDoubanBlocks = 0
            return DoubanHttpResult(body = body, httpCode = code)
        }
        return DoubanHttpResult(httpCode = code)
    }

    suspend fun testDoubanConnection(context: android.content.Context): String = withContext(Dispatchers.IO) {
        ensureCookieLoaded(context)
        val hadCookie = hasCookie(context)
        val preNow = System.currentTimeMillis()
        val prevGlobalSec = ((globalDoubanCooldownUntilMs - preNow) / 1000L).coerceAtLeast(0L)
        // 手动测试时临时放行冷却以便验证当前实时状态
        cookieCooldownUntilMs = 0L
        globalDoubanCooldownUntilMs = 0L
        val directRes = runCatching { fetchDoubanScoreById("3001114", preferTv = false, bypassCooldown = true) }.getOrNull()
        val searchRes = runCatching { queryDoubanRexxarSearch("沙丘", 2021, preferTv = false, bypassCooldown = true) }.getOrNull()
        val directScore = directRes?.score
        val searchScore = searchRes?.hit?.first
        val now = System.currentTimeMillis()
        val cookieFallbackUsed = hadCookie && now < cookieCooldownUntilMs
        val globalBlocked = now < globalDoubanCooldownUntilMs
        val cooldownNote = if (prevGlobalSec > 0L) "（已解除原 ${prevGlobalSec}s 冷却）" else ""
        fun fmt(v: Double) = String.format(java.util.Locale.US, "%.1f", v)
        when {
            directScore != null && searchScore != null && cookieFallbackUsed ->
                "Cookie 触发风控已自动降级，免 Cookie 通道正常（直查 ${fmt(directScore)} / 搜索 ${fmt(searchScore)}）$cooldownNote"
            directScore != null && searchScore != null -> {
                val mode = if (hadCookie) "Cookie 模式" else "免 Cookie 公共接口"
                "$mode 连通正常（沙丘直查 ${fmt(directScore)} / 搜索 ${fmt(searchScore)}）$cooldownNote"
            }
            directScore != null && searchScore == null -> {
                val reason = when {
                    globalBlocked -> {
                        val sec = ((globalDoubanCooldownUntilMs - now) / 1000L).coerceAtLeast(1L)
                        "搜索触发风控，冷却约 ${sec}s"
                    }
                    searchRes?.blockedOrError == true -> "搜索被限流或网络异常"
                    else -> "搜索未返回匹配结果"
                }
                "直查正常（沙丘 ${fmt(directScore)}），但搜索接口受限（$reason），无豆瓣ID的影片可能暂不出分"
            }
            searchScore != null -> {
                val mode = if (hadCookie && !cookieFallbackUsed) "Cookie 模式" else "免 Cookie 通道"
                "$mode 搜索正常（沙丘 ${fmt(searchScore)}）$cooldownNote"
            }
            globalBlocked -> {
                val sec = ((globalDoubanCooldownUntilMs - now) / 1000L).coerceAtLeast(1L)
                "触发豆瓣风控，已自动进入保护冷却（约 ${sec}s 后恢复），请稍后再试"
            }
            else -> "连接失败或被限流，请检查网络或清除/更新 Cookie"
        }
    }
    @Volatile private var customTmdbBaseUrl: String = ""
    fun setTmdbBaseUrl(url: String) {
        customTmdbBaseUrl = url.trim()
    }

    private val tmdbCache = LruCache<String, Double>(160)

    private suspend fun queryDoubanCached(
        context: android.content.Context,
        item: MediaItem,
        highPriority: Boolean = true
    ): Pair<Double?, String?> {
        ensureCookieLoaded(context)
        val pid = item.providerIds
        val cacheKey = "${pid.doubanId.orEmpty()}|${pid.imdbId.orEmpty()}|${item.name}|${item.year ?: 0}|${item.type}"
        val prefs = context.getSharedPreferences("rating_cache_v2", android.content.Context.MODE_PRIVATE)
        val key = java.util.UUID.nameUUIDFromBytes(cacheKey.toByteArray()).toString()
        val legacy = java.util.UUID.nameUUIDFromBytes("${pid.doubanId.orEmpty()}|${item.name}|${item.year ?: 0}".toByteArray()).toString()
        val cached = runCatching { JSONObject(prefs.getString(key, null) ?: prefs.getString(legacy, null) ?: "") }.getOrNull()
        val cachedScore = cached?.optDouble("score", Double.NaN)?.takeIf { it > 0 && it <= 10 }
        val fallbackUrl = pid.doubanId?.takeIf { it.isNotBlank() }?.let { "https://movie.douban.com/subject/$it/" }
        val cachedUrl = cached?.optString("url")?.ifBlank { null } ?: fallbackUrl
        val now = System.currentTimeMillis()
        val age = now - (cached?.optLong("time") ?: 0L)
        if (cachedScore != null && age in 0L..DOUBAN_FRESH_MS) return cachedScore to cachedUrl
        if (now < globalDoubanCooldownUntilMs) return cachedScore to cachedUrl
        val missAt = doubanMissCache.get(key)
        if (missAt != null && now - missAt in 0L..DOUBAN_MISS_TTL_MS) return cachedScore to cachedUrl
        val preferTv = when {
            item.type.equals("Series", true) -> true
            item.type.equals("Movie", true) -> false
            else -> null
        }
        if (highPriority) activePriorityDoubanCount.incrementAndGet()
        val live = try {
            queryDoubanPublic(item.name, item.year, pid.doubanId, pid.imdbId, preferTv)
        } finally {
            if (highPriority) activePriorityDoubanCount.decrementAndGet()
        }
        val liveScore = live.score
        val url = live.takeIf { it.score != null }?.url ?: cachedUrl
        if (liveScore != null) {
            doubanMissCache.remove(key)
            runCatching {
                val editor = prefs.edit()
                val keys = prefs.all.keys
                if (keys.size >= 500 && key !in keys) editor.remove(keys.first())
                editor.putString(key, JSONObject().put("score", liveScore).put("url", url)
                    .put("time", System.currentTimeMillis()).toString()).apply()
            }
        } else if (!live.blockedOrError && System.currentTimeMillis() >= globalDoubanCooldownUntilMs) {
            // 仅当豆瓣正常返回且确实无匹配/暂无评分时才写入短时负缓存；被风控或网络波动连累时不拉黑
            doubanMissCache.put(key, System.currentTimeMillis())
        }
        return (liveScore ?: cachedScore) to url
    }

    @Synchronized
    private fun emitPartialScore(
        context: android.content.Context,
        item: MediaItem,
        douban: Pair<Double?, String?>? = null,
        tmdb: Double? = null
    ) {
        val dScore = douban?.first
        if (dScore == null && tmdb == null) return
        val appCtx = context.applicationContext
        val key = detailKey(item)
        val existing = cachedBundle(appCtx, item)?.second ?: RatingBundle(MultiSourceRatings(), emptyMap())
        val r = existing.ratings
        val pid = item.providerIds
        val encodedTitle = URLEncoder.encode(item.name, "UTF-8")
        val tmdbType = if (item.type.equals("Series", true)) "tv" else "movie"
        val partial = RatingBundle(
            ratings = r.copy(
                doubanScore = dScore ?: r.doubanScore,
                doubanUrl = (if (dScore != null) douban.second else null)
                    ?: r.doubanUrl
                    ?: "https://search.douban.com/movie/subject_search?search_text=$encodedTitle",
                tmdbScore = tmdb ?: r.tmdbScore,
                tmdbUrl = r.tmdbUrl
                    ?: pid.tmdbId?.takeIf { it.isNotBlank() }?.let { "https://www.themoviedb.org/$tmdbType/$it" }
                    ?: "https://www.themoviedb.org/search?query=$encodedTitle"
            ),
            extra = existing.extra
        )
        persistBundle(appCtx, key, partial, System.currentTimeMillis())
    }

    /**
     * 首页轮播等列表批量预取评分：优先顺序发起并发请求，受信号量限流，单个失败不影响其余条目。
     */
    suspend fun prefetchBatchRatings(
        items: List<MediaItem>,
        enableDouban: Boolean,
        tmdbApiKey: String,
        mdbListApiKey: String,
        context: android.content.Context,
        maxConcurrency: Int = 3
    ) {
        if (items.isEmpty()) return
        if (!enableDouban && tmdbApiKey.isBlank() && mdbListApiKey.isBlank()) return
        val appContext = context.applicationContext
        val sem = kotlinx.coroutines.sync.Semaphore(maxConcurrency.coerceIn(1, 6))
        withContext(Dispatchers.IO) {
            coroutineScope {
                items.distinctBy { it.serverId to it.id }.forEachIndexed { idx, target ->
                    launch {
                        sem.acquire()
                        try {
                            fetchAllRatings(
                                item = target,
                                enableDouban = enableDouban,
                                tmdbApiKey = tmdbApiKey,
                                mdbListApiKey = mdbListApiKey,
                                context = appContext,
                                highPriority = idx == 0
                            )
                        } catch (cancel: kotlinx.coroutines.CancellationException) {
                            throw cancel
                        } catch (_: Exception) {
                            // Best-effort prefetch
                        } finally {
                            sem.release()
                        }
                    }
                }
            }
        }
    }

    /** 兼容旧调用：只取豆瓣 + TMDB（不带 MDBList）。 */
    suspend fun fetchRatings(
        item: MediaItem,
        enableDouban: Boolean,
        tmdbApiKey: String,
        context: android.content.Context
    ): MultiSourceRatings = fetchAllRatings(item, enableDouban, tmdbApiKey, "", context).ratings

    /**
     * 详情页统一评分入口：先命中持久化快照秒出，过期后并行刷新 豆瓣 / TMDB直连 / MDBList。
     * 任一来源失败都保留旧值，绝不把已显示的评分抹空。
     */
    suspend fun fetchAllRatings(
        item: MediaItem,
        enableDouban: Boolean,
        tmdbApiKey: String,
        mdbListApiKey: String,
        context: android.content.Context,
        highPriority: Boolean = true
    ): RatingBundle {
        val appContext = context.applicationContext
        val key = detailKey(item)
        val now = System.currentTimeMillis()
        val cached = cachedBundle(appContext, item)
        val base = cached?.second
        val pid = item.providerIds
        val tmdbId = pid.tmdbId?.takeIf { it.isNotEmpty() && it.all(Char::isDigit) }
        val tmdbType = if (item.type.equals("Series", true)) "tv" else "movie"
        val canTmdb = tmdbApiKey.isNotBlank() && tmdbId != null &&
            (item.type.equals("Movie", true) || item.type.equals("Series", true))
        val baseR = base?.ratings
        val allCovered = (base != null) && (!enableDouban || baseR?.doubanScore != null) &&
            (!canTmdb || baseR?.tmdbScore != null) &&
            (mdbListApiKey.isBlank() || base.extra.isNotEmpty())
        if (cached != null && allCovered && now - cached.first in 0..DETAIL_FRESH_MS) return cached.second

        val encodedTitle = URLEncoder.encode(item.name, "UTF-8")
        return withContext(Dispatchers.IO) {
            coroutineScope {
                val doubanJob = if (enableDouban) async {
                    runCatching { queryDoubanCached(appContext, item, highPriority = highPriority) }.getOrNull()?.also { res ->
                        if (res.first != null) emitPartialScore(appContext, item, douban = res)
                    }
                } else null
                val tmdbJob = if (canTmdb) async {
                    runCatching { tmdbScoreCached(tmdbType, tmdbId!!, tmdbApiKey) }.getOrNull()?.also { score ->
                        emitPartialScore(appContext, item, tmdb = score)
                    }
                } else null
                val mdbJob = if (mdbListApiKey.isNotBlank()) backgroundScope.async {
                    withTimeoutOrNull(10_000L) {
                        runCatching { MdbRatings.load(appContext, item, mdbListApiKey) }.getOrDefault(emptyMap())
                    }.orEmpty()
                } else null
                val doubanLive = runCatching { doubanJob?.await() }.getOrNull()
                val tmdbLive = runCatching { tmdbJob?.await() }.getOrNull()
                // MDBList 最多只等 800ms，超时就先用持久化旧值；它回来后再后台补写缓存并推流刷新 UI。
                val mdbLive = runCatching { mdbJob?.let { withTimeoutOrNull(800L) { it.await() } } }.getOrNull().orEmpty()
                if (mdbJob != null && mdbLive.isEmpty()) {
                    backgroundScope.launch {
                        val late = runCatching { mdbJob.await() }.getOrNull().orEmpty()
                        if (late.isNotEmpty()) mergeExtrasIntoCache(appContext, item, late)
                    }
                }

                val dScore = doubanLive?.first ?: cachedBundle(appContext, item)?.second?.ratings?.doubanScore ?: baseR?.doubanScore
                val dUrl = doubanLive?.takeIf { it.first != null }?.second ?: baseR?.doubanUrl
                val tScore = tmdbLive ?: mdbLive["tmdb"] ?: baseR?.tmdbScore
                val iScore = mdbLive["imdb"] ?: baseR?.imdbScore
                val extra = (base?.extra.orEmpty()) + mdbLive

                val ratings = MultiSourceRatings(
                    doubanScore = dScore,
                    doubanUrl = dUrl ?: "https://search.douban.com/movie/subject_search?search_text=$encodedTitle",
                    tmdbScore = tScore,
                    tmdbUrl = baseR?.tmdbUrl ?: pid.tmdbId?.takeIf { it.isNotBlank() }?.let { "https://www.themoviedb.org/$tmdbType/$it" }
                        ?: "https://www.themoviedb.org/search?query=$encodedTitle",
                    imdbScore = iScore,
                    imdbUrl = baseR?.imdbUrl ?: pid.imdbId?.takeIf { it.isNotBlank() }?.let { "https://www.imdb.com/title/$it/" }
                        ?: "https://www.imdb.com/find/?q=$encodedTitle",
                    rottenTomatoesScore = baseR?.rottenTomatoesScore
                )
                val bundle = RatingBundle(ratings, extra)
                val anyLive = doubanLive?.first != null || tmdbLive != null || mdbLive.isNotEmpty()
                if (anyLive) persistBundle(appContext, key, bundle, System.currentTimeMillis())
                bundle
            }
        }
    }

    private suspend fun fetchDoubanScoreById(
        subjectId: String,
        preferTv: Boolean?,
        bypassCooldown: Boolean = false
    ): DoubanScoreFetchResult {
        val mobileUa = "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
        val primaryType = if (preferTv == true) "tv" else "movie"
        val secondaryType = if (preferTv == true) "movie" else "tv"
        val endpoints = listOf(
            "https://m.douban.com/rexxar/api/v2/$primaryType/$subjectId",
            "https://m.douban.com/rexxar/api/v2/$secondaryType/$subjectId"
        )
        var hadBlockOrError = false
        for (url in endpoints) {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", mobileUa)
                .header("Referer", "https://m.douban.com/movie/subject/$subjectId/")
                .header("Accept", "application/json, text/plain, */*")
                .get()
                .build()
            val res = executeDoubanHttp(req, bypassCooldown)
            if (res.riskBlocked || res.networkError) {
                hadBlockOrError = true
                if (!bypassCooldown && System.currentTimeMillis() < globalDoubanCooldownUntilMs) {
                    return DoubanScoreFetchResult(blockedOrError = true)
                }
                continue
            }
            val body = res.body?.trim().orEmpty()
            if (body.startsWith("{")) {
                val o = runCatching { JSONObject(body) }.getOrNull()
                if (o != null && (o.has("id") || o.has("rating"))) {
                    val ratingObj = o.optJSONObject("rating")
                    val score = ratingObj?.optDouble("value", Double.NaN)
                        ?.takeIf { !it.isNaN() && it > 0.0 && it <= 10.0 }
                    if (score != null) return DoubanScoreFetchResult(score = score)
                    // 豆瓣已返回该条目详情且明确无评分（如暂无评分/评价人数不足），直接止损不再继续盲试兜底接口
                    if (ratingObj != null) return DoubanScoreFetchResult(confirmedNoScore = true)
                }
            }
        }
        if (!bypassCooldown && System.currentTimeMillis() < globalDoubanCooldownUntilMs) {
            return DoubanScoreFetchResult(blockedOrError = true)
        }
        // 公开摘要接口轻量兜底（仅当 rexxar 未能返回有效条目时才试一次）
        val absReq = Request.Builder()
            .url("https://movie.douban.com/j/subject_abstract?subject_id=$subjectId")
            .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36")
            .header("Referer", "https://movie.douban.com/")
            .header("Accept", "application/json, text/plain, */*")
            .get()
            .build()
        val absRes = executeDoubanHttp(absReq, bypassCooldown)
        if (absRes.riskBlocked || absRes.networkError) {
            return DoubanScoreFetchResult(blockedOrError = true)
        }
        val abstractScore = com.prism.player.core.player.DoubanPublicLogic.parseSubjectAbstractRate(absRes.body)
        if (abstractScore != null) return DoubanScoreFetchResult(score = abstractScore)
        return DoubanScoreFetchResult(blockedOrError = hadBlockOrError)
    }

    private suspend fun queryDoubanRexxarSearch(
        query: String,
        year: Int?,
        preferTv: Boolean?,
        bypassCooldown: Boolean = false
    ): DoubanSearchResult {
        val mobileUa = "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
        val q = URLEncoder.encode(query.trim(), "UTF-8")
        val endpoints = listOf(
            "https://m.douban.com/rexxar/api/v2/search/subjects?q=$q&start=0&count=8",
            "https://m.douban.com/rexxar/api/v2/search?q=$q&type=movie&start=0&count=8"
        )
        var hadBlockOrError = false
        for (url in endpoints) {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", mobileUa)
                .header("Referer", "https://m.douban.com/search/?query=$q")
                .header("Accept", "application/json, text/plain, */*")
                .get()
                .build()
            val res = executeDoubanHttp(req, bypassCooldown)
            if (res.riskBlocked || res.networkError) {
                hadBlockOrError = true
                if (!bypassCooldown && System.currentTimeMillis() < globalDoubanCooldownUntilMs) {
                    return DoubanSearchResult(blockedOrError = true)
                }
                continue
            }
            val body = res.body?.trim().orEmpty()
            if (!body.startsWith("{")) continue
            val root = runCatching { JSONObject(body) }.getOrNull() ?: continue
            val items = root.optJSONObject("subjects")?.optJSONArray("items")
                ?: root.optJSONArray("items")
                ?: continue
            val candidates = ArrayList<com.prism.player.core.player.DoubanPublicLogic.DoubanSearchCandidate>(items.length())
            for (i in 0 until items.length()) {
                val item = items.optJSONObject(i) ?: continue
                val target = item.optJSONObject("target") ?: continue
                val id = target.optString("id").ifBlank { item.optString("target_id") }.trim()
                if (id.isEmpty()) continue
                val targetType = item.optString("target_type").ifBlank { target.optString("type") }
                val typeName = item.optString("type_name")
                val ratingVal = target.optJSONObject("rating")?.optDouble("value", Double.NaN)
                    ?.takeIf { !it.isNaN() && it > 0.0 && it <= 10.0 }
                candidates.add(
                    com.prism.player.core.player.DoubanPublicLogic.DoubanSearchCandidate(
                        id = id,
                        title = target.optString("title"),
                        year = target.optString("year").toIntOrNull(),
                        targetType = targetType,
                        typeName = typeName,
                        inlineScore = ratingVal
                    )
                )
            }
            val best = com.prism.player.core.player.DoubanPublicLogic.selectBestCandidate(
                candidates = candidates,
                query = query,
                year = year,
                preferTv = preferTv
            )
            if (best != null) {
                val inlineScore = best.inlineScore
                if (inlineScore != null) {
                    return DoubanSearchResult(
                        hit = inlineScore to "https://movie.douban.com/subject/${best.id}/",
                        gotValidJson = true
                    )
                }
                val fetched = fetchDoubanScoreById(best.id, preferTv, bypassCooldown)
                if (fetched.score != null) {
                    return DoubanSearchResult(
                        hit = fetched.score to "https://movie.douban.com/subject/${best.id}/",
                        gotValidJson = true
                    )
                }
                return DoubanSearchResult(
                    gotValidJson = true,
                    confirmedNoScore = fetched.confirmedNoScore,
                    blockedOrError = fetched.blockedOrError
                )
            }
            // 主搜索接口已正常返回 JSON（即使无匹配候选），直接止损不再重复打第二个雷同的 rexxar 接口
            return DoubanSearchResult(gotValidJson = true, blockedOrError = hadBlockOrError)
        }
        return DoubanSearchResult(blockedOrError = hadBlockOrError)
    }

    private suspend fun queryDoubanPublic(
        title: String,
        year: Int?,
        doubanId: String?,
        imdbId: String? = null,
        preferTv: Boolean? = null
    ): DoubanQueryOutcome {
        var hadBlockOrError = false

        // 1) 已有豆瓣 ID：直接取分
        if (!doubanId.isNullOrBlank()) {
            val idRes = fetchDoubanScoreById(doubanId.trim(), preferTv)
            if (idRes.score != null) {
                return DoubanQueryOutcome(idRes.score, "https://movie.douban.com/subject/${doubanId.trim()}/")
            }
            if (idRes.confirmedNoScore) return DoubanQueryOutcome(blockedOrError = false)
            if (idRes.blockedOrError) hadBlockOrError = true
            if (System.currentTimeMillis() < globalDoubanCooldownUntilMs) {
                return DoubanQueryOutcome(blockedOrError = true)
            }
        }

        val desktopUa = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"

        // 2) 优先用 IMDb ID 精准检索豆瓣（单次 rexxar 检索；若明确暂无评分或触发风控立即止损）
        val cleanImdb = imdbId?.trim()?.takeIf { it.startsWith("tt", ignoreCase = true) && it.length >= 6 }
        if (cleanImdb != null) {
            val imdbSearch = queryDoubanRexxarSearch(cleanImdb, year, preferTv)
            imdbSearch.hit?.let { return DoubanQueryOutcome(it.first, it.second) }
            if (imdbSearch.confirmedNoScore) return DoubanQueryOutcome(blockedOrError = false)
            if (imdbSearch.blockedOrError) hadBlockOrError = true
            if (System.currentTimeMillis() < globalDoubanCooldownUntilMs) {
                return DoubanQueryOutcome(blockedOrError = true)
            }
        }

        // 3) 片名检索（优先 rexxar，仅在 rexxar 未返回有效 JSON 时才回退一次 subject_suggest）
        val cleanedTitle = title.trim()
            .replace(Regex("""\s*[（(]\d{4}[）)]\s*$"""), "")
            .replace(Regex("""\s*(第[一二三四五六七八九十0-9]+季|Season\s*\d+|S\d+)\s*$""", RegexOption.IGNORE_CASE), "")
            .trim()
            .ifBlank { title.trim() }
        val titleSearch = queryDoubanRexxarSearch(cleanedTitle, year, preferTv)
        titleSearch.hit?.let { return DoubanQueryOutcome(it.first, it.second) }
        if (titleSearch.confirmedNoScore) return DoubanQueryOutcome(blockedOrError = false)
        if (titleSearch.blockedOrError) hadBlockOrError = true
        if (System.currentTimeMillis() < globalDoubanCooldownUntilMs) {
            return DoubanQueryOutcome(blockedOrError = true)
        }
        // rexxar 已经正常返回了搜索结果但无匹配时，不再盲打 subject_suggest 浪费额度
        if (titleSearch.gotValidJson) {
            return DoubanQueryOutcome(blockedOrError = hadBlockOrError)
        }

        val q = URLEncoder.encode(cleanedTitle, "UTF-8")
        val suggestReq = Request.Builder()
            .url("https://movie.douban.com/j/subject_suggest?q=$q")
            .header("User-Agent", desktopUa)
            .header("Referer", "https://movie.douban.com/")
            .get()
            .build()
        fun normalized(v: String) = v.lowercase().filter { it.isLetterOrDigit() }
        val targetNorm = normalized(cleanedTitle)
        if (targetNorm.isBlank()) return DoubanQueryOutcome(blockedOrError = hadBlockOrError)

        val suggestRes = executeDoubanHttp(suggestReq)
        if (suggestRes.riskBlocked || suggestRes.networkError) {
            return DoubanQueryOutcome(blockedOrError = true)
        }
        val body = suggestRes.body?.trim().orEmpty()
        var bestId: String? = null
        var bestUrl: String? = null
        var bestScore = Int.MIN_VALUE
        if (body.startsWith("[")) {
            val arr = runCatching { JSONArray(body) }.getOrNull()
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optString("id").takeIf { it.isNotBlank() } ?: continue
                    val tNorm = normalized(o.optString("title"))
                    val subNorm = normalized(o.optString("sub_title"))
                    val titleScore = when {
                        tNorm == targetNorm || subNorm == targetNorm -> 120
                        targetNorm.length >= 2 && (tNorm.contains(targetNorm) || subNorm.contains(targetNorm)) -> 70
                        tNorm.length >= 2 && targetNorm.contains(tNorm) -> 55
                        else -> continue
                    }
                    val y = o.optString("year").toIntOrNull()
                    var sc = titleScore
                    if (year != null && y != null) {
                        val diff = kotlin.math.abs(y - year)
                        if (diff > 2) continue
                        sc += when (diff) { 0 -> 100; 1 -> 55; else -> 20 }
                    }
                    val typ = o.optString("type").lowercase()
                    if (typ.isNotBlank() && preferTv != null) {
                        val isTv = typ == "tv" || typ == "show"
                        if (isTv == preferTv) sc += 40 else sc -= 20
                    }
                    if (sc > bestScore) {
                        bestScore = sc
                        bestId = id
                        bestUrl = o.optString("url").ifBlank { "https://movie.douban.com/subject/$id/" }
                    }
                }
            }
        }
        val hitId = bestId ?: return DoubanQueryOutcome(blockedOrError = hadBlockOrError)
        val fetched = fetchDoubanScoreById(hitId, preferTv)
        return DoubanQueryOutcome(
            score = fetched.score,
            url = bestUrl,
            blockedOrError = hadBlockOrError || fetched.blockedOrError
        )
    }

    private fun queryTmdbScore(mediaType: String, tmdbId: String, apiKey: String): Double? {
        // 优先走自定义反代，其次官方备用域名 api.tmdb.org（国内直连更稳），失败再回退 api.themoviedb.org。
        val key = URLEncoder.encode(apiKey.trim(), "UTF-8")
        val hosts = com.prism.player.core.player.CalendarScheduleLogic.tmdbHostCandidates(customTmdbBaseUrl)
        for (host in hosts) {
            val score = runCatching {
                val req = Request.Builder()
                    .url("$host/3/$mediaType/$tmdbId?api_key=$key&language=zh-CN")
                    .get()
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    val o = JSONObject(resp.body?.string().orEmpty())
                    o.optDouble("vote_average", Double.NaN).takeIf { !it.isNaN() && it > 0.0 }
                }
            }.getOrNull()
            if (score != null) return score
        }
        return null
    }

    private fun tmdbScoreCached(mediaType: String, tmdbId: String, apiKey: String): Double? {
        val key = "$mediaType|$tmdbId"
        tmdbCache.get(key)?.let { return it }
        val live = queryTmdbScore(mediaType, tmdbId, apiKey)
        if (live != null) tmdbCache.put(key, live)
        return live
    }
}