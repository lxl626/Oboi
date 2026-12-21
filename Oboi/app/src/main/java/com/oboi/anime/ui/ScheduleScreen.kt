package com.oboi.anime.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oboi.anime.data.AnimeItem
import com.oboi.anime.data.AppStore
import com.oboi.anime.data.BangumiApi
import com.oboi.anime.ui.components.AnimeRowCard
import com.oboi.anime.ui.components.DividerLine
import com.oboi.anime.ui.components.EmptyBlock
import com.oboi.anime.ui.components.ErrorBlock
import com.oboi.anime.ui.components.LoadingBlock
import com.oboi.anime.ui.theme.OboiColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate

private val weekdays = listOf("一", "二", "三", "四", "五", "六", "日")

@Composable
fun ScheduleScreen(onDetail: (AnimeItem) -> Unit) {
    var days by remember { mutableStateOf<List<List<AnimeItem>>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }
    var selected by remember { mutableIntStateOf(LocalDate.now().dayOfWeek.value - 1) }
    var reload by remember { mutableIntStateOf(0) }

    LaunchedEffect(reload) {
        var hasCache = false
        if (reload == 0) {
            val cached = BangumiApi.cachedCalendar()
            if (cached != null && cached.any { it.isNotEmpty() }) {
                hasCache = true
                days = cached
                cached.forEach { list -> list.forEach { AppStore.cacheAnime(it) } }
            }
        }
        loading = !hasCache
        error = null
        try {
            val calendar = withContext(Dispatchers.IO) { BangumiApi.fetchCalendar() }
            days = calendar
            calendar.forEach { list -> list.forEach { AppStore.cacheAnime(it) } }
        } catch (e: Exception) {
            if (!hasCache && days == null) error = "时间表加载失败，请检查网络连接"
        }
        loading = false
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        Text(
            text = "时间表",
            style = MaterialTheme.typography.titleLarge,
            color = OboiColors.Text,
            modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 10.dp),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            weekdays.forEachIndexed { index, label ->
                val isSelected = index == selected
                val isToday = index == LocalDate.now().dayOfWeek.value - 1
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isSelected) OboiColors.Orange else Color.Transparent)
                        .clickable { selected = index },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        fontSize = 14.sp,
                        fontWeight = if (isSelected || isToday) FontWeight.SemiBold else FontWeight.Normal,
                        color = when {
                            isSelected -> Color.White
                            isToday -> OboiColors.OrangeDeep
                            else -> OboiColors.TextSub
                        },
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
        DividerLine(Modifier.padding(top = 6.dp))
        when {
            loading -> LoadingBlock("正在加载时间表…")
            error != null -> ErrorBlock(error.orEmpty()) { reload++ }
            else -> {
                val list = days?.getOrNull(selected).orEmpty()
                if (list.isEmpty()) {
                    EmptyBlock("这一天暂无放送")
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    ) {
                        items(list, key = { it.id }) { item ->
                            AnimeRowCard(item = item, onClick = { onDetail(item) })
                        }
                    }
                }
            }
        }
    }
}
