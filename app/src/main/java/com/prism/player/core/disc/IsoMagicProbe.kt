package com.prism.player.core.disc

import android.content.Context
import android.net.Uri
import android.util.Log
import com.prism.player.core.network.EntryOriginTag
import com.prism.player.core.network.PRISM_CORE_USER_AGENT
import com.prism.player.core.network.sameOrigin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.Locale

/**
 * 双重 ISO 识别（模块一）：
 *  1) 元数据线索：MediaSource.Container / Path / techSpecs.isIso / 名称后缀；
 *  2) 魔数探测：HTTP Range 读取偏移 0x8000 起 64KB，命中 CD001 / BEA01 / NSR02 / NSR03
 *     （ISO9660 主卷描述符 / UDF BEA01 / NSR02 / NSR03）即判定为蓝光原盘镜像。
 * Emby/Jellyfin 的 /Videos/{Id}/stream 直链不含 .iso 后缀，因此绝不能只靠后缀判断。
 */
object IsoMagicProbe {
    private const val TAG = "PrismISO"
    const val PROBE_OFFSET = 0x8000L
    const val PROBE_LENGTH = 64 * 1024
    private val MAGICS = listOf("CD001", "BEA01", "NSR02", "NSR03")
    private val NON_DISC_CONTAINERS = setOf(
        "mkv", "matroska", "mp4", "m4v", "mov", "webm", "avi", "flv", "wmv",
        "m3u8", "hls", "mpd", "dash", "asf", "rmvb"
    )

    /** 明确为非光盘常规封装时返回 true，跳过起播前的串行 64KB Range 探测，避免拖慢 Emby/Jellyfin 秒开。 */
    fun isDefinitelyNonDiscContainer(
        containerHint: String = "",
        pathHint: String = "",
        displayName: String = "",
        uri: String = ""
    ): Boolean {
        val cLower = containerHint.lowercase(Locale.US).trim()
        if (cLower.isNotEmpty()) {
            val tokens = cLower.split(',').map { it.trim() }.filter { it.isNotEmpty() }
            if (tokens.any { it.contains("iso") || it.contains("bluray") || it.contains("blu-ray") || it.contains("bdmv") || it == "ts" || it == "m2ts" || it == "mpegts" || it == "udf" }) {
                return false
            }
            if (tokens.isNotEmpty() && tokens.all { it in NON_DISC_CONTAINERS }) {
                return true
            }
        }
        val candidates = listOf(pathHint, displayName, uri.substringBefore('?'))
        for (raw in candidates) {
            val ext = raw.lowercase(Locale.US).substringAfterLast('.', missingDelimiterValue = "")
            if (ext in setOf("iso", "m2ts", "ts", "mpls")) return false
            if (ext in NON_DISC_CONTAINERS) return true
        }
        return false
    }

    /** 仅基于元数据判断（可能漏判，因此还需配合 [probeRemote] / [probeLocal]）。 */
    fun looksLikeDiscByMetadata(
        isIsoHint: Boolean,
        displayName: String,
        uri: String,
        containerHint: String = "",
        pathHint: String = ""
    ): Boolean {
        if (isIsoHint) return true
        val c = containerHint.lowercase(Locale.US)
        if (c.contains("iso") || c.contains("bluray") || c.contains("blu-ray") ||
            c.contains("bdmv") || c.contains("udf")
        ) return true
        val p = pathHint.lowercase(Locale.US)
        if (p.endsWith(".iso") || p.contains(".iso?") || p.contains("/bdmv/")) return true
        val name = displayName.lowercase(Locale.US)
        if (name.endsWith(".iso")) return true
        val u = uri.lowercase(Locale.US).substringBefore('?')
        if (u.endsWith(".iso")) return true
        return false
    }

    fun hasIsoMagic(bytes: ByteArray): Boolean {
        if (bytes.size < 5) return false
        val text = String(bytes, Charsets.ISO_8859_1)
        return MAGICS.any { text.contains(it) }
    }

