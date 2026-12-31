package com.prism.player.core.danmaku

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * 模块四：多弹幕源模型（如弹弹Play + 多个自建兼容源）。
 * 每个源可单独开关、编辑、删除与连通性测试；播放匹配时并发请求并合并择优。
 */
data class DanmakuSource(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val url: String,
    val enabled: Boolean = true
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("url", url)
        put("enabled", enabled)
    }

    companion object {
        fun fromJson(o: JSONObject): DanmakuSource = DanmakuSource(
            id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
            name = o.optString("name", "弹幕源"),
            url = o.optString("url", ""),
            enabled = o.optBoolean("enabled", true)
        )

        fun listToJson(list: List<DanmakuSource>): String {
            val arr = JSONArray()
            list.forEach { arr.put(it.toJson()) }
            return arr.toString()
        }

        fun listFromJson(raw: String?): List<DanmakuSource> = runCatching {
            val arr = JSONArray(raw ?: "[]")
            (0 until arr.length()).mapNotNull { i -> arr.optJSONObject(i)?.let { fromJson(it) } }
        }.getOrDefault(emptyList())
    }
}