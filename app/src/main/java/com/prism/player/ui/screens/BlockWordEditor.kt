package com.prism.player.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
internal fun BlockWordEditor(value: String, foreground: Color, update: (String) -> Unit) {
    val words = remember(value) {
        value.split(',', '，', ';', '；', '\n').map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    }
    var editing by remember(value) { mutableStateOf<String?>(null) }
    Column {
        words.forEach { word ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(word, Modifier.weight(1f), color = foreground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                TextButton({ editing = word }) { Text("编辑", color = foreground) }
                TextButton({ update((words - word).joinToString(",")) }) { Text("删除", color = foreground) }
            }
        }
        TextButton({ editing = "" }) { Text("＋ 添加屏蔽词", color = foreground) }
    }
    editing?.let { original ->
        var draft by remember(original) { mutableStateOf(original) }
        val word = draft.trim()
        val valid = word.isNotBlank() && word.none { it in ",，;；\n" } && (word == original || word !in words)
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text(if (original.isEmpty()) "添加屏蔽词" else "编辑屏蔽词") },
            text = {
                OutlinedTextField(draft, { draft = it }, singleLine = true, isError = word.isNotEmpty() && !valid,
                    label = { Text("每次填写一个不重复的词") }, modifier = Modifier.fillMaxWidth())
            },
            confirmButton = {
                TextButton(onClick = {
                    val next = if (original.isEmpty()) words + word else words.map { if (it == original) word else it }
                    editing = null
                    update(next.joinToString(","))
                }, enabled = valid) { Text("保存") }
            },
            dismissButton = { TextButton({ editing = null }) { Text("取消") } }
        )
    }
}
