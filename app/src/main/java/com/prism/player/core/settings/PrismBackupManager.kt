package com.prism.player.core.settings

import android.content.Context
import com.prism.player.core.metadata.BadgePackManager
import com.prism.player.core.metadata.RatingProvider
import com.prism.player.core.server.MediaServerStore
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PrismBackupManager {
    private const val SCHEMA_VERSION = 2

    fun exportBackupJson(
        context: Context,
        prefs: PrismPreferences,
        serverStore: MediaServerStore,
        trackPrefs: SeriesTrackPrefs,
        watchHistory: WatchHistoryStore,
        includePrivate: Boolean = false
    ): String {
        if (!includePrivate) {
            val all = prefs.toJson()
            val safe = JSONObject()
            PortableSettings.keys.forEach { key -> if (all.has(key)) safe.put(key, all.get(key)) }
            return JSONObject().put("app", "Prism").put("schemaVersion", SCHEMA_VERSION)
                .put("scope", "preferences").put("settings", safe).toString(2)
        }
        val serversObj = serverStore.exportServersJson()
        val iso = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssZ", Locale.US).format(Date())
        val root = JSONObject().apply {
            put("app", "Prism")
            put("schemaVersion", SCHEMA_VERSION)
            put("exportedAt", iso)
            put("servers", serversObj.optJSONArray("servers"))
            put("activeServerId", serversObj.optString("activeServerId", ""))
            put("settings", prefs.toJson())
            put("seriesTrackPrefs", trackPrefs.exportJson())
            put("doubanCookie", RatingProvider.exportCookie(context))
            put("customBadgePacks", BadgePackManager.exportCustomPacksJson(context))
            put("calendarSubscriptions", CalendarSubscriptionStore.exportAllJson(context))
            put("watchHistory", watchHistory.exportJson())
        }
        return root.toString(2)
    }

    fun importBackupJson(
        context: Context,
        rawJson: String,
        prefs: PrismPreferences,
        serverStore: MediaServerStore,
        trackPrefs: SeriesTrackPrefs,
        watchHistory: WatchHistoryStore
    ): Result<String> = runCatching {
        val trimmed = rawJson.trim()
        require(trimmed.startsWith("{")) { "无效的 JSON 格式" }
        val root = JSONObject(trimmed)

        require(root.optString("app", "Prism") == "Prism" &&
            root.optInt("schemaVersion", 1) in 1..SCHEMA_VERSION) { "不支持的备份版本" }
        if (root.optString("scope") == "preferences") {
            val values = root.getJSONObject("settings")
            val safe = JSONObject()
            PortableSettings.keys.forEach { key -> if (values.has(key)) safe.put(key, values.get(key)) }
            require(safe.length() > 0) { "没有可导入的偏好设置" }
            prefs.applyFromJson(safe)
            return@runCatching "偏好设置已恢复，账号及观看数据未变更"
        }
        var serverCount = 0
        var restoredSettings = false
        var restoredTracks = 0
        var restoredCookie = false
        var restoredBadgePacks = 0
        var restoredSubs = 0
        var restoredWatchHistory = false

        if (root.has("servers")) {
            serverCount = serverStore.importServersJson(root)
        }
        root.optJSONObject("settings")?.let { sObj ->
            prefs.applyFromJson(sObj)
            RatingProvider.clearDetailCache()
            restoredSettings = true
        }
        root.optJSONObject("seriesTrackPrefs")?.let { tObj ->
            restoredTracks = tObj.length()
            trackPrefs.importJson(tObj)
        }
        val importedCookie = root.optString("doubanCookie", "")
            .ifBlank { root.optJSONObject("settings")?.optString("doubanCookie", "").orEmpty() }
        if (importedCookie.isNotBlank()) {
            RatingProvider.importCookie(context, importedCookie)
            restoredCookie = RatingProvider.hasCookie(context)
        }
        root.optJSONArray("customBadgePacks")?.let { arr ->
            restoredBadgePacks = BadgePackManager.importCustomPacksJson(context, arr)
        }
        root.optJSONObject("calendarSubscriptions")?.let { subObj ->
            restoredSubs = CalendarSubscriptionStore.importAllJson(context, subObj)
        }
        root.optJSONObject("watchHistory")?.let { histObj ->
            watchHistory.importJson(histObj)
            restoredWatchHistory = true
        }

        buildString {
            append("导入成功：服务器 $serverCount 个")
            if (restoredSettings) append("、偏好设置")
            if (prefs.settings.value.mdbListApiKey.isNotBlank()) append("、MDBList 密钥")
            if (restoredCookie) append("、豆瓣 Cookie")
            if (restoredBadgePacks > 0) append("、自定义徽章包 $restoredBadgePacks 个")
            if (restoredSubs > 0) append("、追剧订阅 $restoredSubs 条")
            if (restoredWatchHistory) append("、观看统计")
            if (restoredTracks > 0) append("、剧集轨偏好 $restoredTracks 条")
        }
    }
}
