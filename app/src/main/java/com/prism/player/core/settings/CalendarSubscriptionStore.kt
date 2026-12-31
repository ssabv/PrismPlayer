package com.prism.player.core.settings

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

data class SubscribedSeries(
    val serverId: String,
    val seriesId: String,
    val seriesName: String,
    val posterUrl: String = "",
    val tmdbId: String? = null,
    val year: Int? = null,
    val seasonNumber: Int? = null,
    val addedAtMs: Long = System.currentTimeMillis()
)

object CalendarSubscriptionStore {
    private const val PREF_NAME = "prism_calendar_subs"
    private val lock = Any()
    private val _subsByServer = MutableStateFlow<Map<String, List<SubscribedSeries>>>(emptyMap())
    val subsByServer: StateFlow<Map<String, List<SubscribedSeries>>> = _subsByServer.asStateFlow()

    fun ensureLoaded(context: Context, serverId: String) {
        if (serverId.isBlank()) return
        synchronized(lock) {
            if (_subsByServer.value.containsKey(serverId)) return
            val prefs = context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            val raw = prefs.getString("subs_$serverId", null)
            val list = parseList(raw, serverId)
            _subsByServer.value = _subsByServer.value + (serverId to list)
        }
    }

    fun listForServer(context: Context, serverId: String): List<SubscribedSeries> {
        if (serverId.isBlank()) return emptyList()
        ensureLoaded(context, serverId)
        return _subsByServer.value[serverId].orEmpty()
    }

    fun isSubscribed(context: Context, serverId: String, seriesId: String): Boolean {
        if (serverId.isBlank() || seriesId.isBlank()) return false
        return listForServer(context, serverId).any { it.seriesId == seriesId }
    }

    fun toggle(context: Context, entry: SubscribedSeries): Boolean {
        val currently = isSubscribed(context, entry.serverId, entry.seriesId)
        setSubscribed(context, entry, !currently)
        return !currently
    }

    fun setSubscribed(context: Context, entry: SubscribedSeries, subscribed: Boolean) {
        if (entry.serverId.isBlank() || entry.seriesId.isBlank()) return
        synchronized(lock) {
            ensureLoaded(context, entry.serverId)
            val cur = _subsByServer.value[entry.serverId].orEmpty()
            val next = if (subscribed) {
                listOf(entry.copy(addedAtMs = System.currentTimeMillis())) +
                    cur.filterNot { it.seriesId == entry.seriesId }
            } else {
                cur.filterNot { it.seriesId == entry.seriesId }
            }
            _subsByServer.value = _subsByServer.value + (entry.serverId to next)
            val prefs = context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            prefs.edit().putString("subs_${entry.serverId}", encodeList(next)).apply()
        }
    }

    fun exportAllJson(context: Context): JSONObject {
        val prefs = context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val out = JSONObject()
        synchronized(lock) {
            prefs.all.forEach { (key, value) ->
                if (key.startsWith("subs_") && value is String && value.isNotBlank()) {
                    val serverId = key.removePrefix("subs_")
                    runCatching { out.put(serverId, JSONArray(value)) }
                }
            }
        }
        return out
    }

    fun importAllJson(context: Context, obj: JSONObject): Int {
        val prefs = context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        var total = 0
        synchronized(lock) {
            val editor = prefs.edit().clear()
            val nextMap = mutableMapOf<String, List<SubscribedSeries>>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val serverId = keys.next()
                val arr = obj.optJSONArray(serverId) ?: continue
                val list = parseList(arr.toString(), serverId)
                nextMap[serverId] = list
                editor.putString("subs_$serverId", encodeList(list))
                total += list.size
            }
            editor.apply()
            _subsByServer.value = nextMap
        }
        return total
    }

    private fun parseList(raw: String?, serverId: String): List<SubscribedSeries> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                val sid = obj.optString("seriesId").trim()
                if (sid.isBlank()) return@mapNotNull null
                SubscribedSeries(
                    serverId = obj.optString("serverId").ifBlank { serverId },
                    seriesId = sid,
                    seriesName = obj.optString("seriesName"),
                    posterUrl = obj.optString("posterUrl"),
                    tmdbId = obj.optString("tmdbId").takeIf { it.isNotBlank() },
                    year = obj.optInt("year", 0).takeIf { it > 0 },
                    seasonNumber = obj.optInt("seasonNumber", 0).takeIf { it > 0 },
                    addedAtMs = obj.optLong("addedAtMs", 0L)
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeList(list: List<SubscribedSeries>): String {
        val arr = JSONArray()
        list.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("serverId", item.serverId)
                    put("seriesId", item.seriesId)
                    put("seriesName", item.seriesName)
                    put("posterUrl", item.posterUrl)
                    item.tmdbId?.let { put("tmdbId", it) }
                    item.year?.let { put("year", it) }
                    item.seasonNumber?.let { put("seasonNumber", it) }
                    put("addedAtMs", item.addedAtMs)
                }
            )
        }
        return arr.toString()
    }
}
