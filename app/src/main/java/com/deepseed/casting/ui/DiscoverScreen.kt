package com.deepseed.casting.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.deepseed.casting.DiscoverState
import com.deepseed.casting.R

@Composable
fun DiscoverScreen(
    query: String,
    onQueryChange: (String) -> Unit,
    state: DiscoverState,
    baseUrl: String,
    onSearch: (String) -> Unit,
    onAddSelected: (Set<String>) -> Unit,
    onDismissSelection: () -> Unit,
    onReopenSelection: () -> Unit,
    onOpenRadio: () -> Unit,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current
    val loading = state is DiscoverState.Loading
    val canSearch = query.isNotBlank() && !loading
    val scrollState = rememberScrollState()

    fun submit() {
        val q = query.trim()
        if (q.isEmpty() || loading) return
        focusManager.clearFocus()
        onSearch(q)
    }

    Column(
        modifier = modifier
            .verticalScroll(scrollState)
            .padding(horizontal = 20.dp, vertical = 8.dp)
    ) {
        Text(
            text = "搜索全球电台，选择要添加的频道",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "接入 radioinfo.duckdns.org（ReelAudio）。搜索完成后会弹出结果列表，只有勾选的电台才会加入你的列表；重复地址按规范化 URL 做唯一性检查并自动跳过。",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(16.dp))
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("关键词") },
            placeholder = { Text("例如：jazz、中国、news") },
            leadingIcon = {
                Icon(
                    painter = painterResource(R.drawable.ic_search),
                    contentDescription = null
                )
            },
            trailingIcon = if (query.isNotEmpty() && !loading) {
                {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(
                            painter = painterResource(R.drawable.ic_close),
                            contentDescription = "清空关键词"
                        )
                    }
                }
            } else {
                null
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { submit() })
        )
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = { submit() },
            enabled = canSearch,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(14.dp)
        ) {
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(if (loading) "正在搜索…" else "搜索")
        }
        Spacer(Modifier.height(14.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "试试：",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            listOf("jazz", "中国", "news").forEach { keyword ->
                KeywordChip(
                    text = keyword,
                    enabled = !loading,
                    onClick = { onQueryChange(keyword) }
                )
            }
        }
        Spacer(Modifier.height(18.dp))
        when (state) {
            is DiscoverState.Idle -> InfoCard(
                icon = R.drawable.ic_info,
                title = "先搜索，再勾选",
                body = "点击「搜索」后不会直接改列表；搜索完成会弹出结果列表，勾选后点「添加所选」才会加入。关键词可以是电台名称、国家或语言（例如 jazz、中国、news）。"
            )

            is DiscoverState.Loading -> StatusCard(
                icon = R.drawable.ic_search,
                title = "正在搜索「${state.query}」…",
                body = "正在连接 radioinfo.duckdns.org 并解析结果，完成后会弹出可勾选的结果列表。",
                trailing = {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            )

            is DiscoverState.Error -> ErrorCard(
                title = "搜索失败",
                message = state.message,
                onRetry = { onSearch(state.query) }
            )

            is DiscoverState.Success -> {
                if (state.candidates.isEmpty()) {
                    InfoCard(
                        icon = R.drawable.ic_search,
                        title = "没有找到可用的电台结果",
                        body = "共返回 ${state.total} 条结果，没有有效且不重复的候选（重复 ${state.duplicateCount} 个、无效 ${state.invalidCount} 个）。换一个关键词再试试。当前搜索服务：$baseUrl"
                    )
                } else {
                    SuccessCard(
                        state = state,
                        onOpenRadio = onOpenRadio,
                        onReopenSelection = onReopenSelection
                    )
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        Text(
            text = "数据来源：ReelAudio（radioinfo.duckdns.org）\n当前搜索服务：$baseUrl",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(20.dp))
    }

    if (state is DiscoverState.Success && state.dialogOpen) {
        DiscoverSelectionDialog(
            state = state,
            onDismiss = onDismissSelection,
            onConfirm = onAddSelected
        )
    }
}

@Composable
private fun KeywordChip(
    text: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .clickable(enabled = enabled, onClick = onClick),
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun InfoCard(
    icon: Int,
    title: String,
    body: String
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.Top
        ) {
            IconBadge(icon = icon, tint = MaterialTheme.colorScheme.tertiary)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun StatusCard(
    icon: Int,
    title: String,
    body: String,
    trailing: @Composable (() -> Unit)? = null
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.Top
        ) {
            IconBadge(icon = icon, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (trailing != null) {
                Spacer(Modifier.width(10.dp))
                trailing()
            }
        }
    }
}

@Composable
private fun ErrorCard(
    title: String,
    message: String,
    onRetry: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.errorContainer
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painter = painterResource(R.drawable.ic_error_outline),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
            Spacer(Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onRetry) {
                    Text("重试", color = MaterialTheme.colorScheme.onErrorContainer)
                }
            }
        }
    }
}

@Composable
private fun SuccessCard(
    state: DiscoverState.Success,
    onOpenRadio: () -> Unit,
    onReopenSelection: () -> Unit
) {
    val selectableCount = state.candidates.count { !it.alreadyInLibrary }
    val existingCount = state.candidates.count { it.alreadyInLibrary }
    val summary = state.lastSummary
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                IconBadge(icon = R.drawable.ic_check_circle, tint = MaterialTheme.colorScheme.secondary)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = if (summary != null) "已添加 ${summary.added.size} 个电台" else "搜索结果已就绪",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (summary != null) {
                            "关键词「${state.query}」共返回 ${state.total} 条结果：本次实际新增 ${summary.added.size} 个，跳过 ${summary.skipped} 个已在列表或重复的项；还有 $selectableCount 个未添加。未勾选的电台不会加入列表。"
                        } else {
                            "关键词「${state.query}」共返回 ${state.total} 条结果：可添加 $selectableCount 个，已在列表 $existingCount 个，搜索结果内重复 ${state.duplicateCount} 个、无效 ${state.invalidCount} 个。只有勾选的电台才会加入列表。"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (summary != null && summary.added.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF0D131C)
                ) {
                    Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                        summary.added.take(8).forEachIndexed { index, station ->
                            Row(Modifier.padding(vertical = 3.dp)) {
                                Text(
                                    text = "${index + 1}.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.width(22.dp)
                                )
                                Text(
                                    text = station.name,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        if (summary.added.size > 8) {
                            Text(
                                text = "… 以及另外 ${summary.added.size - 8} 个",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 3.dp)
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                if (selectableCount > 0) {
                    TextButton(onClick = onReopenSelection) {
                        Text(if (summary == null) "查看并添加" else "继续选择")
                    }
                }
                TextButton(onClick = onOpenRadio) {
                    Text("去电台列表")
                }
            }
        }
    }
}

@Composable
private fun DiscoverSelectionDialog(
    state: DiscoverState.Success,
    onDismiss: () -> Unit,
    onConfirm: (Set<String>) -> Unit
) {
    var selectedKeys by remember(state.query) { mutableStateOf(emptySet<String>()) }
    val selectableKeys = state.candidates
        .filter { !it.alreadyInLibrary }
        .mapTo(LinkedHashSet()) { it.normalizedUrl }
    val selectableCount = selectableKeys.size
    val existingCount = state.candidates.count { it.alreadyInLibrary }
    val selectedCount = selectedKeys.count { it in selectableKeys }

    fun toggle(key: String) {
        selectedKeys = if (key in selectedKeys) selectedKeys - key else selectedKeys + key
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .widthIn(max = 680.dp)
                .heightIn(max = 720.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            Column(Modifier.padding(20.dp)) {
                Text(
                    text = "选择要添加的电台",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "关键词「${state.query}」返回 ${state.total} 条：可添加 $selectableCount 个，已在列表 $existingCount 个" +
                        (if (state.duplicateCount > 0) "，结果内重复 ${state.duplicateCount} 个已过滤" else "") +
                        (if (state.invalidCount > 0) "，无效 ${state.invalidCount} 个已过滤" else "") +
                        "。只有勾选的才会加入列表。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = { selectedKeys = selectableKeys },
                        enabled = selectableCount > 0 && selectedCount < selectableCount
                    ) {
                        Text("全选可添加")
                    }
                    if (selectedCount > 0) {
                        TextButton(onClick = { selectedKeys = emptySet() }) {
                            Text("取消全选")
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = "已选 $selectedCount",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(4.dp))
                LazyColumn(
                    modifier = Modifier
                        .align(Alignment.Start)
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(state.candidates, key = { it.normalizedUrl }) { candidate ->
                        val selectable = !candidate.alreadyInLibrary
                        val checked = candidate.normalizedUrl in selectedKeys
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(enabled = selectable) {
                                    toggle(candidate.normalizedUrl)
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked && selectable,
                                onCheckedChange = {
                                    if (selectable) toggle(candidate.normalizedUrl)
                                },
                                enabled = selectable
                            )
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(start = 8.dp, end = 8.dp)
                            ) {
                                Text(
                                    text = candidate.station.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val meta = listOf(
                                    candidate.station.country,
                                    candidate.station.language,
                                    candidate.station.tags
                                ).filter { it.isNotBlank() }.joinToString(" · ")
                                if (meta.isNotEmpty()) {
                                    Text(
                                        text = meta,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = candidate.station.url,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (!selectable) {
                                Text(
                                    text = "已在列表中",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                if (selectableCount == 0) {
                    Text(
                        text = "结果中没有可添加的新电台，关闭即可。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("取消")
                    }
                    Spacer(Modifier.width(4.dp))
                    Button(
                        onClick = { onConfirm(selectedKeys) },
                        enabled = selectedCount > 0,
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(if (selectedCount > 0) "添加所选（$selectedCount）" else "添加所选")
                    }
                }
            }
        }
    }
}
