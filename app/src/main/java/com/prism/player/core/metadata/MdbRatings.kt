package com.prism.player.core.metadata

import android.content.Context
import com.prism.player.core.server.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/** Personal API key. Only provider IDs are sent. Never cache request URLs or credentials. */
internal object MdbRatings {
    private val client = OkHttpClient.Builder()
        .followRedirects(false)
        .connectTimeout(3, TimeUnit.SECONDS)
        .readTimeout(4, TimeUnit.SECONDS)
        .callTimeout(5, TimeUnit.SECONDS)
        .build()
    private val lock = Mutex()
    private val failures = android.util.LruCache<String, Long>(100)
    private const val TTL = 48L * 60 * 60 * 1000
    private var blockedUntil = 0L
    private fun path(item: MediaItem): String? {
        val type = when {
            item.type.equals("Series", true) -> "show"
            item.type.equals("Movie", true) -> "movie"
            else -> return null
        }
        val ids = item.providerIds
        ids.imdbId?.takeIf { it.matches(Regex("tt[0-9]+")) }?.let { return "imdb/$type/$it" }
        ids.tmdbId?.takeIf { it.matches(Regex("[0-9]+")) }?.let { return "tmdb/$type/$it" }
        return null
    }

    private fun decode(array: JSONArray): Map<String, Double> = buildMap {
        for (i in 0 until array.length()) {
            val row = array.optJSONObject(i) ?: continue
            val source = when (val s = row.optString("source").lowercase()) {
                "tomatoesaudience", "tomatoesaud", "popcorn" -> "popcorn"
                "tomatoes", "imdb", "tmdb", "trakt", "metacritic", "letterboxd" -> s
                else -> continue
            }
            if (row.optLong("votes", -1) == 0L && row.optDouble("value") == 0.0) continue
            val raw = row.optDouble("value")
            val norm = row.optDouble("score")
            val max = when (source) {
                "imdb", "tmdb" -> 10.0
                "letterboxd" -> 5.0
                else -> 100.0
            }
            val value = when {
                source == "trakt" && norm in 0.0..100.0 -> norm
                raw in 0.0..max -> raw
                norm in 0.0..100.0 -> norm * max / 100.0
                else -> continue
            }
            put(source, value)
        }
    }

    suspend fun load(context: Context, item: MediaItem, key: String): Map<String, Double> {
        val path = path(item) ?: return emptyMap()
        if (key.isBlank()) return emptyMap()
        return withContext(Dispatchers.IO) {
            lock.withLock {
                val now = System.currentTimeMillis()
                val prefs = context.getSharedPreferences("mdb_scores_v1", Context.MODE_PRIVATE)
                val old = runCatching { JSONObject(prefs.getString(path, null) ?: "") }.getOrNull()
                val fallback = old?.optJSONArray("ratings")?.let(::decode).orEmpty()
                if ((old != null && now - old.optLong("at") in 0L..TTL) ||
                    now < blockedUntil || now < (failures.get(path) ?: 0L)) return@withLock fallback
                val url = "https://api.mdblist.com/$path".toHttpUrl().newBuilder().addQueryParameter("apikey", key.trim()).build()
                try {
                    client.newCall(Request.Builder().url(url).build()).execute().use { resp ->
                        if (resp.code == 429) blockedUntil = now + 15 * 60_000L
                        if (resp.code == 401 || resp.code == 403) blockedUntil = now + 30_000L
                        check(resp.isSuccessful)
                        val array = JSONObject(resp.body?.string().orEmpty()).getJSONArray("ratings")
                        val scores = decode(array)
                        val edit = prefs.edit()
                        if (old == null && prefs.all.size >= 500) prefs.all.keys.firstOrNull()?.let { edit.remove(it) }
                        edit.putString(path, JSONObject().put("at", now).put("ratings", array).toString()).apply()
                        scores
                    }
                } catch (_: java.io.IOException) {
                    failures.put(path, now + 60_000L)
                    fallback
                } catch (_: org.json.JSONException) {
                    failures.put(path, now + 60_000L)
                    fallback
                } catch (_: IllegalStateException) {
                    failures.put(path, now + 30_000L)
                    fallback
                }
            }
        }
    }
}
