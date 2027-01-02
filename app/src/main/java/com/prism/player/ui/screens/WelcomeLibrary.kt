package com.prism.player.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prism.player.core.player.MediaSource
import com.prism.player.core.player.RecentPlaybackItem
import com.prism.player.ui.components.queryFileName
import com.prism.player.ui.theme.LocalIsDarkTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.sin

private data class Scene(val name: String, val description: String, val sky: Color, val light: Color, val land: Color)

private val scenes = listOf(
    Scene("云海之上", "电影  ·  冒险  ·  1 小时 48 分", Color(0xFF72B6EA), Color(0xFFFFE7B9), Color(0xFF214573)),
    Scene("潮汐来信", "剧集  ·  剧情  ·  共 8 集", Color(0xFFEE947F), Color(0xFFFFE0AE), Color(0xFF76395B)),
    Scene("极夜航线", "纪录片  ·  自然  ·  52 分钟", Color(0xFF283878), Color(0xFF6DE6DB), Color(0xFF0D284C)),
    Scene("山野漫游", "动画  ·  奇幻  ·  共 12 集", Color(0xFF86CFBA), Color(0xFFFFF2BF), Color(0xFF175653))
)

@Composable
internal fun WelcomeLibrary(
    recent: List<RecentPlaybackItem>,
    resume: (RecentPlaybackItem) -> Unit,
    add: () -> Unit,
    open: (MediaSource) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val name = withContext(Dispatchers.IO) {
                runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                runCatching { queryFileName(context, uri) }.getOrNull().orEmpty().ifBlank { "本地视频" }
            }
            open(MediaSource(uri.toString(), name, entryUri = uri.toString(), isLocalUri = true))
        }
    }
    val pager = rememberPagerState { scenes.size }
    val colors = MaterialTheme.colorScheme
    val isDark = LocalIsDarkTheme.current
    val accent = if (isDark) Color(0xFF95C8FF) else Color(0xFF145CCC)
    val page = if (isDark) Modifier.background(colors.background) else {
        val sky = lerp(colors.background, scenes[pager.currentPage].sky, 0.19f)
        Modifier.background(Brush.verticalGradient(listOf(sky, colors.background)))
    }
    Column(
        Modifier.fillMaxSize().then(page)
            .statusBarsPadding().verticalScroll(rememberScrollState()).padding(top = 20.dp, bottom = 132.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("棱镜", color = colors.onBackground, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Text("  PRISM", color = accent, fontWeight = FontWeight.Bold, letterSpacing = 2.sp, fontSize = 13.sp)
            Spacer(Modifier.weight(1f))
            Text("示例片库  ${pager.currentPage + 1} / ${scenes.size}", color = colors.onSurfaceVariant, fontSize = 12.sp)
        }
        Spacer(Modifier.height(18.dp))
        HorizontalPager(state = pager, contentPadding = PaddingValues(horizontal = 20.dp), pageSpacing = 10.dp) { index ->
            val scene = scenes[index]
            Box(Modifier.fillMaxWidth().heightIn(min = 234.dp).clip(RoundedCornerShape(28.dp))) {
                Landscape(scene, index, Modifier.matchParentSize())
                Column(Modifier.align(Alignment.BottomStart).padding(22.dp)) {
                    Text(scene.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 27.sp)
                    Text(scene.description, color = Color.White, fontSize = 13.sp)
                }
            }
        }
        Row(Modifier.padding(vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            scenes.indices.forEach {
                val selected = it == pager.currentPage
                Box(Modifier.height(5.dp).width(if (selected) 20.dp else 5.dp).clip(CircleShape)
                    .background(if (selected) accent else colors.onSurfaceVariant.copy(alpha = .28f)))
            }
        }
        Column(Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(horizontal = 20.dp)) {
            Text("开始你的片库", fontSize = 21.sp, fontWeight = FontWeight.Bold, color = colors.onBackground)
            Text("连接 Emby 或 Jellyfin 后，这里会展示你的影片和观看进度。", color = colors.onSurfaceVariant,
                fontSize = 14.sp, lineHeight = 21.sp, modifier = Modifier.padding(top = 6.dp, bottom = 16.dp))
            Button(add, Modifier.fillMaxWidth().heightIn(min = 52.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1461CE))) {
                Icon(Icons.Rounded.Add, null)
                Text("  添加媒体服务器", color = Color.White)
            }
            Spacer(Modifier.height(10.dp))
            FilledTonalButton({ picker.launch(arrayOf("video/*")) }, Modifier.fillMaxWidth().heightIn(min = 52.dp),
                colors = ButtonDefaults.filledTonalButtonColors(containerColor = colors.surface, contentColor = accent)) {
                Icon(Icons.Rounded.PlayArrow, null)
                Text("  打开本地视频")
            }
            if (recent.isNotEmpty()) {
                Text("继续观看", Modifier.padding(vertical = 16.dp), color = colors.onBackground, fontWeight = FontWeight.Bold)
                recent.forEach { item ->
                    Text(item.source.displayName, Modifier.fillMaxWidth().clickable { resume(item) }.padding(vertical = 14.dp),
                        color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun Landscape(scene: Scene, index: Int, modifier: Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        drawRect(Brush.verticalGradient(listOf(scene.sky, scene.light), endY = h * .65f))
        val sun = Offset(w * listOf(.7f, .35f, .61f, .45f)[index], h * .32f)
        drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = .64f), Color.Transparent), sun, h * .42f), h * .42f, sun)
        drawCircle(Color(0xFFFFF6D9), h * (if (index == 2) .075f else .135f), sun)
        if (index == 2) repeat(52) {
            drawCircle(Color.White.copy(alpha = .72f), 1.dp.toPx() * (.25f + it % 4 * .14f),
                Offset(w * ((it * 67) % 101) / 101, h * ((it * 37) % 97) / 225))
        }
        repeat(5) { layer ->
            val ridge = Path().apply {
                moveTo(0f, h)
                for (i in 0..100) {
                    val x = i / 100f
                    val wave = sin(x * 8 + layer + index) + .5f * sin(x * 17 - layer) + .18f * sin(x * 37 + layer)
                    val height = if (index == 1) .025f else .09f
                    lineTo(w * x, h * (.46f + layer * .081f + wave * height))
                }
                lineTo(w, h)
                close()
            }
            drawPath(ridge, lerp(scene.light, scene.land, .28f + layer * .18f))
        }
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color(0xD508142A)), startY = h * .41f))
    }
}