    /** HTTP Range 探测：读取 [PROBE_OFFSET] 起 [PROBE_LENGTH] 字节并做魔数匹配（含 1 次超时/IO 重试）。 */
    suspend fun probeRemote(
        client: OkHttpClient,
        url: String,
        headers: Map<String, String> = emptyMap()
    ): Boolean = withContext(Dispatchers.IO) {
        if (!url.startsWith("http://", true) && !url.startsWith("https://", true)) return@withContext false
        val end = PROBE_OFFSET + PROBE_LENGTH - 1
        for (attempt in 1..2) {
            val startMs = System.currentTimeMillis()
            val result = runCatching {
                val reqBuilder = Request.Builder()
                    .url(url)
                    .tag(EntryOriginTag::class.java, EntryOriginTag(url))
                    .header("Range", "bytes=$PROBE_OFFSET-$end")
                    .header("Accept-Encoding", "identity")
                var hasUa = false
                headers.forEach { (k, v) ->
                    if (v.isBlank()) return@forEach
                    if (k.equals("Authorization", ignoreCase = true) && !sameOrigin(url, url)) return@forEach
                    if (k.equals("User-Agent", ignoreCase = true)) hasUa = true
                    reqBuilder.header(k, v)
                }
                if (!hasUa) reqBuilder.header("User-Agent", PRISM_CORE_USER_AGENT)
                client.newCall(reqBuilder.build()).execute().use { resp ->
                    val cost = System.currentTimeMillis() - startMs
                    if (!resp.isSuccessful) {
                        Log.w("PrismHUD", "[ISO-PROBE] attempt=$attempt HTTP ${resp.code} (${cost}ms)")
                        return@use false
                    }
                    val body = resp.body ?: return@use false
                    val source = body.source()
                    if (resp.code == 206) {
                        val buf = ByteArray(PROBE_LENGTH)
                        var read = 0
                        while (read < PROBE_LENGTH) {
                            val n = source.read(buf, read, PROBE_LENGTH - read)
                            if (n <= 0) break
                            read += n
                        }
                        val hit = read >= 5 && hasIsoMagic(if (read == PROBE_LENGTH) buf else buf.copyOf(read))
                        Log.i("PrismHUD", "[ISO-PROBE] attempt=$attempt 206 read=${read}B hit=$hit (${cost}ms)")
                        return@use hit
                    } else {
                        var remaining = PROBE_OFFSET
                        val discard = ByteArray(8192)
                        while (remaining > 0) {
                            val n = source.read(discard, 0, minOf(discard.size.toLong(), remaining).toInt())
                            if (n <= 0) break
                            remaining -= n
                        }
                        if (remaining > 0) return@use false
                        val buf = ByteArray(PROBE_LENGTH)
                        var read = 0
                        while (read < PROBE_LENGTH) {
                            val n = source.read(buf, read, PROBE_LENGTH - read)
                            if (n <= 0) break
                            read += n
                        }
                        val hit = read >= 5 && hasIsoMagic(if (read == PROBE_LENGTH) buf else buf.copyOf(read))
                        Log.i("PrismHUD", "[ISO-PROBE] attempt=$attempt 200 read=${read}B hit=$hit (${cost}ms)")
                        return@use hit
                    }
                }
            }
            if (result.isSuccess) return@withContext result.getOrDefault(false)
            val err = result.exceptionOrNull()
            val cost = System.currentTimeMillis() - startMs
            Log.w("PrismHUD", "[ISO-PROBE] attempt=$attempt 失败 (${cost}ms): ${err?.javaClass?.simpleName}: ${err?.message}")
            Log.w(TAG, "ISO 魔数探测失败 attempt=$attempt: ${err?.javaClass?.simpleName}: ${err?.message}")
            if (attempt == 1) kotlinx.coroutines.delay(250L)
        }
        false
    }

    /** 本地 content:// 或 file:// 探测（同样读取 0x8000 偏移 64KB）。 */
    suspend fun probeLocal(context: Context, uri: String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val parsed = Uri.parse(uri)
            if (parsed.scheme == "file") {
                val f = java.io.File(parsed.path ?: return@withContext false)
                if (!f.exists() || f.length() < PROBE_OFFSET + 64) return@withContext false
                java.io.RandomAccessFile(f, "r").use { raf ->
                    raf.seek(PROBE_OFFSET)
                    val buf = ByteArray(minOf(PROBE_LENGTH.toLong(), f.length() - PROBE_OFFSET).toInt())
                    val n = raf.read(buf)
                    n >= 5 && hasIsoMagic(if (n == buf.size) buf else buf.copyOf(n))
                }
            } else {
                val pfd = context.contentResolver.openFileDescriptor(parsed, "r")
                    ?: return@withContext false
                LocalPfdSource(pfd).use { src ->
                    if (src.totalSize < PROBE_OFFSET + 64) return@use false
                    hasIsoMagic(src.readRange(PROBE_OFFSET, PROBE_LENGTH))
                }
            }
        }.getOrElse { err ->
            Log.w(TAG, "本地 ISO 魔数探测失败: ${err.message}")
            false
        }
    }
}