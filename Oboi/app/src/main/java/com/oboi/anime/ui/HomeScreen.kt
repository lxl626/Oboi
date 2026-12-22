package com.oboi.anime.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oboi.anime.data.AnimeItem
import com.oboi.anime.data.AppStore
import com.oboi.anime.data.BangumiApi
import com.oboi.anime.ui.components.AnimeGrid
import com.oboi.anime.ui.components.AnimePosterCard
import com.oboi.anime.ui.components.ContinueWatchingCard
import com.oboi.anime.ui.components.ErrorBlock
import com.oboi.anime.ui.components.LoadingBlock
import com.oboi.anime.ui.components.SectionTitle
import com.oboi.anime.ui.theme.OboiColors
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.platform.LocalContext
import coil.imageLoader
import coil.request.ImageRequest
import com.oboi.anime.util.RemoteImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext

@Composable
fun HomeScreen(
    onSearch: () -> Unit,
    onDetail: (AnimeItem) -> Unit,
) {
    var popular by remember { mutableStateOf<List<AnimeItem>?>(null) }
    var season by remember { mutableStateOf<List<AnimeItem>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }
    var reload by remember { mutableIntStateOf(0) }
    val history by AppStore.history.collectAsState()
    val context = LocalContext.current

    LaunchedEffect(reload) {
        val (start, end) = BangumiApi.currentSeasonRange()
        var hasCache = false
        if (reload == 0) {
            val cachedPopular = BangumiApi.cachedPopular()
            val cachedSeason = BangumiApi.cachedSeason(start, end)
            if (cachedPopular != null && cachedPopular.isNotEmpty()) {
                popular = cachedPopular
                cachedPopular.forEach { AppStore.cacheAnime(it) }
                hasCache = true
            }
            if (cachedSeason != null && cachedSeason.isNotEmpty()) {
                season = cachedSeason
                cachedSeason.forEach { AppStore.cacheAnime(it) }
                hasCache = true
            }
        }
        loading = !hasCache
        error = null
        val popularJob = async(Dispatchers.IO) { runCatching { BangumiApi.fetchPopular() }.getOrNull() }
        val seasonJob = async(Dispatchers.IO) {
            runCatching { BangumiApi.fetchSeason(start, end).flatten().distinctBy { it.id } }.getOrNull()
        }
        val fetchedPopular = popularJob.await()
        val fetchedSeason = seasonJob.await()
        if (fetchedPopular != null && fetchedPopular.isNotEmpty()) {
            popular = fetchedPopular
            fetchedPopular.forEach { AppStore.cacheAnime(it) }
        }
        if (fetchedSeason != null && fetchedSeason.isNotEmpty()) {
            season = fetchedSeason
            fetchedSeason.forEach { AppStore.cacheAnime(it) }
        }
        if (fetchedPopular == null && fetchedSeason == null && popular.isNullOrEmpty() && season.isNullOrEmpty()) {
            error = "加载失败，请检查网络连接"
        }
        loading = false
        // 预取可见封面，滚动到即可从缓存命中（省流模式跳过预取）
        if (!AppStore.dataSaver.value) {
            val loader = context.imageLoader
            (popular.orEmpty().take(12) + season.orEmpty().take(6))
                .distinctBy { it.id }
                .forEach { item ->
                    if (item.coverUrl.isNotBlank()) {
                        loader.enqueue(
                            ImageRequest.Builder(context)
                                .data(RemoteImage(item.coverUrl))
                                .build(),
                        )
                    }
                }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = "Oboi",
                        fontSize = 26.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = OboiColors.Text,
                        letterSpacing = (-0.5).sp,
                    )
                    Box(
                        Modifier
                            .padding(start = 2.dp, bottom = 5.dp)
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(OboiColors.Orange)
                    )
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = { reload++ }, modifier = Modifier.size(38.dp)) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "刷新",
                        tint = OboiColors.TextSub,
                    )
                }
                IconButton(onClick = onSearch, modifier = Modifier.size(38.dp)) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = "搜索",
                        tint = OboiColors.Text,
                    )
                }
            }
        }

        if (loading) {
            item { LoadingBlock("正在加载番剧…") }
        } else if (error != null) {
            item { ErrorBlock(error.orEmpty()) { reload++ } }
        } else {
            val popularList = popular.orEmpty()
            val seasonList = season.orEmpty()
            val latest = history.firstOrNull()
            if (latest != null) {
                item {
                    SectionTitle(
                        title = "继续观看",
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
                item {
                    ContinueWatchingCard(
                        entry = latest,
                        onClick = { resumeFromHistory(context, latest) },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
                    )
                }
                item { Spacer(Modifier.height(8.dp)) }
            }
            if (popularList.isNotEmpty()) {
                item {
                    SectionTitle(
                        title = "热门",
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
                item {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(popularList, key = { it.id }) { item ->
                            AnimePosterCard(
                                item = item,
                                onClick = { onDetail(item) },
                                modifier = Modifier.width(110.dp),
                            )
                        }
                    }
                }
            }
            if (seasonList.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(20.dp))
                    SectionTitle(
                        title = "本季新番",
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
                item {
                    Box(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                        AnimeGrid(items = seasonList, onOpen = onDetail)
                    }
                }
            }
            if (popularList.isEmpty() && seasonList.isEmpty()) {
                item { ErrorBlock("暂时没有获取到番剧数据") { reload++ } }
            }
        }
    }
}
