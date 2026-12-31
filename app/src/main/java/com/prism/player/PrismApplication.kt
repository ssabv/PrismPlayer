package com.prism.player

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.SvgDecoder
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.prism.player.core.cache.ImageCacheHelper
import com.prism.player.core.player.PrismDiagLog
import com.prism.player.core.settings.PrismPreferences
import java.io.File

class PrismApplication : Application(), ImageLoaderFactory {
    override fun onCreate() {
        super.onCreate()
        PrismDiagLog.init(this)
    }

    override fun newImageLoader(): ImageLoader {
        val prefs = PrismPreferences(this)
        val limitMb = prefs.settings.value.imageCacheLimitMb.coerceIn(200, 300)
        return ImageLoader.Builder(this)
            .okHttpClient {
                okhttp3.OkHttpClient.Builder()
                    .addInterceptor { chain ->
                        val req = chain.request()
                        val urlStr = req.url.toString()
                        val path = req.url.encodedPath
                        if (path.contains("/api/v1/sys/img/")) {
                            val token = com.prism.player.core.server.FeiniuAuthRegistry.tokenForUrl(urlStr)
                            val b = req.newBuilder()
                                .header("X-Trim-Client", "web")
                                .header("X-Trim-Client-Version", "631")
                                .header("authx", com.prism.player.core.server.FeiniuMediaClient.computeAuthx(path, ""))
                            if (!token.isNullOrBlank()) {
                                b.header("Authorization", token)
                            }
                            chain.proceed(b.build())
                        } else {
                            chain.proceed(req)
                        }
                    }
                    .build()
            }
            .components {
                add(SvgDecoder.Factory())
            }
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(File(cacheDir, ImageCacheHelper.IMAGE_CACHE_DIR))
                    .maxSizeBytes(limitMb.toLong() * 1024L * 1024L)
                    .build()
            }
            .respectCacheHeaders(false)
            .crossfade(false)
            .build()
    }
}
