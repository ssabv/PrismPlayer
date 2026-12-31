package com.prism.player.core.server

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

class ServerRepository(context: Context) {
    private val prefs = context.getSharedPreferences("prism_servers", Context.MODE_PRIVATE)

    private val vault = ServerVault(prefs)
    private val app = context.applicationContext
    private var locked = false

    private fun warnStorage() {
        android.os.Handler(android.os.Looper.getMainLooper()).post {
            android.widget.Toast.makeText(app, "服务器安全存储不可用，原数据已保留，请解锁设备后重启应用", android.widget.Toast.LENGTH_LONG).show()
        }
    }

    private val _servers = MutableStateFlow(loadServers())
    val servers: StateFlow<List<MediaServerConfig>> = _servers.asStateFlow()

    private val _activeServerId = MutableStateFlow(prefs.getString("active_id", null) ?: _servers.value.firstOrNull()?.id)
    val activeServerId: StateFlow<String?> = _activeServerId.asStateFlow()

    fun upsert(server: MediaServerConfig, setActive: Boolean = false, replaceSession: Boolean = false) {
        // 原地替换保持列表顺序稳定；选中、测速、刷新、编辑均不打乱排序（仅 pinToTop 调整顺序）
        val idx = _servers.value.indexOfFirst { it.id == server.id }
        if (idx >= 0 && !replaceSession && _servers.value[idx].accessToken != server.accessToken) return
        val next = if (idx >= 0) {
            _servers.value.toMutableList().apply { this[idx] = server }
        } else {
            _servers.value + server
        }
        if (!saveServers(next)) return
        _servers.value = next
        if (setActive || _activeServerId.value == null) {
            selectActive(server.id)
        }
    }

    fun remove(serverId: String) {
        val next = _servers.value.filterNot { it.id == serverId }
        if (!saveServers(next)) return
        _servers.value = next
        if (_activeServerId.value == serverId) {
            selectActive(next.firstOrNull()?.id)
        }
    }

    fun pinToTop(serverId: String) {
        val target = _servers.value.firstOrNull { it.id == serverId } ?: return
        val next = listOf(target) + _servers.value.filterNot { it.id == serverId }
        if (!saveServers(next)) return
        _servers.value = next
    }

    fun selectActive(serverId: String?) {
        _activeServerId.value = serverId
        prefs.edit().putString("active_id", serverId).apply()
    }

    fun exportJson(): JSONObject {
        val arr = encodeServers(_servers.value)
        return JSONObject().apply {
            put("servers", arr)
            put("activeServerId", _activeServerId.value ?: "")
        }
    }

    fun replaceAll(servers: List<MediaServerConfig>, activeId: String?) {
        if (!saveServers(servers)) return
        _servers.value = servers
        val resolvedActive = activeId?.takeIf { id -> servers.any { it.id == id } }
            ?: servers.firstOrNull()?.id
        selectActive(resolvedActive)
    }

    private fun encodeServers(list: List<MediaServerConfig>): JSONArray {
        val arr = JSONArray()
        list.forEach { s ->
            arr.put(
                JSONObject().apply {
                    put("id", s.id)
                    put("name", s.name)
                    put("protocol", s.protocol.name)
                    put("baseUrl", s.baseUrl)
                    put("username", s.username)
                    put("userId", s.userId)
                    put("accessToken", s.accessToken)
                    put("lastPingMs", s.lastPingMs)
                    put("movieCount", s.movieCount)
                    put("seriesCount", s.seriesCount)
                    put("episodeCount", s.episodeCount)
                    put("lastActiveAtMs", s.lastActiveAtMs)
                    put("backupUrls", JSONArray().apply { s.backupUrls.forEach { put(it) } })
                    put("activeLineIndex", s.activeLineIndex)
                    put("strmRewriteEnabled", s.strmRewriteEnabled)
                    put("strmRewriteFrom", s.strmRewriteFrom)
                    put("strmRewriteTo", s.strmRewriteTo)
                    put("strmSkipPlaybackInfo", s.strmSkipPlaybackInfo)
                    put("customUserAgent", s.customUserAgent)
                    put("customHttpHeaders", s.customHttpHeaders)
                    put("follow302", s.follow302)
                    put("publicServerId", s.publicServerId)
                    put("autoFailover", s.autoFailover)
                    put("remark", s.remark)
                    put("serverIcon", s.serverIcon)
                }
            )
        }
        return arr
    }

    private fun saveServers(list: List<MediaServerConfig>): Boolean {
        if (locked) return false
        return runCatching { vault.write(encodeServers(list).toString()) }
            .onFailure { warnStorage() }.isSuccess
    }

    private fun loadServers(): List<MediaServerConfig> {
        val raw = runCatching { vault.read() }.getOrElse {
            locked = true
            warnStorage()
            return emptyList()
        } ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val proto = runCatching {
                        ServerProtocol.valueOf(o.optString("protocol", "JELLYFIN"))
                    }.getOrDefault(ServerProtocol.JELLYFIN)
                    add(
                        MediaServerConfig(
                            id = o.getString("id"),
                            name = o.getString("name"),
                            protocol = proto,
                            baseUrl = o.getString("baseUrl"),
                            username = o.optString("username", ""),
                            userId = o.getString("userId"),
                            accessToken = o.getString("accessToken"),
                            lastPingMs = o.optLong("lastPingMs", -1L),
                            movieCount = o.optInt("movieCount", 0),
                            seriesCount = o.optInt("seriesCount", 0),
                            episodeCount = o.optInt("episodeCount", 0),
                            lastActiveAtMs = o.optLong("lastActiveAtMs", 0L),
                            backupUrls = o.optJSONArray("backupUrls")?.let { a ->
                                (0 until a.length()).map { a.optString(it) }.filter { it.isNotBlank() }
                            } ?: emptyList(),
                            activeLineIndex = o.optInt("activeLineIndex", 0),
                            strmRewriteEnabled = o.optBoolean("strmRewriteEnabled", false),
                            strmRewriteFrom = o.optString("strmRewriteFrom", ""),
                            strmRewriteTo = o.optString("strmRewriteTo", ""),
                            strmSkipPlaybackInfo = o.optBoolean("strmSkipPlaybackInfo", false),
                            customUserAgent = o.optString("customUserAgent", ""),
                            customHttpHeaders = o.optString("customHttpHeaders", ""),
                            publicServerId = o.optString("publicServerId", ""),
                        autoFailover = o.optBoolean("autoFailover", true),
                        remark = o.optString("remark"),
                        serverIcon = o.optString("serverIcon", ""),
                            follow302 = o.optBoolean("follow302", true)
                        )
                    )
                }
            }
        }.onSuccess {
            runCatching { vault.migrateIfNeeded(raw) }.onFailure { warnStorage() }
        }.getOrElse {
            locked = true
            warnStorage()
            emptyList()
        }
    }
}
