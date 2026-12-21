package com.oboi.anime.ui

import android.net.Uri
import android.util.Base64
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oboi.anime.data.AppStore
import com.oboi.anime.data.RuleConfig
import com.oboi.anime.data.RuleRepository
import com.oboi.anime.ui.components.DividerLine
import com.oboi.anime.ui.components.SimpleTopBar
import com.oboi.anime.ui.theme.OboiColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener

@Composable
fun RulesScreen(onBack: () -> Unit) {
    val rules by AppStore.rules.collectAsState()
    val disabled by AppStore.disabledRules.collectAsState()
    val repoUrl by AppStore.repoUrl.collectAsState()
    val scope = rememberCoroutineScope()
    var updating by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var showImport by remember { mutableStateOf(false) }
    var showRepo by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OboiColors.Bg)
            .statusBarsPadding()
    ) {
        SimpleTopBar(
            title = "规则管理",
            onBack = onBack,
            actions = {
                if (updating) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            color = OboiColors.Orange,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("更新中", fontSize = 12.sp, color = OboiColors.TextSub)
                    }
                } else {
                    Text(
                        text = "检查更新",
                        fontSize = 13.sp,
                        color = OboiColors.OrangeDeep,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                updating = true
                                message = null
                                scope.launch {
                                    val result = AppStore.refreshRules()
                                    updating = false
                                    message = if (result.error != null) {
                                        result.error
                                    } else if (result.updated == 0) {
                                        "已是最新版本（共 ${result.total} 条规则）"
                                    } else {
                                        "已更新 ${result.updated} 条规则（仓库共 ${result.total} 条）"
                                    }
                                }
                            }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                    )
                }
            },
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
        ) {
            Spacer(Modifier.height(6.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(OboiColors.SurfaceAlt)
                    .padding(12.dp),
            ) {
                Text(
                    text = "规则仓库",
                    fontSize = 12.sp,
                    color = OboiColors.TextHint,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = repoUrl.ifBlank { RuleRepository.DEFAULT_REPO },
                    fontSize = 12.sp,
                    color = OboiColors.TextSub,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SmallActionButton(
                        text = "修改仓库",
                        filled = false,
                        onClick = { showRepo = true },
                    )
                    SmallActionButton(
                        text = "导入规则",
                        filled = false,
                        onClick = { showImport = true },
                    )
                }
                if (message != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = message.orEmpty(),
                        fontSize = 12.sp,
                        color = OboiColors.OrangeDeep,
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            Text(
                text = "已安装规则（${rules.size}）",
                style = MaterialTheme.typography.titleSmall,
                color = OboiColors.Text,
            )
            Spacer(Modifier.height(4.dp))
            if (rules.isEmpty()) {
                Text(
                    text = "暂无规则，点击右上角「检查更新」从仓库获取",
                    fontSize = 13.sp,
                    color = OboiColors.TextHint,
                    modifier = Modifier.padding(vertical = 20.dp),
                )
            } else {
                rules.forEach { rule ->
                    RuleRow(
                        rule = rule,
                        enabled = !disabled.contains(rule.name),
                        onToggle = { AppStore.toggleRule(rule.name) },
                        onDelete = { AppStore.deleteRule(rule.name) },
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showImport) {
        ImportDialog(
            onDismiss = { showImport = false },
            onResult = { msg ->
                message = msg
                showImport = false
            },
        )
    }

    if (showRepo) {
        var input by remember { mutableStateOf(repoUrl) }
        AlertDialog(
            onDismissRequest = { showRepo = false },
            containerColor = OboiColors.Bg,
            shape = RoundedCornerShape(16.dp),
            title = { Text("规则仓库地址", style = MaterialTheme.typography.titleMedium, color = OboiColors.Text) },
            text = {
                Column {
                    Text(
                        text = "留空使用默认仓库（KazumiRules 国内镜像）",
                        fontSize = 12.sp,
                        color = OboiColors.TextHint,
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        textStyle = MaterialTheme.typography.bodyMedium,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showRepo = false }) {
                    Text("取消", color = OboiColors.TextSub)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    AppStore.setRepoUrl(RuleRepository.normalizeRepo(input))
                    message = "已切换规则仓库"
                    showRepo = false
                }) {
                    Text("保存", color = OboiColors.OrangeDeep)
                }
            },
        )
    }
}

@Composable
private fun SmallActionButton(text: String, filled: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(if (filled) OboiColors.Orange else OboiColors.Bg)
            .border(1.dp, if (filled) OboiColors.Orange else OboiColors.Line, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
    ) {
        Text(
            text = text,
            fontSize = 12.sp,
            color = if (filled) Color.White else OboiColors.OrangeDeep,
        )
    }
}

@Composable
private fun RuleRow(
    rule: RuleConfig,
    enabled: Boolean,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = rule.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = OboiColors.Text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "v${rule.version.ifBlank { "-" }}",
                        fontSize = 11.sp,
                        color = OboiColors.TextHint,
                    )
                    if (rule.searchMode == "api" || rule.chapterMode == "api") {
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "API",
                            fontSize = 10.sp,
                            color = OboiColors.OrangeDeep,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(OboiColors.OrangeSoft)
                                .padding(horizontal = 4.dp, vertical = 1.dp),
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = rule.host,
                    fontSize = 12.sp,
                    color = OboiColors.TextHint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Switch(
                checked = enabled,
                onCheckedChange = { onToggle() },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = OboiColors.Orange,
                    uncheckedThumbColor = Color.White,
                    uncheckedTrackColor = OboiColors.Line,
                    uncheckedBorderColor = OboiColors.Line,
                ),
            )
            Spacer(Modifier.width(4.dp))
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onDelete),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = "删除规则",
                    tint = OboiColors.TextHint,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        DividerLine()
    }
}

@Composable
private fun ImportDialog(
    onDismiss: () -> Unit,
    onResult: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var input by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = OboiColors.Bg,
        shape = RoundedCornerShape(16.dp),
        title = { Text("导入规则", style = MaterialTheme.typography.titleMedium, color = OboiColors.Text) },
        text = {
            Column {
                Text(
                    text = "粘贴规则 JSON、kazumi:// 分享链接（支持多条 / 数组），或输入规则名称从仓库安装",
                    fontSize = 12.sp,
                    color = OboiColors.TextHint,
                    lineHeight = 17.sp,
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp),
                    textStyle = MaterialTheme.typography.bodySmall,
                    placeholder = { Text("JSON / kazumi:// / 规则名", fontSize = 13.sp, color = OboiColors.TextHint) },
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消", color = OboiColors.TextSub)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val text = input.trim()
                if (text.isEmpty()) {
                    onResult("内容为空")
                    return@TextButton
                }
                val jsonList = parseRuleJsonList(text)
                if (jsonList.isNotEmpty()) {
                    var ok = 0
                    jsonList.forEach { raw -> if (AppStore.saveRule(raw)) ok++ }
                    onResult(if (ok > 0) "已导入 $ok 条规则" else "规则格式无效")
                } else if (text.lowercase().startsWith("kazumi:")) {
                    val raws = parseKazumiLinks(text)
                    if (raws.isEmpty()) {
                        onResult("无法解析 kazumi:// 链接")
                    } else {
                        var ok = 0
                        raws.forEach { raw -> if (AppStore.saveRule(raw)) ok++ }
                        onResult(if (ok > 0) "已导入 $ok 条规则" else "规则格式无效")
                    }
                } else {
                    scope.launch {
                        val ok = AppStore.installRuleByName(text)
                        onResult(if (ok) "已从仓库安装规则 $text" else "未找到规则或仓库无法访问")
                    }
                }
            }) {
                Text("导入", color = OboiColors.OrangeDeep)
            }
        },
    )
}

