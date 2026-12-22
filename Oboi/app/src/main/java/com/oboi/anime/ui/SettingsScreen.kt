package com.oboi.anime.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Article
import androidx.compose.material.icons.outlined.DataSaverOn
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.HighQuality
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.NetworkCheck
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oboi.anime.data.AppStore
import com.oboi.anime.data.Changelog
import com.oboi.anime.ui.components.SimpleTopBar
import com.oboi.anime.ui.theme.OboiColors
import java.io.File

private val qualityOptions = listOf(
    "auto" to "自动（最高 4K）",
    "4k" to "4K",
    "1080p" to "1080P",
    "720p" to "720P",
    "480p" to "480P",
)

private val speedOptions = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)

/** 设置中心：分组栏目，每一项都有功能介绍 */
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onChangelog: () -> Unit,
    onRules: () -> Unit,
) {
    val context = LocalContext.current
    val quality by AppStore.preferredQuality.collectAsState()
    val speed by AppStore.preferredSpeed.collectAsState()
    val danmakuOn by AppStore.danmakuEnabled.collectAsState()
    val dandanId by AppStore.dandanAppId.collectAsState()
    val autoNext by AppStore.autoNext.collectAsState()
    val dataSaver by AppStore.dataSaver.collectAsState()
    val imgProxy by AppStore.imageProxy.collectAsState()
    val rules by AppStore.rules.collectAsState()
    val disabled by AppStore.disabledRules.collectAsState()

    var showQuality by remember { mutableStateOf(false) }
    var showSpeed by remember { mutableStateOf(false) }
    var showDanmaku by remember { mutableStateOf(false) }
    var showNetwork by remember { mutableStateOf(false) }
    var showImageProxy by remember { mutableStateOf(false) }
    var showCache by remember { mutableStateOf(false) }
    var cacheSize by remember { mutableStateOf("") }

    fun refreshCacheSize() {
        cacheSize = formatCacheSize(cacheBytes(context.cacheDir))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OboiColors.Bg)
    ) {
        SimpleTopBar(title = "设置", onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp)
        ) {
            SectionHeader("播放")
            SettingsGroup {
                SettingsRow(
                    icon = Icons.Outlined.HighQuality,
                    title = "默认画质",
                    desc = "在线源为多画质时的默认选择，省流模式下自动限制 720P",
                    value = qualityOptions.firstOrNull { it.first == quality }?.second ?: "自动",
                    onClick = { showQuality = true },
                )
                SettingsRow(
                    icon = Icons.Outlined.Speed,
                    title = "默认倍速",
                    desc = "进入播放器时的初始播放速度",
                    value = "${speed}x",
                    onClick = { showSpeed = true },
                )
                SettingsSwitchRow(
                    icon = Icons.Outlined.PlayCircleOutline,
                    title = "自动连播",
                    desc = "一集播完自动衔接下一集",
                    checked = autoNext,
                    onToggle = { AppStore.setAutoNext(it) },
                )
            }

            SectionHeader("观看")
            SettingsGroup {
                SettingsRow(
                    icon = Icons.Outlined.Subtitles,
                    title = "弹幕设置",
                    desc = "弹弹play 开放平台凭据与弹幕开关",
                    value = when {
                        !danmakuOn -> "已关闭"
                        dandanId.isBlank() -> "未配置"
                        else -> "已配置"
                    },
                    onClick = { showDanmaku = true },
                )
            }

            SectionHeader("网络与流量")
            SettingsGroup {
                SettingsSwitchRow(
                    icon = Icons.Outlined.DataSaverOn,
                    title = "省流模式",
                    desc = "小尺寸封面、跳过首页预取、自动画质限制 720P",
                    checked = dataSaver,
                    onToggle = { AppStore.setDataSaver(it) },
                )
                SettingsRow(
                    icon = Icons.Outlined.NetworkCheck,
                    title = "网络优化",
                    desc = "对 Bangumi、规则仓库、弹幕、图片线路测速并自动选线",
                    value = "自动选线",
                    onClick = { showNetwork = true },
                )
                SettingsRow(
                    icon = Icons.Outlined.Image,
                    title = "图片代理",
                    desc = "封面加载代理，留空按测速自动选择",
                    value = if (imgProxy.isBlank()) "自动" else "自定义",
                    onClick = { showImageProxy = true },
                )
            }

            SectionHeader("数据")
            SettingsGroup {
                SettingsRow(
                    icon = Icons.Outlined.History,
                    title = "离线缓存",
                    desc = "番剧数据与封面缓存，断网也能浏览收藏与详情",
                    value = cacheSize.ifEmpty { "点按查看" },
                    onClick = {
                        refreshCacheSize()
                        showCache = true
                    },
                )
                SettingsRow(
                    icon = Icons.Outlined.DeleteOutline,
                    title = "清除搜索历史",
                    desc = "删除全部搜索关键词记录",
                    value = "",
                    onClick = { AppStore.clearSearchHistory() },
                )
                SettingsRow(
                    icon = Icons.Outlined.DeleteOutline,
                    title = "清除观看历史",
                    desc = "删除全部观看进度记录（不影响收藏）",
                    value = "",
                    onClick = { AppStore.clearHistory() },
                )
            }

            SectionHeader("规则")
            SettingsGroup {
                SettingsRow(
                    icon = Icons.Outlined.Extension,
                    title = "规则管理",
                    desc = "Kazumi 规则源启停、kazumi:// 导入与在线更新",
                    value = "${rules.size - disabled.size}/${rules.size} 启用",
                    onClick = onRules,
                )
            }

            SectionHeader("关于")
            SettingsGroup {
                SettingsRow(
                    icon = Icons.Outlined.Article,
                    title = "更新日志",
                    desc = "查看每个版本的更新内容",
                    value = Changelog.APP_VERSION,
                    onClick = onChangelog,
                )
            }
        }
    }

    if (showQuality) {
        OptionDialog(
            title = "默认画质",
            options = qualityOptions.map { it.second },
            selectedIndex = qualityOptions.indexOfFirst { it.first == quality }.coerceAtLeast(0),
            onSelect = { index ->
                AppStore.setPreferredQuality(qualityOptions[index].first)
                showQuality = false
            },
            onDismiss = { showQuality = false },
        )
    }

    if (showSpeed) {
        OptionDialog(
            title = "默认倍速",
            options = speedOptions.map { "${it}x" },
            selectedIndex = speedOptions.indexOf(speed).coerceAtLeast(0),
            onSelect = { index ->
                AppStore.setPreferredSpeed(speedOptions[index])
                showSpeed = false
            },
            onDismiss = { showSpeed = false },
        )
    }

    if (showDanmaku) {
        DanmakuSettingsDialog(onDismiss = { showDanmaku = false })
    }

    if (showNetwork) {
        NetworkDialog(onDismiss = { showNetwork = false })
    }

    if (showImageProxy) {
        ImageProxyDialog(
            initial = imgProxy,
            onSave = { AppStore.setImageProxy(it) },
            onDismiss = { showImageProxy = false },
        )
    }

    if (showCache) {
        CacheDialog(
            size = cacheSize,
            onClear = {
                clearCaches(context)
                refreshCacheSize()
            },
            onDismiss = { showCache = false },
        )
    }
}

