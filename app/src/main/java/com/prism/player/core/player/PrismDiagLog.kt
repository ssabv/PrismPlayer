package com.prism.player.core.player

import android.content.Context
import com.prism.player.core.network.redactSensitiveUrl
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

/**
 * Lightweight, redacted persistent ring log written to app-private external storage (`prism_diag.log`).
 * Prevents noisy system/Xposed logcat buffers from evicting critical ISO, Media3, and MPV diagnostics.
 */
object PrismDiagLog {
    private const val MAX_FILE_BYTES = 256L * 1024L
    private const val KEEP_TAIL_BYTES = 128L * 1024L
    private val URL_REGEX = Regex("""https?://\S+""", RegexOption.IGNORE_CASE)
    private val SENSITIVE_HEADER_REGEX = Regex(
        """(?i)(Authorization|api_key|X-Emby-Token|X-MediaBrowser-Token)\s*[:=]\s*[^\s&;,]+"""
    )

    @Volatile
    private var logFile: File? = null

    private val writerExecutor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "PrismDiagLog").apply {
            isDaemon = true
            priority = Thread.MIN_PRIORITY
        }
    }

    private val lock = Any()
    private val timeFmt = SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.US)

    fun init(context: Context) {
        val dir = runCatching { context.getExternalFilesDir(null) }.getOrNull() ?: context.filesDir
        runCatching {
            dir.mkdirs()
            logFile = File(dir, "prism_diag.log")
            log("APP", "=== PrismDiagLog initialized ===")
        }
    }

    fun log(tag: String, msg: String) {
        val target = logFile ?: return
        val safeMsg = redact(msg)
        val ts = synchronized(lock) { timeFmt.format(Date()) }
        val line = "$ts [$tag] $safeMsg\n"
        runCatching {
            writerExecutor.execute {
                runCatching {
                    if (target.exists() && target.length() > MAX_FILE_BYTES) {
                        val bytes = target.readBytes()
                        val start = (bytes.size - KEEP_TAIL_BYTES.toInt()).coerceAtLeast(0)
                        target.writeBytes(bytes.copyOfRange(start, bytes.size))
                    }
                    target.appendText(line)
                }
            }
        }
    }

    private fun redact(raw: String): String {
        val urlCleaned = URL_REGEX.replace(raw) { m -> redactSensitiveUrl(m.value) }
        return SENSITIVE_HEADER_REGEX.replace(urlCleaned) { m ->
            val key = m.groupValues[1]
            "$key=<redacted>"
        }
    }
}