private fun parseRuleJsonList(text: String): List<String> {
    val results = mutableListOf<String>()
    try {
        val tok = JSONTokener(text).nextValue()
        if (tok is JSONObject) {
            if (tok.has("name")) results.add(tok.toString())
        } else if (tok is JSONArray) {
            for (i in 0 until tok.length()) {
                val entry = tok.opt(i)
                if (entry is JSONObject && entry.has("name")) {
                    results.add(entry.toString())
                } else if (entry is String) {
                    results.addAll(parseKazumiLinks(entry))
                }
            }
        }
    } catch (_: Exception) {
    }
    return results
}

private fun parseKazumiLinks(text: String): List<String> {
    val results = mutableListOf<String>()
    val regex = Regex("kazumi:(?://)?", RegexOption.IGNORE_CASE)
    val matches = regex.findAll(text).toList()
    for ((i, match) in matches.withIndex()) {
        val end = matches.getOrNull(i + 1)?.range?.first ?: text.length
        val payload = text.substring(match.range.last + 1, end).trim()
        decodeKazumiPayload(payload)?.let { results.add(it) }
    }
    return results
}

private fun decodeKazumiPayload(payload: String): String? {
    return try {
        var p = Uri.decode(payload).replace(Regex("\\s"), "").replace('-', '+').replace('_', '/')
        while (p.length % 4 != 0) p += "="
        val bytes = Base64.decode(p, Base64.DEFAULT)
        String(bytes, Charsets.UTF_8)
    } catch (_: Exception) {
        null
    }
}
