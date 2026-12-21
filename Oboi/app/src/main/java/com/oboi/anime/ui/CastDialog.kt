package com.oboi.anime.ui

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.oboi.anime.data.RuleConfig
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.oboi.anime.data.AppStore
import com.oboi.anime.ui.theme.OboiColors
import com.oboi.anime.util.DlnaCaster
import com.oboi.anime.util.DlnaDevice
import kotlinx.coroutines.launch

@Composable
fun CastDialog(
    castUrl: String?,
    title: String,
    onDismiss: () -> Unit,
    onCastStart: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var devices by remember { mutableStateOf<List<DlnaDevice>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var castingDevice by remember { mutableStateOf<DlnaDevice?>(null) }
    var searchKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(searchKey) {
        searching = true
        status = null
        devices = emptyList()
        val found = runCatching { DlnaCaster.discover(context) }.getOrDefault(emptyList())
        devices = found
        searching = false
        if (found.isEmpty()) status = "未发现可投屏设备，请确认手机与电视在同一局域网"
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = OboiColors.Bg,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(16.dp)) {
                Text(
                    text = "投屏到电视",
                    style = MaterialTheme.typography.titleMedium,
                    color = OboiColors.Text,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = title,
                    fontSize = 12.sp,
                    color = OboiColors.TextHint,
                    maxLines = 1,
                )
                Spacer(Modifier.height(10.dp))
                when {
                    castUrl == null -> {
                        Text(
                            text = "当前播放源不支持投屏（本地播放列表或尚未解析出地址）",
                            fontSize = 13.sp,
                            color = OboiColors.Error,
                        )
                    }
                    searching -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(
                                color = OboiColors.Orange,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("正在搜索局域网内的 DLNA 设备…", fontSize = 13.sp, color = OboiColors.TextSub)
                        }
                    }
                    devices.isNotEmpty() -> {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 220.dp),
                        ) {
                            items(devices, key = { it.location + it.udn }) { device ->
                                val isCurrent = castingDevice?.location == device.location
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(9.dp))
                                        .clickable(enabled = castUrl != null) {
                                            status = "正在连接 ${device.name}…"
                                            scope.launch {
                                                val result = DlnaCaster.cast(device, castUrl, title)
                                                if (result.isSuccess) {
                                                    castingDevice = device
                                                    status = "已投屏到 ${device.name}"
                                                    onCastStart()
                                                } else {
                                                    status = "投屏失败：${result.exceptionOrNull()?.message ?: "设备无响应"}"
                                                }
                                            }
                                        }
                                        .padding(vertical = 9.dp, horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Cast,
                                        contentDescription = null,
                                        tint = if (isCurrent) OboiColors.Orange else OboiColors.TextSub,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            text = device.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = if (isCurrent) OboiColors.OrangeDeep else OboiColors.Text,
                                            maxLines = 1,
                                        )
                                        if (device.model.isNotBlank()) {
                                            Text(
                                                text = device.model,
                                                fontSize = 11.sp,
                                                color = OboiColors.TextHint,
                                                maxLines = 1,
                                            )
                                        }
                                    }
                                    if (isCurrent) {
                                        Text("播放中", fontSize = 11.sp, color = OboiColors.Orange)
                                    }
                                }
                            }
                        }
                    }
                }

                if (!status.isNullOrBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = status.orEmpty(),
                        fontSize = 12.sp,
                        color = OboiColors.OrangeDeep,
                    )
                }

                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val current = castingDevice
                    if (current != null) {
                        Text(
                            text = "停止投屏",
                            fontSize = 13.sp,
                            color = OboiColors.OrangeDeep,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    scope.launch {
                                        DlnaCaster.stop(current)
                                        castingDevice = null
                                        status = "已停止投屏"
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                        )
                    }
                    Text(
                        text = "重新搜索",
                        fontSize = 13.sp,
                        color = OboiColors.TextSub,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { searchKey++ }
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                    )
                    Text(
                        text = "关闭",
                        fontSize = 13.sp,
                        color = OboiColors.TextSub,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onDismiss)
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun DanmakuSettingsDialog(
    onDismiss: () -> Unit,
) {
    val enabled by AppStore.danmakuEnabled.collectAsState()
    var appId by remember { mutableStateOf(AppStore.dandanAppId.value) }
    var secret by remember { mutableStateOf(AppStore.dandanSecret.value) }
    var localEnabled by remember { mutableStateOf(AppStore.danmakuEnabled.value) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = OboiColors.Bg,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(16.dp)) {
                Text(
                    text = "弹幕设置",
                    style = MaterialTheme.typography.titleMedium,
                    color = OboiColors.Text,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "弹幕来自弹弹play开放平台（dandanplay.net）。请先在弹弹play开放平台申请 AppId 与 AppSecret 并填入，未填写则不会加载弹幕。",
                    fontSize = 12.sp,
                    color = OboiColors.TextHint,
                    lineHeight = 17.sp,
                )
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "启用弹幕",
                        style = MaterialTheme.typography.bodyLarge,
                        color = OboiColors.Text,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(
                        checked = localEnabled,
                        onCheckedChange = { localEnabled = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = androidx.compose.ui.graphics.Color.White,
                            checkedTrackColor = OboiColors.Orange,
                            uncheckedThumbColor = androidx.compose.ui.graphics.Color.White,
                            uncheckedTrackColor = OboiColors.Line,
                            uncheckedBorderColor = OboiColors.Line,
                        ),
                    )
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = appId,
                    onValueChange = { appId = it },
                    label = { Text("AppId", fontSize = 12.sp) },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = secret,
                    onValueChange = { secret = it },
                    label = { Text("AppSecret", fontSize = 12.sp) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    textStyle = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    Text(
                        text = "取消",
                        fontSize = 13.sp,
                        color = OboiColors.TextSub,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onDismiss)
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "保存",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = OboiColors.OrangeDeep,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                AppStore.setDanmakuEnabled(localEnabled)
                                AppStore.setDandanCredentials(appId, secret)
                                onDismiss()
                            }
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                    )
                }
            }
        }
    }
}
