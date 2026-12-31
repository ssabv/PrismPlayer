package com.prism.player.core.settings

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class DailyWatchStat(
    val dateKey: String, // YYYY-MM-DD
    val durationSec: Long = 0L,
    val itemIds: Set<String> = emptySet(),
    val episodeCount: Int = 0,
    val movieDurationSec: Long = 0L,
    val episodeDurationSec: Long = 0L,
    val hourlySec: Map<Int, Long> = emptyMap(),
    val serverDurationSec: Map<String, Long> = emptyMap()
)

class WatchHistoryStore(context: Context) {
    private val prefs = context.getSharedPreferences("prism_watch_history", Context.MODE_PRIVATE)
    private val _stats = MutableStateFlow(load())
    val stats: StateFlow<Map<String, DailyWatchStat>> = _stats.asStateFlow()

    fun todayKey(): String = synchronized(DATE_FMT) { DATE_FMT.format(Date()) }

    fun todayStats(): DailyWatchStat {
        val k = todayKey()
        return _stats.value[k] ?: DailyWatchStat(dateKey = k)
    }

    fun recordWatchSession(
        itemId: String,
        isEpisode: Boolean,
        watchedSeconds: Long,
        serverName: String = ""
    ) {
        if (itemId.isBlank() || watchedSeconds < 1L) return
        val key = todayKey()
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val cleanServer = serverName.trim()
        val map = _stats.value.toMutableMap()
        val cur = map[key] ?: DailyWatchStat(dateKey = key)
        val isNewItem = itemId !in cur.itemIds
        val updatedHourly = cur.hourlySec.toMutableMap().apply {
            this[hour] = (this[hour] ?: 0L) + watchedSeconds
        }
        val updatedServers = if (cleanServer.isNotBlank()) {
            cur.serverDurationSec.toMutableMap().apply {
                this[cleanServer] = (this[cleanServer] ?: 0L) + watchedSeconds
            }
        } else cur.serverDurationSec
        val updated = cur.copy(
            durationSec = cur.durationSec + watchedSeconds,
            itemIds = cur.itemIds + itemId,
            episodeCount = cur.episodeCount + (if (isEpisode && isNewItem) 1 else 0),
            movieDurationSec = cur.movieDurationSec + (if (!isEpisode) watchedSeconds else 0L),
            episodeDurationSec = cur.episodeDurationSec + (if (isEpisode) watchedSeconds else 0L),
            hourlySec = updatedHourly,
            serverDurationSec = updatedServers
        )
        map[key] = updated
        _stats.value = map
        saveSingle(updated)
    }

    /**
     * Returns 14 weeks x 7 days (98 days) ordered oldest -> newest (grouped by week columns for GitHub heatmap).
     */
    fun last98DaysGrid(): List<List<DailyWatchStat>> {
        val map = _stats.value
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 12)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        // Align end to Saturday of current week
        val dow = cal.get(Calendar.DAY_OF_WEEK) // 1=Sun..7=Sat
        cal.add(Calendar.DAY_OF_YEAR, 7 - dow)
        val endTime = cal.timeInMillis
        val weeks = mutableListOf<List<DailyWatchStat>>()
        for (w in 13 downTo 0) {
            val col = mutableListOf<DailyWatchStat>()
            for (d in 0..6) {
                val offsetDays = -(w * 7 + (6 - d))
                val c = Calendar.getInstance().apply {
                    timeInMillis = endTime
                    add(Calendar.DAY_OF_YEAR, offsetDays)
                }
                val k = synchronized(DATE_FMT) { DATE_FMT.format(c.time) }
                col.add(map[k] ?: DailyWatchStat(dateKey = k))
            }
            weeks.add(col)
        }
        return weeks
    }

    fun exportJson(): JSONObject {
        val out = JSONObject()
        _stats.value.forEach { (k, v) ->
            out.put(k, encodeStat(v))
        }
        return out
    }

    fun importJson(obj: JSONObject) {
        val editor = prefs.edit().clear()
        val map = mutableMapOf<String, DailyWatchStat>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val o = obj.optJSONObject(k) ?: continue
            val stat = decodeStat(k, o)
            map[k] = stat
            editor.putString(k, encodeStat(stat).toString())
        }
        editor.apply()
        _stats.value = map
    }

    fun clearAllStats() {
        prefs.edit().clear().apply()
        _stats.value = emptyMap()
    }

    private fun saveSingle(stat: DailyWatchStat) {
        prefs.edit().putString(stat.dateKey, encodeStat(stat).toString()).apply()
    }

    private fun load(): Map<String, DailyWatchStat> {
        val out = mutableMapOf<String, DailyWatchStat>()
        prefs.all.forEach { (k, v) ->
            val raw = v as? String ?: return@forEach
            runCatching {
                out[k] = decodeStat(k, JSONObject(raw))
            }
        }
        return out
    }

    private fun encodeStat(v: DailyWatchStat): JSONObject = JSONObject().apply {
        put("durationSec", v.durationSec)
        put("itemIds", JSONArray(v.itemIds.toList()))
        put("episodeCount", v.episodeCount)
        put("movieDurationSec", v.movieDurationSec)
        put("episodeDurationSec", v.episodeDurationSec)
        put("hourlySec", JSONObject().apply {
            v.hourlySec.forEach { (h, sec) -> put(h.toString(), sec) }
        })
        put("serverDurationSec", JSONObject().apply {
            v.serverDurationSec.forEach { (name, sec) -> put(name, sec) }
        })
    }

    private fun decodeStat(k: String, o: JSONObject): DailyWatchStat {
        val ids = mutableSetOf<String>()
        o.optJSONArray("itemIds")?.let { arr ->
            for (i in 0 until arr.length()) {
                arr.optString(i).takeIf { it.isNotBlank() }?.let { ids.add(it) }
            }
        }
        val hourly = mutableMapOf<Int, Long>()
        o.optJSONObject("hourlySec")?.let { hObj ->
            val hKeys = hObj.keys()
            while (hKeys.hasNext()) {
                val hk = hKeys.next()
                val h = hk.toIntOrNull() ?: continue
                val sec = hObj.optLong(hk, 0L)
                if (h in 0..23 && sec > 0L) hourly[h] = sec
            }
        }
        val servers = mutableMapOf<String, Long>()
        o.optJSONObject("serverDurationSec")?.let { sObj ->
            val sKeys = sObj.keys()
            while (sKeys.hasNext()) {
                val sk = sKeys.next()
                val sec = sObj.optLong(sk, 0L)
                if (sk.isNotBlank() && sec > 0L) servers[sk] = sec
            }
        }
        return DailyWatchStat(
            dateKey = k,
            durationSec = o.optLong("durationSec", 0L).coerceAtLeast(0L),
            itemIds = ids,
            episodeCount = o.optInt("episodeCount", 0).coerceAtLeast(0),
            movieDurationSec = o.optLong("movieDurationSec", 0L).coerceAtLeast(0L),
            episodeDurationSec = o.optLong("episodeDurationSec", 0L).coerceAtLeast(0L),
            hourlySec = hourly,
            serverDurationSec = servers
        )
    }

    companion object {
        private val DATE_FMT = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    }
}
