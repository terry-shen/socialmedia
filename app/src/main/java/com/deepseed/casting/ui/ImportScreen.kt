package com.deepseed.casting.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deepseed.casting.R
import com.deepseed.casting.data.AddSummary
import com.deepseed.casting.data.ParsedStation
import com.deepseed.casting.data.PasteTextParser
import com.deepseed.casting.data.StationRepository
import kotlinx.coroutines.launch

@Composable
fun ImportScreen(
    onAdd: (List<ParsedStation>) -> AddSummary,
    onFetchRemote: suspend (String) -> Result<String>,
    onOpenRadio: () -> Unit,
    modifier: Modifier = Modifier
) {
    var text by remember { mutableStateOf("") }
    var remoteUrl by rememberSaveable { mutableStateOf("") }
    var remoteLoading by remember { mutableStateOf(false) }
    var remoteError by remember { mutableStateOf<String?>(null) }
    var outcome by remember { mutableStateOf<AddSummary?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    val parsed = remember(text) { PasteTextParser.parse(text) }
    val clipboard = LocalClipboardManager.current
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()

    fun submitRemote() {
        val url = remoteUrl.trim()
        if (url.isEmpty() || remoteLoading) return
        focusManager.clearFocus()
        remoteLoading = true
        remoteError = null
        scope.launch {
            val result = onFetchRemote(url)
            remoteLoading = false
            result.onSuccess { fetched ->
                text = fetched
                outcome = null
                notice = "已从网络地址获取 ${fetched.length} 个字符并自动解析，请确认预览后追加到列表。"
                scrollState.animateScrollTo(0)
            }.onFailure { error ->
                remoteError = "获取失败：${error.message ?: error.javaClass.simpleName}"
            }
        }
    }

    Column(
        modifier = modifier
            .verticalScroll(scrollState)
            .padding(horizontal = 20.dp, vertical = 8.dp)
    ) {
        Text(
            text = "粘贴文本，自动解析频道",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "支持 M3U / EXTINF（包括 radioinfo 的「Copy EXTINF」）、PLS、纯文本「名称 + 地址」、radio-browser JSON，以及 radioinfo 结果页 HTML。粘贴即解析，确认后追加到列表末尾。",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "广播源文本",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = {
                val clip = clipboard.getText()?.text
                if (clip.isNullOrBlank()) {
                    notice = "剪贴板里没有可读取的文本"
                } else {
                    text = clip
                    outcome = null
                    notice = null
                    focusManager.clearFocus()
                }
            }) {
                Icon(
                    painter = painterResource(R.drawable.ic_paste),
                    contentDescription = null,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(Modifier.width(5.dp))
                Text("从剪贴板粘贴")
            }
            if (text.isNotEmpty()) {
                TextButton(onClick = {
                    text = ""
                    outcome = null
                    notice = null
                }) {
                    Text("清空")
                }
            }
        }
        OutlinedTextField(
            value = text,
            onValueChange = { value ->
                text = value
                outcome = null
                notice = null
            },
            modifier = Modifier.fillMaxWidth(),
            placeholder = {
                Text(
                    text = "#EXTM3U\n#EXTINF:-1 tvg-country=\"CN\" group-title=\"新闻\",我的电台\nhttps://example.com/stream.mp3",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                )
            },
            textStyle = MaterialTheme.typography.bodyMedium,
            minLines = 6,
            maxLines = 12,
            shape = RoundedCornerShape(16.dp)
        )
        if (notice != null) {
            Spacer(Modifier.height(8.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.tertiaryContainer
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_info),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = notice ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
            }
        }
        if (text.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            ParsePreview(
                parsed = parsed,
                onClear = {
                    text = ""
                    outcome = null
                    notice = null
                }
            )
        }
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = {
                val result = onAdd(parsed.stations)
                outcome = result
                text = ""
                notice = null
                focusManager.clearFocus()
            },
            enabled = parsed.stations.isNotEmpty(),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(14.dp)
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_import),
                contentDescription = null,
                modifier = Modifier.size(19.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                if (parsed.stations.isEmpty()) {
                    "追加到列表"
                } else {
                    "追加到列表（${parsed.stations.size}）"
                }
            )
        }
        outcome?.let { result ->
            Spacer(Modifier.height(12.dp))
            ImportOutcomeCard(result = result, onOpenRadio = onOpenRadio)
        }
        Spacer(Modifier.height(18.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(Modifier.height(18.dp))
        Text(
            text = "或从网络地址导入",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "填入 M3U / PLS 播放列表或文本列表的网址，获取后会放进上面的文本框，自动解析并等待你确认。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = remoteUrl,
            onValueChange = { value ->
                remoteUrl = value
                remoteError = null
            },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("播放列表地址") },
            placeholder = { Text("https://example.com/radio.m3u") },
            leadingIcon = {
                Icon(
                    painter = painterResource(R.drawable.ic_link),
                    contentDescription = null
                )
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Uri,
                imeAction = ImeAction.Go
            ),
            keyboardActions = KeyboardActions(onGo = { submitRemote() })
        )
        Spacer(Modifier.height(10.dp))
        Button(
            onClick = { submitRemote() },
            enabled = remoteUrl.isNotBlank() && !remoteLoading,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = RoundedCornerShape(14.dp)
        ) {
            if (remoteLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary
                )
                Spacer(Modifier.width(8.dp))
            } else {
                Icon(
                    painter = painterResource(R.drawable.ic_link),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(if (remoteLoading) "获取中…" else "获取并解析")
        }
        if (remoteError != null) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = remoteError ?: "",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }
        Spacer(Modifier.height(18.dp))
        Text(
            text = "格式示例",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(8.dp))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = Color(0xFF0D131C)
        ) {
            Text(
                text = "#EXTM3U\n#EXTINF:-1 tvg-country=\"CN\" group-title=\"新闻\",中国之声\nhttps://example.com/radio.m3u8\n#EXTINF:-1,我的电台\nhttp://example.com/live.mp3",
                modifier = Modifier.padding(14.dp),
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = "也可以直接粘贴只有地址的行，或用「名称 | 地址」的普通文本。",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun ParsePreview(
    parsed: com.deepseed.casting.data.ParseResult,
    onClear: () -> Unit
) {
    val count = parsed.stations.size
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(
                    icon = if (count > 0) R.drawable.ic_check_circle else R.drawable.ic_error_outline,
                    tint = if (count > 0) MaterialTheme.colorScheme.secondary
                    else MaterialTheme.colorScheme.error
                )
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = if (count > 0) "识别到 $count 个电台" else "未识别到有效电台",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (parsed.ignoredLines > 0) {
                        Text(
                            text = "忽略了 ${parsed.ignoredLines} 行无法解析的内容",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                TextButton(onClick = onClear) {
                    Text("清空")
                }
            }
            if (count > 0) {
                Spacer(Modifier.height(8.dp))
                parsed.stations.take(5).forEachIndexed { index, station ->
                    Row(
                        modifier = Modifier.padding(vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${index + 1}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = station.name,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = StationRepository.fallbackName(station.url),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                if (count > 5) {
                    Text(
                        text = "… 以及另外 ${count - 5} 个电台",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            } else {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "支持 M3U / EXTINF、PLS、名称 + 地址、radio-browser JSON、radioinfo 结果页。请确认流地址以 http:// 或 https:// 开头。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ImportOutcomeCard(
    result: AddSummary,
    onOpenRadio: () -> Unit
) {
    val addedCount = result.added.size
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = if (addedCount > 0) MaterialTheme.colorScheme.surfaceContainerHigh
        else MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                IconBadge(
                    icon = if (addedCount > 0) R.drawable.ic_check_circle else R.drawable.ic_info,
                    tint = if (addedCount > 0) MaterialTheme.colorScheme.secondary
                    else MaterialTheme.colorScheme.tertiary
                )
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = if (addedCount > 0) {
                            "已追加 $addedCount 个电台到列表末尾"
                        } else {
                            "没有新增电台"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = if (addedCount > 0) {
                            "跳过 ${result.skipped} 个重复或无效地址。新电台已加入，收藏的频道仍排在最前。"
                        } else {
                            "共 ${result.skipped} 个地址已存在或无效。"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (addedCount > 0) {
                Spacer(Modifier.height(8.dp))
                result.added.take(5).forEach { station ->
                    Row(
                        modifier = Modifier.padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.secondary)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = station.name,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (addedCount > 5) {
                    Text(
                        text = "… 以及另外 ${addedCount - 5} 个",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 3.dp)
                    )
                }
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onOpenRadio) {
                        Text("去电台列表")
                    }
                }
            }
        }
    }
}
