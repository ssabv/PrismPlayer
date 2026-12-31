package com.prism.player.core.settings

import android.content.Context
import org.json.JSONObject

data class SeriesTrackPreference(
    val audioLang: String = "",
    val audioTitle: String = "",
    val audioCodec: String = "",
    val subLang: String = "",
    val subTitle: String = "",
    val subCodec: String = "",
    val subOff: Boolean = false
)

class SeriesTrackPrefs(context: Context) {
    private val prefs = context.getSharedPreferences("prism_track_prefs", Context.MODE_PRIVATE)

    fun get(seriesOrItemKey: String): SeriesTrackPreference? {
        if (seriesOrItemKey.isBlank()) return null
        val raw = prefs.getString(seriesOrItemKey, null) ?: return null
        return runCatching {
            val o = JSONObject(raw)
            SeriesTrackPreference(
                audioLang = o.optString("audioLang", ""),
                audioTitle = o.optString("audioTitle", ""),
                audioCodec = o.optString("audioCodec", ""),
                subLang = o.optString("subLang", ""),
                subTitle = o.optString("subTitle", ""),
                subCodec = o.optString("subCodec", ""),
                subOff = o.optBoolean("subOff", false)
            )
        }.getOrNull()
    }

    fun saveAudio(seriesOrItemKey: String, lang: String, title: String, codec: String = "") {
        if (seriesOrItemKey.isBlank()) return
        val cur = get(seriesOrItemKey) ?: SeriesTrackPreference()
        save(seriesOrItemKey, cur.copy(audioLang = lang, audioTitle = title, audioCodec = codec))
    }

    fun saveSubtitle(seriesOrItemKey: String, lang: String, title: String, isOff: Boolean, codec: String = "") {
        if (seriesOrItemKey.isBlank()) return
        val cur = get(seriesOrItemKey) ?: SeriesTrackPreference()
        save(seriesOrItemKey, cur.copy(subLang = lang, subTitle = title, subCodec = codec, subOff = isOff))
    }

    private fun save(key: String, value: SeriesTrackPreference) {
        val o = JSONObject().apply {
            put("audioLang", value.audioLang)
            put("audioTitle", value.audioTitle)
            put("audioCodec", value.audioCodec)
            put("subLang", value.subLang)
            put("subTitle", value.subTitle)
            put("subCodec", value.subCodec)
            put("subOff", value.subOff)
        }
        prefs.edit().putString(key, o.toString()).apply()
    }

    fun exportJson(): JSONObject {
        val out = JSONObject()
        prefs.all.forEach { (k, v) ->
            val str = v as? String ?: return@forEach
            runCatching { out.put(k, JSONObject(str)) }
        }
        return out
    }

    fun importJson(obj: JSONObject) {
        val editor = prefs.edit().clear()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val v = obj.optJSONObject(k) ?: continue
            editor.putString(k, v.toString())
        }
        editor.apply()
    }
}
