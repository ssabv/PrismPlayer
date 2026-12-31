package com.prism.player

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.SvgDecoder
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.prism.player.core.cache.ImageCacheHelper
import com.prism.player.core.player.ImageIntegrityLogic
import com.prism.player.core.player.PrismDiagLog
import com.prism.player.core.settings.PrismPreferences
import okhttp3.ResponseBody.Companion.toResponseBody
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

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
                    .connectTimeout(15, TimeUnit.SECONDS)
                    .readTimeout(25, TimeUnit.SECONDS)
                    .retryOnConnectionFailure(true)
                    .addInterceptor { chain ->
                        val req = chain.request()
                        val urlStr = req.url.toString()
                        val path = req.url.encodedPath
                        val finalReq = if (path.contains("/api/v1/sys/img/")) {
                            val token = com.prism.player.core.server.FeiniuAuthRegistry.tokenForUrl(urlStr)
                            val b = req.newBuilder()
                                .header("X-Trim-Client", "web")
                                .header("X-Trim-Client-Version", "631")
                                .header("authx", com.prism.player.core.server.FeiniuMediaClient.computeAuthx(path, ""))
                            if (!token.isNullOrBlank()) {
                                b.header("Authorization", token)
                            }
                            b.build()
                        } else {
                            req
                        }
                        fun fetchVerified(request: okhttp3.Request): Pair<okhttp3.Response, Boolean> {
                            val resp = chain.proceed(request)
                            if (!resp.isSuccessful) return resp to true
                            val body = resp.body ?: return resp to false
                            val ct = resp.header("Content-Type")
                            val declaredLen = resp.header("Content-Length")?.toLongOrNull() ?: -1L
                            val mediaType = body.contentType()
                            val bytes = body.bytes()
                            val complete = ImageIntegrityLogic.isCompleteImageBytes(bytes, ct, declaredLen)
                            val rebuilt = resp.newBuilder().body(bytes.toResponseBody(mediaType)).build()
                            return rebuilt to complete
                        }
                        val (firstResp, firstOk) = fetchVerified(finalReq)
                        if (firstOk) return@addInterceptor firstResp
                        firstResp.close()
                        val retryReq = finalReq.newBuilder().header("Connection", "close").build()
                        val (retryResp, retryOk) = fetchVerified(retryReq)
                        if (retryOk) return@addInterceptor retryResp
                        retryResp.close()
                        throw IOException("Truncated image response")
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
