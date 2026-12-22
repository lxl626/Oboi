package com.oboi.anime.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.content.Intent
import com.oboi.anime.data.AnimeItem
import com.oboi.anime.data.AppStore
import com.oboi.anime.data.BangumiApi
import com.oboi.anime.data.EpisodeInfo
import com.oboi.anime.ui.components.Cover
import com.oboi.anime.ui.components.EmptyBlock
import com.oboi.anime.ui.components.ErrorBlock
import com.oboi.anime.ui.components.LoadingBlock
import com.oboi.anime.ui.components.SectionTitle
import com.oboi.anime.ui.components.SimpleTopBar
import com.oboi.anime.ui.components.TagChip
import com.oboi.anime.ui.theme.OboiColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun DetailScreen(
    subjectId: Int,
    onBack: () -> Unit,
) {
    var item by remember { mutableStateOf(AppStore.cachedAnime(subjectId)) }
    var episodes by remember { mutableStateOf<List<EpisodeInfo>>(emptyList()) }
    var loading by remember { mutableStateOf(item == null) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    var summaryExpanded by remember { mutableStateOf(false) }

    val favorites by AppStore.favorites.collectAsState()
    val allRules by AppStore.rules.collectAsState()
    val disabled by AppStore.disabledRules.collectAsState()
    val stats by AppStore.ruleStats.collectAsState()
    val enabledRules = remember(allRules, disabled, stats) {
        allRules.filter { !disabled.contains(it.name) }
            .sortedWith(
                compareByDescending<com.oboi.anime.data.RuleConfig> { stats[it.name]?.lastSuccessAt ?: 0L }
                    .thenByDescending { stats[it.name]?.success ?: 0 }
                    .thenBy { it.name.lowercase() },
            )
    }

    LaunchedEffect(subjectId, reload) {
        loading = item == null
        error = null
        try {
            val detail = withContext(Dispatchers.IO) { BangumiApi.subjectDetail(subjectId) }
            if (detail != null) {
                val merged = mergeDetail(item, detail)
                item = merged
                AppStore.cacheAnime(merged)
            } else if (item == null) {
                error = "无法获取番剧详情"
            }
        } catch (e: Exception) {
            if (item == null) error = "网络异常，请检查网络后重试"
        }
        loading = false
    }

    LaunchedEffect(subjectId) {
        try {
            episodes = withContext(Dispatchers.IO) { BangumiApi.episodes(subjectId) }
        } catch (_: Exception) {
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OboiColors.Bg)
    ) {
        val shareContext = LocalContext.current
        SimpleTopBar(
            title = "",
            onBack = onBack,
            actions = {
                IconButton(
                    onClick = {
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(
                                Intent.EXTRA_TEXT,
                                "《${item?.title ?: ""}》 https://bgm.tv/subject/$subjectId — 来自 Oboi",
                            )
                        }
                        shareContext.startActivity(Intent.createChooser(send, "分享番剧"))
                    },
                    modifier = Modifier.size(40.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Share,
                        contentDescription = "分享",
                        tint = OboiColors.Text,
                        modifier = Modifier.size(20.dp),
                    )
                }
            },
        )
        val anime = item
        when {
            loading -> LoadingBlock("正在加载详情…")
            anime == null -> ErrorBlock(error ?: "加载失败") { reload++ }
            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 30.dp),
                ) {
                    item {
                        DetailHeader(
                            anime = anime,
                            isFavorite = favorites.any { it.id == anime.id },
                            onToggleFavorite = { AppStore.toggleFavorite(anime) },
                        )
                    }
                    if (anime.summary.isNotBlank()) {
                        item {
                            Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                                SectionTitle(title = "简介")
                                Spacer(Modifier.height(6.dp))
                                val full = anime.summary.trim()
                                val collapsed = full.length > 220 && !summaryExpanded
                                Text(
                                    text = if (collapsed) full.take(220) + "…" else full,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = OboiColors.TextSub,
                                    lineHeight = 21.sp,
                                )
                                if (full.length > 220) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = if (summaryExpanded) "收起" else "展开全部",
                                        fontSize = 12.sp,
                                        color = OboiColors.Orange,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .clickable { summaryExpanded = !summaryExpanded }
                                            .padding(vertical = 4.dp),
                                    )
                                }
                            }
                        }
                    }
                    if (episodes.isNotEmpty()) {
                        item {
                            Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                                SectionTitle(title = "剧集", actionLabel = "${episodes.size} 话", onAction = null)
                                Spacer(Modifier.height(8.dp))
                                BangumiEpisodeChips(episodes)
                            }
                        }
                    }
                    item {
                        Spacer(Modifier.height(6.dp))
                        SectionTitle(
                            title = "在线观看",
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                        )
                        Text(
                            text = "按番剧名称自动搜索以下来源，点剧集即可播放",
                            fontSize = 12.sp,
                            color = OboiColors.TextHint,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
                        )
                        Spacer(Modifier.height(4.dp))
                    }
                    if (enabledRules.isEmpty()) {
                        item {
                            EmptyBlock("还没有启用规则\n请到「我的 - 规则管理」添加")
                        }
                    } else {
                        items(enabledRules, key = { it.name }) { rule ->
                            RuleSourceCard(
                                rule = rule,
                                keyword = anime.title,
                                subjectId = anime.id,
                                subjectTitle = anime.title,
                                subjectCover = anime.coverUrl,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun mergeDetail(cached: AnimeItem?, detail: AnimeItem): AnimeItem {
    if (cached == null) return detail
    return detail.copy(
        cover = detail.cover.ifBlank { cached.cover },
        coverLarge = detail.coverLarge.ifBlank { cached.coverLarge },
        nameCn = detail.nameCn.ifBlank { cached.nameCn },
        summary = detail.summary.ifBlank { cached.summary },
        tags = detail.tags.ifEmpty { cached.tags },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DetailHeader(
    anime: AnimeItem,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
) {
    Column(Modifier.padding(horizontal = 16.dp)) {
        Row {
            Cover(
                url = anime.coverUrl,
                modifier = Modifier
                    .width(108.dp)
                    .aspectRatio(2f / 3f),
                radius = 12,
            )
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = anime.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = OboiColors.Text,
                    lineHeight = 24.sp,
                )
                if (anime.name.isNotBlank() && anime.name != anime.nameCn) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = anime.name,
                        style = MaterialTheme.typography.bodySmall,
                        color = OboiColors.TextSub,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (anime.score > 0) {
                        Text(
                            text = String.format("%.1f", anime.score),
                            color = OboiColors.Rating,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.width(3.dp))
                        Text("分", fontSize = 11.sp, color = OboiColors.TextHint)
                        if (anime.rank > 0) {
                            Spacer(Modifier.width(8.dp))
                            Text("Rank #${anime.rank}", fontSize = 11.sp, color = OboiColors.TextHint)
                        }
                    } else {
                        Text("暂无评分", fontSize = 12.sp, color = OboiColors.TextHint)
                    }
                }
                Spacer(Modifier.height(6.dp))
                val meta = listOfNotNull(
                    anime.date.takeIf { it.isNotBlank() },
                    anime.platform.takeIf { it.isNotBlank() },
                    if (anime.eps > 0) "${anime.eps}话" else null,
                ).joinToString(" · ")
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        fontSize = 12.sp,
                        color = OboiColors.TextSub,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        if (anime.tags.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                anime.tags.take(8).forEach { tag -> TagChip(tag) }
            }
        }

        Spacer(Modifier.height(12.dp))
        val shape = RoundedCornerShape(10.dp)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp)
                .clip(shape)
                .background(if (isFavorite) OboiColors.Bg else OboiColors.Orange)
                .border(1.dp, if (isFavorite) OboiColors.OrangeLine else OboiColors.Orange, shape)
                .clickable(onClick = onToggleFavorite),
            contentAlignment = Alignment.Center,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (isFavorite) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                    contentDescription = null,
                    tint = if (isFavorite) OboiColors.Orange else Color.White,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (isFavorite) "已追番" else "追番",
                    color = if (isFavorite) OboiColors.OrangeDeep else Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BangumiEpisodeChips(episodes: List<EpisodeInfo>) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        episodes.forEach { episode ->
            Text(
                text = episode.title,
                fontSize = 12.sp,
                color = OboiColors.TextSub,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .widthIn(max = 108.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(OboiColors.SurfaceAlt)
                    .padding(horizontal = 9.dp, vertical = 5.dp),
            )
        }
    }
}