// ---------- 组件 ----------

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        fontSize = 13.sp,
        color = OboiColors.TextHint,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 4.dp, top = 18.dp, bottom = 8.dp),
    )
}

@Composable
private fun SettingsGroup(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(OboiColors.SurfaceAlt),
    ) {
        content()
    }
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    title: String,
    desc: String,
    value: String,
    onClick: () -> Unit,
    badge: String = "",
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = OboiColors.OrangeDeep,
                modifier = Modifier.size(21.dp),
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = OboiColors.Text,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (badge.isNotBlank()) {
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = badge,
                            fontSize = 10.sp,
                            color = OboiColors.OrangeDeep,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(OboiColors.OrangeSoft)
                                .padding(horizontal = 5.dp, vertical = 2.dp),
                        )
                    }
                }
                Text(
                    text = desc,
                    fontSize = 11.5.sp,
                    color = OboiColors.TextHint,
                    lineHeight = 16.sp,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            if (value.isNotBlank()) {
                Spacer(Modifier.width(6.dp))
                Text(
                    text = value,
                    fontSize = 12.sp,
                    color = OboiColors.TextSub,
                )
            }
        }
        SettingsGroupDivider()
    }
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    desc: String,
    checked: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onToggle(!checked) }
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = OboiColors.OrangeDeep,
                modifier = Modifier.size(21.dp),
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = OboiColors.Text,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = desc,
                    fontSize = 11.5.sp,
                    color = OboiColors.TextHint,
                    lineHeight = 16.sp,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = { onToggle(it) },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = OboiColors.Orange,
                    uncheckedThumbColor = Color.White,
                    uncheckedTrackColor = OboiColors.Line,
                    uncheckedBorderColor = OboiColors.Line,
                ),
            )
        }
        SettingsGroupDivider()
    }
}

