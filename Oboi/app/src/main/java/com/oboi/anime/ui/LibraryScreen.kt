package com.oboi.anime.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oboi.anime.data.AnimeItem
import com.oboi.anime.data.AppStore
import com.oboi.anime.data.HistoryEntry
import com.oboi.anime.data.PlaybackData
import com.oboi.anime.data.parseRoads
import com.oboi.anime.ui.components.AnimeRowCard
import com.oboi.anime.ui.components.Cover
import com.oboi.anime.ui.components.EmptyBlock
import com.oboi.anime.ui.components.SectionTitle
import com.oboi.anime.ui.theme.OboiColors
import com.oboi.anime.util.MediaUtil
import androidx.compose.ui.platform.LocalContext

@Composable
fun LibraryScreen(onDetail: (AnimeItem) -> Unit) {
    val favorites by AppStore.favorites.collectAsState()
    val history by AppStore.history.collectAsState()
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        Text(
            text = "追番",
            style = MaterialTheme.typography.titleLarge,
            color = OboiColors.Text,
            modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 8.dp),
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        ) {
            item {
                SectionTitle(title = "我的追番", actionLabel = if (favorites.isNotEmpty()) "${favorites.size} 部" else null, onAction = null)
            }
            if (favorites.isEmpty()) {
                item { EmptyBlock("还没有追番，去首页看看吧") }
            } else {
                items(favorites, key = { it.id }) { item ->
                    AnimeRowCard(
                        item = item,
                        onClick = { onDetail(item) },
                        trailing = {
                            IconButton(
                                onClick = { AppStore.toggleFavorite(item) },
                                modifier = Modifier.size(36.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Bookmark,
                                    contentDescription = "取消追番",
                                    tint = OboiColors.Orange,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        },
                    )
                }
            }

            item {
                Spacer(Modifier.height(18.dp))
                SectionTitle(
                    title = "观看历史",
                    actionLabel = if (history.isNotEmpty()) "清空" else null,
                    onAction = if (history.isNotEmpty()) ({ AppStore.clearHistory() }) else null,
                )
                Spacer(Modifier.height(4.dp))
            }
            if (history.isEmpty()) {
                item { EmptyBlock("暂无观看记录") }
            } else {
                items(history, key = { it.subjectId.toString() + it.ruleName }) { entry ->
                    HistoryRow(
                        entry = entry,
                        onOpen = {
                            val roads = parseRoads(entry.roadsJson)
                            if (roads.isNotEmpty()) {
                                launchPlayer(
                                    context,
                                    PlaybackData(
                                        subjectId = entry.subjectId,
                                        title = entry.title,
                                        cover = entry.cover,
                                        keyword = entry.keyword,
                                        ruleName = entry.ruleName,
                                        referer = entry.referer,
                                        userAgent = entry.userAgent,
                                        roads = roads,
                                        roadIndex = entry.roadIndex.coerceIn(0, roads.size - 1),
                                        episodeIndex = entry.episodeIndex,
                                        startPositionMs = entry.positionMs,
                                    ),
                                )
                            }
                        },
                        onRemove = { AppStore.removeHistory(entry) },
                    )
                }
            }
        }
    }
}

@Composable
private fun HistoryRow(
    entry: HistoryEntry,
    onOpen: () -> Unit,
    onRemove: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Cover(
            url = entry.cover,
            modifier = Modifier
                .width(62.dp)
                .aspectRatio(2f / 3f),
            radius = 8,
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = entry.title,
                style = MaterialTheme.typography.titleSmall,
                color = OboiColors.Text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${entry.ruleName} · ${entry.episodeName}",
                style = MaterialTheme.typography.bodySmall,
                color = OboiColors.TextSub,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            LinearProgressIndicator(
                progress = { entry.progress },
                color = OboiColors.Orange,
                trackColor = OboiColors.Line,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp)),
            )
            Text(
                text = "看到 ${MediaUtil.formatTime(entry.positionMs)} / ${MediaUtil.formatTime(entry.durationMs)}",
                fontSize = 11.sp,
                color = OboiColors.TextHint,
            )
        }
        IconButton(onClick = onRemove, modifier = Modifier.size(34.dp)) {
            Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = "删除记录",
                tint = OboiColors.TextHint,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
