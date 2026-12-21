package com.oboi.anime.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.oboi.anime.data.NetworkOptimizer
import com.oboi.anime.ui.components.DividerLine
import com.oboi.anime.ui.theme.OboiColors
import kotlinx.coroutines.launch

private val probeOrder = listOf(
    "bgm_api_official",
    "bgm_api_proxy",
    "bgm_next",
    "kazumi_mirror",
    "rule_repo",
    "dandan",
    "img_proxy",
    "img_direct",
    "img_wsrv",
)

@Composable
fun NetworkDialog(onDismiss: () -> Unit) {
    val probes by NetworkOptimizer.probes.collectAsState()
    val scope = rememberCoroutineScope()
    var running by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = OboiColors.Bg,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(16.dp)) {
                Text(
                    text = "网络优化",
                    style = MaterialTheme.typography.titleMedium,
                    color = OboiColors.Text,
                )
                Spacer(Modifier.height(5.dp))
                Text(
                    text = "启动时自动对各线路测速，并按延迟自动排序候选线路（Bangumi API、规则仓库、弹幕、图片图床）。",
                    fontSize = 12.sp,
                    color = OboiColors.TextHint,
                    lineHeight = 17.sp,
                )
                Spacer(Modifier.height(10.dp))
                LazyColumn(modifier = Modifier.heightIn(max = 300.dp)) {
                    items(probeOrder) { key ->
                        val probe = probes[key]
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = probe?.label ?: key,
                                style = MaterialTheme.typography.titleSmall,
                                color = OboiColors.Text,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = when {
                                    running -> "检测中…"
                                    probe == null -> "未检测"
                                    !probe.ok -> "不可达"
                                    else -> "${probe.latencyMs} ms"
                                },
                                fontSize = 12.sp,
                                color = if (probe?.ok == true) OboiColors.OrangeDeep else OboiColors.TextHint,
                            )
                        }
                        DividerLine()
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (running) {
                        CircularProgressIndicator(
                            color = OboiColors.Orange,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.size(8.dp))
                    }
                    Text(
                        text = "重新检测",
                        fontSize = 13.sp,
                        color = OboiColors.OrangeDeep,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(enabled = !running) {
                                running = true
                                scope.launch {
                                    runCatching { NetworkOptimizer.refresh() }
                                    running = false
                                }
                            }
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
