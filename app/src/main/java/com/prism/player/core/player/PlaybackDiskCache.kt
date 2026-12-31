package com.prism.player.core.player

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

@OptIn(UnstableApi::class)
object PlaybackDiskCache {
    private val lock = Any()
    private val sessionGen = AtomicLong(0L)
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var simpleCache: SimpleCache? = null
    private var currentMaxMb: Int = -1
    private var databaseProvider: StandaloneDatabaseProvider? = null

    fun markSessionActive(): Long = sessionGen.incrementAndGet()

    fun rootCacheDir(context: Context): File =
        File(context.applicationContext.cacheDir, "prism_media_cache")

    fun exoCacheDir(context: Context): File =
        File(rootCacheDir(context), "exo").apply { mkdirs() }

    fun mpvCacheDir(context: Context): File =
        File(rootCacheDir(context), "mpv").apply { mkdirs() }

    fun isWifiOrEthernet(context: Context): Boolean = runCatching {
        val cm = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return@runCatching false
        val active = cm.activeNetwork ?: return@runCatching false
        val caps = cm.getNetworkCapabilities(active) ?: return@runCatching false
        caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }.getOrDefault(false)

    fun peekExoCache(maxMb: Int): SimpleCache? {
        val clampedMb = maxMb.coerceIn(128, 2048)
        synchronized(lock) {
            return simpleCache?.takeIf { currentMaxMb == clampedMb }
        }
    }

    fun warmExoCacheAsync(context: Context, maxMb: Int) {
        if (peekExoCache(maxMb) != null) return
        val appCtx = context.applicationContext
        ioScope.launch {
            runCatching { getExoCache(appCtx, maxMb) }
        }
    }

    fun getExoCache(context: Context, maxMb: Int): SimpleCache {
        val clampedMb = maxMb.coerceIn(128, 2048)
        val appCtx = context.applicationContext
        synchronized(lock) {
            val existing = simpleCache
            if (existing != null && currentMaxMb == clampedMb) {
                return existing
            }
            if (existing != null) {
                runCatching { existing.release() }
                simpleCache = null
            }
            val dir = exoCacheDir(appCtx)
            val db = databaseProvider ?: StandaloneDatabaseProvider(appCtx).also { databaseProvider = it }
            val evictor = LeastRecentlyUsedCacheEvictor(clampedMb * 1024L * 1024L)
            return SimpleCache(dir, evictor, db).also {
                simpleCache = it
                currentMaxMb = clampedMb
            }
        }
    }

    private fun cleanupTrashDirs(cacheDir: File, movedDir: File?) {
        runCatching { movedDir?.deleteRecursively() }
        runCatching {
            cacheDir.listFiles { f -> f.isDirectory && f.name.startsWith("prism_media_cache_trash_") }
                ?.forEach { runCatching { it.deleteRecursively() } }
        }
    }

    fun clearAll(context: Context) {
        val appCtx = context.applicationContext
        val movedDir: File?
        synchronized(lock) {
            runCatching { simpleCache?.release() }
            simpleCache = null
            currentMaxMb = -1
            val root = rootCacheDir(appCtx)
            movedDir = if (root.exists()) {
                val trash = File(appCtx.cacheDir, "prism_media_cache_trash_${System.nanoTime()}")
                if (root.renameTo(trash)) trash else root
            } else null
        }
        cleanupTrashDirs(appCtx.cacheDir, movedDir)
    }

    fun clearAllIfUnchanged(context: Context, expectedGen: Long) {
        val appCtx = context.applicationContext
        val movedDir: File?
        synchronized(lock) {
            if (sessionGen.get() != expectedGen) return
            runCatching { simpleCache?.release() }
            simpleCache = null
            currentMaxMb = -1
            val root = rootCacheDir(appCtx)
            movedDir = if (root.exists()) {
                val trash = File(appCtx.cacheDir, "prism_media_cache_trash_${System.nanoTime()}")
                if (root.renameTo(trash)) trash else root
            } else null
        }
        cleanupTrashDirs(appCtx.cacheDir, movedDir)
    }

    fun cachedBytesForKey(context: Context, key: String): Long {
        if (key.isBlank()) return 0L
        synchronized(lock) {
            val c = simpleCache ?: return 0L
            return runCatching { c.getCachedSpans(key).sumOf { it.length } }.getOrDefault(0L)
        }
    }

    fun cachedSpansForKey(key: String): List<Pair<Long, Long>> {
        if (key.isBlank()) return emptyList()
        synchronized(lock) {
            val c = simpleCache ?: return emptyList()
            return runCatching {
                c.getCachedSpans(key)
                    .filter { it.isCached && it.length > 0L }
                    .map { it.position to (it.position + it.length) }
            }.getOrDefault(emptyList())
        }
    }

    fun contentLengthForKey(key: String): Long {
        if (key.isBlank()) return -1L
        synchronized(lock) {
            val c = simpleCache ?: return -1L
            return runCatching {
                androidx.media3.datasource.cache.ContentMetadata.getContentLength(c.getContentMetadata(key))
            }.getOrDefault(-1L)
        }
    }

    fun computeTotalSizeBytes(context: Context): Long {
        val dir = rootCacheDir(context.applicationContext)
        if (!dir.exists()) return 0L
        return runCatching {
            dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        }.getOrDefault(0L)
    }

    fun formatBytes(bytes: Long): String = when {
        bytes <= 0L -> "0 B"
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
        bytes < 1024L * 1024L * 1024L -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
        else -> String.format(Locale.US, "%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
    }
}
