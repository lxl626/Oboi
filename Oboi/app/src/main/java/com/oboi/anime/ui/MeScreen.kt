package com.oboi.anime.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oboi.anime.R
import com.oboi.anime.data.AppStore
import com.oboi.anime.ui.components.DividerLine
import com.oboi.anime.ui.theme.OboiColors

private val qualityOptions = listOf(
    "auto" to "自动（最高 4K）",
    "4k" to "4K",
    "1080p" to "1080P",
    "720p" to "720P",
    "480p" to "480P",
)

private val speedOptions = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)

@Composable
fun MeScreen(onRules: () -> Unit) {
    val quality by AppStore.preferredQuality.collectAsState()
    val speed by AppStore.preferredSpeed.collectAsState()
    val rules by AppStore.rules.collectAsState()
    var showQuality by remember { mutableStateOf(false) }
    var showSpeed by remember { mutableStateOf(false) }
    var showDanmaku by remember { mutableStateOf(false) }
    var showNetwork by remember { mutableStateOf(false) }
    var showImageProxy by remember { mutableStateOf(false) }
    val danmakuOn by AppStore.danmakuEnabled.collectAsState()
    val dandanId by AppStore.dandanAppId.collectAsState()
    val autoNext by AppStore.autoNext.collectAsState()
    val imgProxy by AppStore.imageProxy.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp)
    ) {
        Text(
            text = "我的",
            style = MaterialTheme.typography.titleLarge,
            color = OboiColors.Text,
            modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 10.dp),
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                painter = painterResource(R.drawable.ic_oboi_avatar),
                contentDescription = "Oboi",
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(14.dp)),
            )
            Spacer(Modifier.width(14.dp))
            Column {
                Text(
                    text = "Oboi",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = OboiColors.Text,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "版本 1.0.0",
                    fontSize = 12.sp,
                    color = OboiColors.TextHint,
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        DividerLine(Modifier.padding(horizontal = 16.dp))

        SettingRow(
            icon = Icons.Outlined.Extension,
            title = "规则管理",
            value = "${rules.size} 条",
            onClick = onRules,
        )
        SettingRow(
            icon = Icons.Outlined.HighQuality,
            title = "默认画质",
            value = qualityOptions.firstOrNull { it.first == quality }?.second ?: "自动（最高 4K）",
            onClick = { showQuality = true },
        )
        SettingRow(
            icon = Icons.Outlined.Speed,
            title = "默认倍速",
            value = "${speed}x",
            onClick = { showSpeed = true },
        )
        SettingRow(
            icon = Icons.Outlined.Subtitles,
            title = "弹幕设置",
            value = when {
                !danmakuOn -> "已关闭"
                dandanId.isBlank() -> "未配置"
                else -> "已配置"
            },
            onClick = { showDanmaku = true },
        )
        SettingRow(
            icon = Icons.Outlined.NetworkCheck,
            title = "网络优化",
            value = "自动选线",
            onClick = { showNetwork = true },
        )
        SettingRow(
            icon = Icons.Outlined.Image,
            title = "图片代理",
            value = if (imgProxy.isBlank()) "自动" else "自定义",
            onClick = { showImageProxy = true },
        )
        SettingSwitchRow(
            icon = Icons.Outlined.PlayCircleOutline,
            title = "自动连播",
            checked = autoNext,
            onToggle = { AppStore.setAutoNext(it) },
        )
        SettingRow(
            icon = Icons.Outlined.History,
            title = "清除搜索历史",
            value = "",
            onClick = { AppStore.clearSearchHistory() },
        )
        SettingRow(
            icon = Icons.Outlined.DeleteOutline,
            title = "清除观看历史",
            value = "",
            onClick = { AppStore.clearHistory() },
        )

        Spacer(Modifier.height(18.dp))
        Text(
            text = "番剧信息来自 Bangumi，播放源由社区规则解析（规则仓库 KazumiRules）。\n请勿轻信视频源中的任何广告，支持正版。",
            fontSize = 12.sp,
            color = OboiColors.TextHint,
            lineHeight = 18.sp,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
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
}

@Composable
private fun SettingSwitchRow(
    icon: ImageVector,
    title: String,
    checked: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onToggle(!checked) }
                .padding(horizontal = 16.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = OboiColors.TextSub,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(13.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = OboiColors.Text,
                modifier = Modifier.weight(1f),
            )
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
        DividerLine(Modifier.padding(start = 49.dp, end = 16.dp))
    }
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
                    text = "用于番剧封面加载（Bangumi 图床）。留空时应用会按测速自动选择直连 / 反代 / 镜像。\n可填形如 https://your-proxy/?url={url} 的地址，{url} 会被替换为编码后的完整图片地址。",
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

@Composable
private fun SettingRow(
    icon: ImageVector,
    title: String,
    value: String,
    onClick: () -> Unit,
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = OboiColors.TextSub,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(13.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = OboiColors.Text,
                modifier = Modifier.weight(1f),
            )
            if (value.isNotBlank()) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyMedium,
                    color = OboiColors.TextHint,
                )
                Spacer(Modifier.width(2.dp))
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = OboiColors.TextHint,
                modifier = Modifier.size(20.dp),
            )
        }
        DividerLine(Modifier.padding(start = 49.dp, end = 16.dp))
    }
}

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
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = OboiColors.Text,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                options.forEachIndexed { index, option ->
                    val selected = index == selectedIndex
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (selected) OboiColors.OrangeSoft else Color.Transparent)
                            .border(
                                width = if (selected) 1.dp else 0.dp,
                                color = if (selected) OboiColors.OrangeLine else Color.Transparent,
                                shape = RoundedCornerShape(9.dp),
                            )
                            .clickable { onSelect(index) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = option,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (selected) OboiColors.OrangeDeep else OboiColors.Text,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            modifier = Modifier.weight(1f),
                        )
                        if (selected) {
                            Box(
                                Modifier
                                    .size(6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(OboiColors.Orange)
                            )
                        }
                    }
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
