package com.oboi.anime.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oboi.anime.data.AppStore
import com.oboi.anime.data.PlaybackData
import com.oboi.anime.data.Road
import com.oboi.anime.data.RuleConfig
import com.oboi.anime.data.RuleEngine
import com.oboi.anime.data.RuleSearchItem
import com.oboi.anime.ui.theme.OboiColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private enum class SourceStatus { Loading, Done, Empty, Error }

@Composable
fun RuleSourceCard(
    rule: RuleConfig,
    keyword: String,
    subjectId: Int,
    subjectTitle: String,
    subjectCover: String,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var status by remember(rule.name, keyword) { mutableStateOf(SourceStatus.Loading) }
    var items by remember(rule.name, keyword) { mutableStateOf<List<RuleSearchItem>>(emptyList()) }
    var errorMsg by remember(rule.name, keyword) { mutableStateOf<String?>(null) }
    var retryKey by remember { mutableIntStateOf(0) }
    var selectedItem by remember(rule.name, keyword) { mutableStateOf<RuleSearchItem?>(null) }
    var chapterLoading by remember { mutableStateOf(false) }
    var chapterError by remember { mutableStateOf<String?>(null) }
    var roads by remember { mutableStateOf<List<Road>>(emptyList()) }
    var roadIndex by remember { mutableIntStateOf(0) }
    var chapterRetry by remember { mutableIntStateOf(0) }
    var showAllEpisodes by remember { mutableStateOf(false) }

    LaunchedEffect(rule.name, keyword, retryKey) {
        status = SourceStatus.Loading
        errorMsg = null
        items = emptyList()
        selectedItem = null
        roads = emptyList()
        chapterError = null
        if (keyword.isBlank()) {
            status = SourceStatus.Empty
            return@LaunchedEffect
        }
        try {
            val found = withContext(Dispatchers.IO) { RuleEngine.searchCached(rule, keyword) }
            items = found
            if (found.isEmpty()) {
                status = SourceStatus.Empty
                AppStore.recordRuleResult(rule.name, false)
            } else {
                status = SourceStatus.Done
                AppStore.recordRuleResult(rule.name, true)
                if (found.size == 1) selectedItem = found[0]
            }
        } catch (e: Exception) {
            status = SourceStatus.Error
            errorMsg = e.message ?: "搜索失败"
            AppStore.recordRuleResult(rule.name, false)
        }
    }

    LaunchedEffect(selectedItem, chapterRetry) {
        val item = selectedItem ?: return@LaunchedEffect
        chapterLoading = true
        chapterError = null
        roads = emptyList()
        roadIndex = 0
        showAllEpisodes = false
        try {
            roads = withContext(Dispatchers.IO) { RuleEngine.chaptersCached(rule, item.source) }
        } catch (e: Exception) {
            chapterError = e.message ?: "剧集解析失败"
        }
        chapterLoading = false
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(OboiColors.Bg)
            .border(1.dp, OboiColors.Line, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 11.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(OboiColors.Orange)
            )
            Spacer(Modifier.width(7.dp))
            Text(
                text = rule.name,
                style = MaterialTheme.typography.titleSmall,
                color = OboiColors.Text,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            when (status) {
                SourceStatus.Loading -> Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(
                        color = OboiColors.Orange,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(12.dp),
                    )
                    Spacer(Modifier.width(5.dp))
                    Text("搜索中", fontSize = 11.sp, color = OboiColors.TextHint)
                }
                SourceStatus.Empty -> Text("无结果", fontSize = 11.sp, color = OboiColors.TextHint)
                SourceStatus.Error -> Text("搜索失败", fontSize = 11.sp, color = OboiColors.Error)
                SourceStatus.Done -> {
                    val text = when {
                        roads.isNotEmpty() -> "${roads[roadIndex].episodes.size} 集"
                        selectedItem != null -> "解析中"
                        else -> "${items.size} 个结果"
                    }
                    Text(text, fontSize = 11.sp, color = OboiColors.TextHint)
                }
            }
        }

        if (status == SourceStatus.Error) {
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = (errorMsg ?: "搜索失败").take(80),
                    fontSize = 12.sp,
                    color = OboiColors.Error,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "重试",
                    fontSize = 12.sp,
                    color = OboiColors.Orange,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { retryKey++ }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }

        if (status == SourceStatus.Done && selectedItem == null && items.size > 1) {
            Spacer(Modifier.height(4.dp))
            items.forEach { item ->
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.bodyMedium,
                    color = OboiColors.Text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { selectedItem = item }
                        .padding(horizontal = 4.dp, vertical = 8.dp),
                )
            }
        }

        if (selectedItem != null) {
            if (items.size > 1) {
                Text(
                    text = "‹ 返回搜索结果（${items.size}）",
                    fontSize = 12.sp,
                    color = OboiColors.Orange,
                    modifier = Modifier
                        .padding(top = 6.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .clickable {
                            selectedItem = null
                            roads = emptyList()
                        }
                        .padding(vertical = 3.dp),
                )
            }
            if (chapterLoading) {
                Row(
                    modifier = Modifier.padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(
                        color = OboiColors.Orange,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(13.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("解析剧集中…", fontSize = 12.sp, color = OboiColors.TextHint)
                }
            } else if (chapterError != null) {
                Row(
                    modifier = Modifier.padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "解析失败：${chapterError.orEmpty().take(60)}",
                        fontSize = 12.sp,
                        color = OboiColors.Error,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "重试",
                        fontSize = 12.sp,
                        color = OboiColors.Orange,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { chapterRetry++ }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            } else if (roads.isNotEmpty()) {
                val currentRoad = roads[roadIndex.coerceIn(0, roads.size - 1)]
                if (roads.size > 1) {
                    Row(
                        modifier = Modifier
                            .padding(top = 9.dp)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        roads.forEachIndexed { index, road ->
                            val selected = index == roadIndex
                            Text(
                                text = road.name,
                                fontSize = 12.sp,
                                color = if (selected) Color.White else OboiColors.TextSub,
                                maxLines = 1,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(if (selected) OboiColors.Orange else OboiColors.SurfaceAlt)
                                    .clickable {
                                        roadIndex = index
                                        showAllEpisodes = false
                                    }
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(9.dp))
                val episodes = currentRoad.episodes
                val collapsed = episodes.size > 60 && !showAllEpisodes
                val visible = if (collapsed) episodes.take(48) else episodes
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    visible.withIndex().chunked(4).forEach { rowItems ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            rowItems.forEach { indexed ->
                                val episode = indexed.value
                                val epIndex = indexed.index
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(34.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .border(1.dp, OboiColors.Line, RoundedCornerShape(8.dp))
                                        .clickable {
                                            launchPlayer(
                                                context,
                                                PlaybackData(
                                                    subjectId = subjectId,
                                                    title = subjectTitle,
                                                    cover = subjectCover,
                                                    keyword = keyword,
                                                    ruleName = rule.name,
                                                    referer = rule.referer.ifBlank { rule.baseURL },
                                                    userAgent = rule.userAgent,
                                                    roads = roads,
                                                    roadIndex = roadIndex,
                                                    episodeIndex = epIndex,
                                                ),
                                            )
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = episode.name,
                                        fontSize = 12.sp,
                                        color = OboiColors.Text,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(horizontal = 4.dp),
                                    )
                                }
                            }
                            repeat(4 - rowItems.size) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
                if (episodes.size > 60) {
                    Text(
                        text = if (showAllEpisodes) "收起" else "展开全部 ${episodes.size} 集",
                        fontSize = 12.sp,
                        color = OboiColors.Orange,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 9.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { showAllEpisodes = !showAllEpisodes }
                            .padding(vertical = 4.dp),
                    )
                }
            }
        }
    }
}
