package com.prism.player.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prism.player.BuildConfig

@Composable
internal fun AboutPrism(checkUpdate: (Boolean) -> Unit) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    fun browse(path: String) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/$repo" + path))) }
            .onFailure { Toast.makeText(context, "未找到可用浏览器", Toast.LENGTH_SHORT).show() }
    }
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp))
            .background(Brush.linearGradient(listOf(colors.primary.copy(alpha = .13f), colors.secondary.copy(alpha = .06f))))
            .padding(24.dp)) {
            Text("PrismPlayer · Android", color = colors.primary, fontSize = 11.sp)
            Text("棱镜", Modifier.padding(vertical = 8.dp), fontSize = 30.sp, fontWeight = FontWeight.Bold, color = colors.onSurface)
            Text("v${BuildConfig.VERSION_NAME}  ·  构建 ${BuildConfig.VERSION_CODE}  ·  arm64-v8a", color = colors.onSurface, fontSize = 13.sp)
        }
        Column(Modifier.clip(RoundedCornerShape(22.dp)).background(colors.surface.copy(alpha = .8f))) {
            AboutRow("检查更新", "GitHub 官方稳定版") { checkUpdate(false) }
            AboutRow("国内加速检查", "第三方线路 · gh-proxy.com") { checkUpdate(true) }
            AboutRow("版本记录", "查看全部发布说明") { browse("/releases") }
        }
        Column(Modifier.clip(RoundedCornerShape(22.dp)).background(colors.surface.copy(alpha = .8f))) {
            AboutRow("项目主页", "GitHub · " + repo) { browse("") }
            AboutRow("反馈问题", "提交前请移除日志中的隐私信息") { browse("/issues") }
            AboutRow("开源许可", "GPL-3.0-or-later") { browse("/blob/main/LICENSE") }
            AboutRow("第三方致谢", "组件、作者与许可说明") { browse("/blob/main/THIRD_PARTY_NOTICES.md") }
        }
        Text("首页每天自动检查一次官方稳定版。国内加速仅在你主动选择时使用，下载后请核对官方 SHA-256。", color = colors.onSurfaceVariant, fontSize = 12.sp,
            modifier = Modifier.padding(horizontal = 10.dp))
    }
}

@Composable
private fun AboutRow(title: String, detail: String, action: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = action).padding(horizontal = 18.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Medium, fontSize = 16.sp)
            Text(detail, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