@Composable
private fun SettingsGroupDivider() {
    Box(
        modifier = Modifier
            .padding(start = 47.dp)
            .fillMaxWidth()
            .height(0.5.dp)
            .background(OboiColors.Line),
    )
}

@Composable
private fun CacheDialog(
    size: String,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = OboiColors.Bg,
        shape = RoundedCornerShape(16.dp),
        title = {
            Text("离线缓存", style = MaterialTheme.typography.titleMedium, color = OboiColors.Text)
        },
        text = {
            Text(
                text = "当前缓存占用 $size。\\n缓存包含番剧数据（首页/时间表/详情，支持离线浏览）与已加载的封面图片，清除后需重新联网加载。",
                fontSize = 13.sp,
                color = OboiColors.TextSub,
                lineHeight = 19.sp,
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("关闭", color = OboiColors.TextSub)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onClear()
                onDismiss()
            }) {
                Text("清除缓存", color = OboiColors.OrangeDeep)
            }
        },
    )
}

@Composable
private fun ImageProxyDialog(
    initial: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var input by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = OboiColors.Bg,
        shape = RoundedCornerShape(16.dp),
        title = {
            Text("自定义图片代理", style = MaterialTheme.typography.titleMedium, color = OboiColors.Text)
        },
        text = {
            Column {
                Text(
                    text = "用于番剧封面加载（Bangumi 图床）。留空时应用会按测速自动选择直连 / 反代 / 镜像。\\n可填形如 https://your-proxy/?url={url} 的地址，{url} 会被替换为编码后的完整图片地址。",
                    fontSize = 12.sp,
                    color = OboiColors.TextHint,
                    lineHeight = 17.sp,
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = MaterialTheme.typography.bodyMedium,
                    placeholder = { Text("https://…/?url={url}", fontSize = 13.sp, color = OboiColors.TextHint) },
                )
            }
        },
        dismissButton = {
            TextButton(onClick = {
                onSave("")
                onDismiss()
            }) {
                Text("恢复自动", color = OboiColors.TextSub)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(input)
                onDismiss()
            }) {
                Text("保存", color = OboiColors.OrangeDeep)
            }
        },
    )
}

// ---------- 通用选项弹窗 ----------

@Composable
fun OptionDialog(
    title: String,
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = OboiColors.Bg,
        shape = RoundedCornerShape(16.dp),
        title = {
            Text(title, style = MaterialTheme.typography.titleMedium, color = OboiColors.Text)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                options.forEachIndexed { index, option ->
                    val selected = index == selectedIndex
                    Text(
                        text = option,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (selected) OboiColors.OrangeDeep else OboiColors.Text,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (selected) OboiColors.OrangeSoft else Color.Transparent)
                            .clickable { onSelect(index) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("取消", color = OboiColors.TextSub)
            }
        },
    )
}

// ---------- 缓存工具 ----------

private fun cacheBytes(dir: File): Long {
    return try {
        if (dir.isDirectory) {
            dir.listFiles()?.sumOf { cacheBytes(it) } ?: 0L
        } else {
            dir.length()
        }
    } catch (_: Exception) {
        0L
    }
}

private fun formatCacheSize(bytes: Long): String {
    return when {
        bytes >= 1024 * 1024 -> String.format("%.1f MB", bytes / 1024f / 1024f)
        bytes >= 1024 -> "${bytes / 1024} KB"
        else -> "$bytes B"
    }
}

private fun clearCaches(context: android.content.Context) {
    try {
        listOf("bangumi_cache", "image_cache").forEach { name ->
            val dir = File(context.cacheDir, name)
            dir.listFiles()?.forEach { it.deleteRecursively() }
        }
    } catch (_: Exception) {
    }
}
