package com.prism.player.core.cache

import android.content.Context
import coil.Coil
import coil.annotation.ExperimentalCoilApi
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.size.Scale
import java.io.File
import java.util.Locale

object ImageCacheHelper {
    const val IMAGE_CACHE_DIR = "prism_image_cache"

    fun computeImageCacheSizeBytes(context: Context): Long {
        val dirs = listOf(
            File(context.cacheDir, IMAGE_CACHE_DIR),
            File(context.cacheDir, "image_cache")
        )
        return dirs.sumOf { folderSize(it) }
    }

    @OptIn(ExperimentalCoilApi::class)
    fun clearImageCache(context: Context): Long {
        val before = computeImageCacheSizeBytes(context)
        runCatching {
            val loader = Coil.imageLoader(context)
            loader.memoryCache?.clear()
            loader.diskCache?.clear()
        }
        listOf(
            File(context.cacheDir, IMAGE_CACHE_DIR),
            File(context.cacheDir, "image_cache")
        ).forEach { dir ->
            runCatching { dir.deleteRecursively() }
        }
        return before
    }

    fun formatBytes(bytes: Long): String {
        return when {
            bytes >= 1024L * 1024L * 1024L ->
                String.format(Locale.US, "%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
            bytes >= 1024L * 1024L ->
                String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
            bytes >= 1024L ->
                String.format(Locale.US, "%.0f KB", bytes / 1024.0)
            else -> "0 KB"
        }
    }

    fun cacheKey(itemId: String, imageType: String, imageTag: String?, sizeTier: String): String {
        return "v3_${itemId}_${imageType}_${imageTag?.takeIf { it.isNotBlank() } ?: "0"}_$sizeTier"
    }

    fun buildCachedImageRequest(
        context: Context,
        url: String,
        itemId: String,
        imageType: String,
        imageTag: String?,
        sizeTier: String,
        placeholderKey: String? = null
    ): ImageRequest {
        val account = url.substringAfter("#prism-account=", "")
        val prefix = if (account.isBlank()) "" else "fn:$account:"
        val key = prefix + cacheKey(itemId, imageType, imageTag, sizeTier)
        return ImageRequest.Builder(context)
            .data(url)
            .memoryCacheKey(key)
            .diskCacheKey(key)
            .apply {
                // Painter and prefetch requests don't have AsyncImage's layout
                // constraints. Bound large originals even if a server ignores MaxWidth.
                when (sizeTier) {
                    "w1600" -> size(1600, 1200).scale(Scale.FIT)
                    "w1200" -> size(1200, 1800).scale(Scale.FIT)
                    "w720" -> if (imageType == "logo") size(720, 480).scale(Scale.FIT)
                }
                if (!placeholderKey.isNullOrBlank()) {
                    placeholderMemoryCacheKey(prefix + placeholderKey)
                }
            }
            .memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
            .crossfade(false)
            .build()
    }

    /** Tied to the caller's lifetime. Cancellation also stops the in-flight request. */
    suspend fun prefetch(context: Context, request: ImageRequest) {
        Coil.imageLoader(context).execute(request)
    }

    private fun folderSize(file: File): Long {
        if (!file.exists()) return 0L
        if (file.isFile) return file.length()
        val children = file.listFiles() ?: return 0L
        var sum = 0L
        for (child in children) {
            sum += folderSize(child)
        }
        return sum
    }
}
