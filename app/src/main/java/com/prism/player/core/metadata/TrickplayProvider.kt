package com.prism.player.core.metadata

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import com.prism.player.core.player.MediaSource
import com.prism.player.core.player.PRISM_DEFAULT_USER_AGENT
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class TrickplaySpec(
    val width: Int,
    val height: Int,
    val tileWidth: Int,
    val tileHeight: Int,
    val thumbnailCount: Int,
    val intervalMs: Long
)

class TrickplaySession(
    private val baseUrl: String,
    private val itemId: String,
    private val token: String,
    val spec: TrickplaySpec,
    private val client: OkHttpClient
) {
    private val tileMutex = Mutex()
    private val tileCache = object : LruCache<Int, Bitmap>(8) {}

    suspend fun getFrameAt(positionMs: Long): Bitmap? = withContext(Dispatchers.IO) {
        if (spec.intervalMs <= 0L || spec.tileWidth <= 0 || spec.tileHeight <= 0 || spec.thumbnailCount <= 0) {
            return@withContext null
        }
        val frameIndex = (positionMs.coerceAtLeast(0L) / spec.intervalMs)
            .toInt()
            .coerceIn(0, spec.thumbnailCount - 1)
        val perTile = spec.tileWidth * spec.tileHeight
        val tileIndex = frameIndex / perTile
        val inTile = frameIndex % perTile
        val col = inTile % spec.tileWidth
        val row = inTile / spec.tileWidth

        val sheet = fetchTile(tileIndex) ?: return@withContext null
        val x = col * spec.width
        val y = row * spec.height
        if (x < 0 || y < 0 || x + spec.width > sheet.width || y + spec.height > sheet.height) {
            return@withContext null
        }
        runCatching {
            Bitmap.createBitmap(sheet, x, y, spec.width, spec.height)
        }.getOrNull()
    }

    private suspend fun fetchTile(tileIndex: Int): Bitmap? {
        tileCache.get(tileIndex)?.let { return it }
        return tileMutex.withLock {
            tileCache.get(tileIndex)?.let { return@withLock it }
            runCatching {
                val url = "$baseUrl/Videos/$itemId/Trickplay/${spec.width}/$tileIndex.jpg?api_key=$token"
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", PRISM_DEFAULT_USER_AGENT)
                    .get()
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    val bytes = resp.body?.bytes() ?: return@use null
                    val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@use null
                    tileCache.put(tileIndex, bmp)
                    bmp
                }
            }.getOrNull()
        }
    }
}

object TrickplayProvider {
    private val http = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    /**
     * 拉取 Jellyfin 原生 Trickplay 缩略图元数据。
     * 无数据、Emby 或未启用 Trickplay 时静默返回 null（拖动进度条仅展示时间胶囊）。
     */
    suspend fun loadSession(source: MediaSource?): TrickplaySession? = withContext(Dispatchers.IO) {
        if (source == null) return@withContext null
        val baseUrl = source.serverBaseUrl?.trim()?.trimEnd('/').orEmpty()
        val userId = source.serverUserId?.trim().orEmpty()
        val itemId = source.mediaItemId?.trim().orEmpty()
        val token = source.serverAccessToken?.trim().orEmpty()
        if (baseUrl.isBlank() || userId.isBlank() || itemId.isBlank() || token.isBlank()) {
            return@withContext null
        }
        if (source.serverProtocol.equals("EMBY", ignoreCase = true)) {
            return@withContext null
        }
        runCatching {
            val req = Request.Builder()
                .url("$baseUrl/Users/$userId/Items/$itemId?Fields=Trickplay&api_key=$token")
                .header("User-Agent", PRISM_DEFAULT_USER_AGENT)
                .get()
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val root = JSONObject(resp.body?.string().orEmpty())
                val tpObj = root.optJSONObject("Trickplay") ?: return@use null
                val firstMediaKey = tpObj.keys().asSequence().firstOrNull() ?: return@use null
                val widthMap = tpObj.optJSONObject(firstMediaKey) ?: return@use null
                val widthKeys = widthMap.keys().asSequence()
                    .mapNotNull { it.toIntOrNull()?.let { w -> w to it } }
                    .sortedBy { it.first }
                    .toList()
                if (widthKeys.isEmpty()) return@use null
                // 优先选择 <= 320px 最接近 320 的紧凑规格
                val chosenKey = (widthKeys.lastOrNull { it.first <= 320 } ?: widthKeys.first()).second
                val specObj = widthMap.optJSONObject(chosenKey) ?: return@use null
                val width = specObj.optInt("Width", chosenKey.toIntOrNull() ?: 320)
                val height = specObj.optInt("Height", 180)
                val tileW = specObj.optInt("TileWidth", 10)
                val tileH = specObj.optInt("TileHeight", 10)
                val count = specObj.optInt("ThumbnailCount", 0)
                val intervalMs = specObj.optLong("Interval", 10_000L)
                if (width <= 0 || height <= 0 || tileW <= 0 || tileH <= 0 || count <= 0 || intervalMs <= 0L) {
                    return@use null
                }
                TrickplaySession(
                    baseUrl = baseUrl,
                    itemId = itemId,
                    token = token,
                    spec = TrickplaySpec(width, height, tileW, tileH, count, intervalMs),
                    client = http
                )
            }
        }.getOrNull()
    }
}
