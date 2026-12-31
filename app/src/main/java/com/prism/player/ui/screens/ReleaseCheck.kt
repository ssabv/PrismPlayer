package com.prism.player.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.prism.player.BuildConfig
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.*
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

internal const val repo = "wenjiu20/PrismPlayer"
private const val day = 86_400_000L
private val stableTag = Regex("""v?\d{1,9}\.\d{1,9}\.\d{1,9}""")
private const val mirror = "https://gh-proxy.com/"
private data class Release(val tag: String, val notes: String, val accelerated: Boolean, val apk: String?)

internal fun releaseApk(tag: String): String? {
    if (!stableTag.matches(tag)) return null
    return "https://github.com/$repo/releases/download/$tag/PrismPlayer-$tag-arm64-v8a.apk"
}

internal fun newerRelease(candidate: String, current: String): Boolean {
    fun parts(tag: String): List<Int>? {
        if (!stableTag.matches(tag)) return null
        return tag.removePrefix("v").split('.').map { it.toInt() }
    }
    val a = parts(candidate) ?: return false
    val b = parts(current) ?: return false
    return a.indices.firstOrNull { a[it] != b[it] }?.let { a[it] > b[it] } ?: false
}

private val client by lazy {
    OkHttpClient.Builder().callTimeout(12, TimeUnit.SECONDS).followRedirects(false).build()
}

private fun latestRelease(accelerated: Boolean): Release {
    val prefix = if (accelerated) mirror else ""
    val request = Request.Builder().url(prefix + "https://api.github.com/repos/$repo/releases/latest")
        .header("Accept", "application/vnd.github+json").header("User-Agent", "PrismPlayer-Android").build()
    return client.newCall(request).execute().use { response ->
        check(response.isSuccessful)
        val json = JSONObject(checkNotNull(response.body).string())
        check(!json.optBoolean("draft") && !json.optBoolean("prerelease"))
        val tag = json.getString("tag_name")
        check(stableTag.matches(tag))
        val notes = json.optString("body").lineSequence()
            .map { it.trim().trimStart('#', ' ').replace("**", "") }
            .filterNot { it.isBlank() || it.contains("SHA-256") }
            .take(12).joinToString("\n").take(800)
        val assets = json.getJSONArray("assets")
        val apk = releaseApk(tag)?.takeIf { url ->
            (0 until assets.length()).any { assets.getJSONObject(it).optString("name") == url.substringAfterLast("/") }
        }
        Release(tag, notes, accelerated, apk)
    }
}

@Composable
internal fun rememberReleaseCheck(visible: Boolean, auto: Boolean): (Boolean) -> Unit {
    val context = LocalContext.current
    val store = remember(context) { context.getSharedPreferences("prism_releases", 0) }
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf<Release?>(null) }
    var failed by remember { mutableStateOf(false) }
    var job by remember { mutableStateOf<Job?>(null) }
    fun message(text: String) = Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
    fun checkNow(explicit: Boolean, accelerated: Boolean = false) {
        if (job?.isActive == true) {
            if (!explicit) return
            job?.cancel()
        }
        if (explicit) {
            message("正在检查更新…")
        }
        if (!accelerated) store.edit().putLong("attempt", System.currentTimeMillis()).apply()
        job = scope.launch {
            try {
                val release = withContext(Dispatchers.IO) { latestRelease(accelerated) }
                if (!accelerated) store.edit().putLong("last", System.currentTimeMillis()).apply()
                if (newerRelease(release.tag, BuildConfig.VERSION_NAME)) {
                    if (explicit || release.tag != store.getString("skip", null)) pending = release
                } else if (explicit) message("当前已是最新稳定版本")
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                if (explicit) failed = true
            }
        }
    }
    LaunchedEffect(auto, visible) {
        if (!auto || !visible) return@LaunchedEffect
        val elapsed = System.currentTimeMillis() - store.getLong("last", 0)
        val sinceAttempt = System.currentTimeMillis() - store.getLong("attempt", 0)
        if (elapsed !in 0L until day && sinceAttempt !in 0L until 3_600_000L) {
            delay(2500)
            checkNow(false)
        }
    }
    if (visible && failed) {
        AlertDialog(
            onDismissRequest = { failed = false },
            title = { Text("暂时无法检查更新") },
            text = { Text("GitHub 未返回有效的发布信息。你可以稍后重试，或在浏览器中查看发布页。") },
            confirmButton = { TextButton(onClick = {
                failed = false
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/$repo/releases"))) }
                    .onFailure { message("未找到可用浏览器") }
            }) { Text("打开发布页") } },
            dismissButton = { TextButton(onClick = { failed = false }) { Text("关闭") } }
        )
    }
    val release = pending
    if (visible && release != null) {
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text("发现新版本 " + release.tag) },
            text = {
                Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
                    Text("当前版本 v" + BuildConfig.VERSION_NAME)
                    Text(if (release.accelerated) "信息来源 · gh-proxy.com 第三方镜像" else "信息来源 · GitHub Releases")
                    if (release.notes.isNotBlank()) Text(release.notes, Modifier.padding(vertical = 12.dp))
                    Text("切换签名前请先备份。")
                    if (release.apk != null) Text("国内加速由 gh-proxy.com 提供，请核对官方 SHA-256。")
                }
            },
            confirmButton = {
                fun openPage(url: String) {
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                        .onSuccess { pending = null }.onFailure { message("未找到可用浏览器") }
                }
                Column {
                    Button(onClick = { openPage("https://github.com/$repo/releases/tag/" + release.tag) },
                        modifier = Modifier.fillMaxWidth()) { Text("GitHub 原站") }
                    release.apk?.let { apk ->
                        OutlinedButton(onClick = { openPage(mirror + apk) },
                            modifier = Modifier.fillMaxWidth()) { Text("国内加速下载") }
                    }
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        store.edit().putString("skip", release.tag).apply()
                        pending = null
                    }) { Text("跳过此版") }
                    TextButton(onClick = { pending = null }) { Text("稍后") }
                }
            }
        )
    }
    return { accelerated -> checkNow(true, accelerated) }
}
