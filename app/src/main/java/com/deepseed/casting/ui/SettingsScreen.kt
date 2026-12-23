package com.deepseed.casting.ui

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.deepseed.casting.R
import com.deepseed.casting.data.AddSummary
import com.deepseed.casting.data.AppSettings
import com.deepseed.casting.data.ParsedStation
import com.deepseed.casting.data.StationRepository

enum class SettingsPage {
    MENU,
    IMPORT,
    DIAGNOSTICS
}

@Composable
fun SettingsScreen(
    settings: AppSettings,
    page: SettingsPage,
    tvController: TvWebController,
    onPageChange: (SettingsPage) -> Unit,
    onClose: () -> Unit,
    onSave: (String, String) -> Unit,
    onAdd: (List<ParsedStation>) -> AddSummary,
    onFetchRemote: suspend (String) -> Result<String>,
    onOpenRadio: () -> Unit,
    onOpenTv: () -> Unit,
    modifier: Modifier = Modifier
) {
    var editingUrls by remember { mutableStateOf(false) }

    BackHandler(enabled = !editingUrls) {
        if (page == SettingsPage.MENU) onClose() else onPageChange(SettingsPage.MENU)
    }

    Box(
        modifier = modifier
            .fillMaxHeight()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(Modifier.fillMaxWidth()) {
                SettingsTopBar(
                title = when (page) {
                    SettingsPage.IMPORT -> "导入广播源"
                    SettingsPage.DIAGNOSTICS -> "电视页诊断"
                    SettingsPage.MENU -> "设置"
                },
                subtitle = when (page) {
                    SettingsPage.IMPORT -> "粘贴文本自动解析，追加到电台列表末尾"
                    SettingsPage.DIAGNOSTICS -> "WebView 状态、页面快照与连接测试"
                    SettingsPage.MENU -> "服务地址、导入与电视页诊断"
                },
                onBack = {
                    if (page == SettingsPage.MENU) onClose() else onPageChange(SettingsPage.MENU)
                }
            )
            when (page) {
                SettingsPage.MENU -> Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.TopCenter
                ) {
                    SettingsMenu(
                        settings = settings,
                        onImport = { onPageChange(SettingsPage.IMPORT) },
                        onDiagnostics = { onPageChange(SettingsPage.DIAGNOSTICS) },
                        onEditUrls = { editingUrls = true },
                        modifier = Modifier
                            .fillMaxHeight()
                            .widthIn(max = 780.dp)
                            .fillMaxWidth()
                    )
                }

                SettingsPage.IMPORT -> Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.TopCenter
                ) {
                    ImportScreen(
                        onAdd = onAdd,
                        onFetchRemote = onFetchRemote,
                        onOpenRadio = onOpenRadio,
                        modifier = Modifier
                            .fillMaxHeight()
                            .widthIn(max = 780.dp)
                            .fillMaxWidth()
                    )
                }

                SettingsPage.DIAGNOSTICS -> Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.TopCenter
                ) {
                    TvDiagnosticsContent(
                        controller = tvController,
                        onOpenTv = onOpenTv,
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 780.dp)
                    )
                }
            }
        }
    }

    if (editingUrls) {
        SettingsUrlDialog(
            settings = settings,
            onDismiss = { editingUrls = false },
            onSave = { famelackUrl, radioInfoUrl ->
                onSave(famelackUrl, radioInfoUrl)
                editingUrls = false
            }
        )
    }

}

@Composable
private fun SettingsTopBar(
    title: String,
    subtitle: String,
    onBack: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
            .padding(start = 4.dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(
                painter = painterResource(R.drawable.ic_arrow_back),
                contentDescription = "返回",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SettingsMenu(
    settings: AppSettings,
    onImport: () -> Unit,
    onDiagnostics: () -> Unit,
    onEditUrls: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SettingsMenuRow(
            icon = R.drawable.ic_import,
            title = "导入广播源",
            subtitle = "粘贴文本或远程地址，解析后追加到电台列表",
            actionLabel = "进入",
            onClick = onImport
        )
        SettingsMenuRow(
            icon = R.drawable.ic_link,
            title = "Famelack 电视页面地址",
            subtitle = settings.famelackUrl,
            actionLabel = "编辑",
            onClick = onEditUrls
        )
        SettingsMenuRow(
            icon = R.drawable.ic_search,
            title = "RadioInfo 搜索服务地址",
            subtitle = settings.radioInfoUrl,
            actionLabel = "编辑",
            onClick = onEditUrls
        )
        SettingsMenuRow(
            icon = R.drawable.ic_diagnostics,
            title = "电视页诊断",
            subtitle = "WebView 版本、页面状态、控制台与连接测试",
            actionLabel = "进入",
            onClick = onDiagnostics
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = "修改后立即生效。Famelack 页面在「电视」页加载；RadioInfo 用于「发现」页搜索。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "声视界 1.1.4 · 电视后台播放 / 页面保活 / WebView 返回 / 设置内诊断",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun SettingsMenuRow(
    @DrawableRes icon: Int,
    title: String,
    subtitle: String,
    actionLabel: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(icon),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(10.dp))
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun SettingsUrlDialog(
    settings: AppSettings,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    var famelackUrl by remember { mutableStateOf(settings.famelackUrl) }
    var radioInfoUrl by remember { mutableStateOf(settings.radioInfoUrl) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("编辑服务地址") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Famelack 电视页面地址",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                OutlinedTextField(
                    value = famelackUrl,
                    onValueChange = {
                        famelackUrl = it
                        error = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text(AppSettings.DEFAULT_FAMELACK_URL) },
                    shape = RoundedCornerShape(14.dp)
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "RadioInfo 搜索服务地址",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                OutlinedTextField(
                    value = radioInfoUrl,
                    onValueChange = {
                        radioInfoUrl = it
                        error = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text(AppSettings.DEFAULT_RADIOINFO_URL) },
                    shape = RoundedCornerShape(14.dp)
                )
                if (error != null) {
                    Text(
                        text = error ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = {
                        famelackUrl = AppSettings.DEFAULT_FAMELACK_URL
                        radioInfoUrl = AppSettings.DEFAULT_RADIOINFO_URL
                        error = null
                    }) {
                        Text("恢复默认")
                    }
                }
                Text(
                    text = "修改后立即生效。Famelack 页面在「电视」页加载；RadioInfo 用于「发现」页搜索。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val famelack = famelackUrl.trim()
                val radioInfo = radioInfoUrl.trim().trimEnd('/')
                if (!StationRepository.isHttpUrl(famelack) ||
                    !StationRepository.isHttpUrl(radioInfo)
                ) {
                    error = "两个地址都必须以 http:// 或 https:// 开头"
                } else {
                    onSave(famelack, radioInfo)
                }
            }) {
                Text("保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        },
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(24.dp)
    )
}
