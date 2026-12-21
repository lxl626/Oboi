package com.oboi.anime.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oboi.anime.data.AnimeItem
import com.oboi.anime.data.AppStore
import com.oboi.anime.data.BangumiApi
import com.oboi.anime.ui.components.AnimeRowCard
import com.oboi.anime.ui.components.EmptyBlock
import com.oboi.anime.ui.components.ErrorBlock
import com.oboi.anime.ui.components.LoadingBlock
import com.oboi.anime.ui.components.SectionTitle
import com.oboi.anime.ui.theme.OboiColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun SearchScreen(
    onBack: () -> Unit,
    onDetail: (AnimeItem) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var submitted by remember { mutableStateOf("") }
    var bangumiResults by remember { mutableStateOf<List<AnimeItem>?>(null) }
    var bangumiLoading by remember { mutableStateOf(false) }
    var bangumiError by remember { mutableStateOf<String?>(null) }
    var bangumiReload by remember { mutableStateOf(0) }
    val allRules by AppStore.rules.collectAsState()
    val disabled by AppStore.disabledRules.collectAsState()
    val enabledRules = remember(allRules, disabled) { allRules.filter { !disabled.contains(it.name) } }
    val keyboard = LocalSoftwareKeyboardController.current

    fun submit() {
        val text = query.trim()
        if (text.isEmpty()) return
        submitted = text
        AppStore.addSearchHistory(text)
        keyboard?.hide()
    }

    LaunchedEffect(submitted, bangumiReload) {
        if (submitted.isBlank()) return@LaunchedEffect
        bangumiLoading = true
        bangumiError = null
        bangumiResults = null
        try {
            val results = withContext(Dispatchers.IO) { BangumiApi.search(submitted) }
            bangumiResults = results
            results.forEach { AppStore.cacheAnime(it) }
        } catch (e: Exception) {
            bangumiError = "番剧搜索失败，请检查网络"
        }
        bangumiLoading = false
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OboiColors.Bg)
            .statusBarsPadding()
            .imePadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(42.dp)) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "返回",
                    tint = OboiColors.Text,
                    modifier = Modifier.size(22.dp),
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(OboiColors.SurfaceAlt)
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = null,
                        tint = OboiColors.TextHint,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = TextStyle(fontSize = 14.sp, color = OboiColors.Text),
                        cursorBrush = SolidColor(OboiColors.Orange),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { submit() }),
                        modifier = Modifier.weight(1f),
                        decorationBox = { inner ->
                            if (query.isEmpty()) {
                                Text(
                                    text = "搜索番剧 / 在线源",
                                    fontSize = 14.sp,
                                    color = OboiColors.TextHint,
                                )
                            }
                            inner()
                        },
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Text(
                text = "搜索",
                fontSize = 14.sp,
                color = OboiColors.OrangeDeep,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { submit() }
                    .padding(horizontal = 8.dp, vertical = 8.dp),
            )
        }

        if (submitted.isBlank()) {
            SearchHistoryBlock(
                onPick = { picked ->
                    query = picked
                    submit()
                },
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp),
            ) {
                item {
                    SectionTitle(
                        title = "番剧",
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
                when {
                    bangumiLoading -> item { LoadingBlock("正在搜索番剧…") }
                    bangumiError != null -> item {
                        ErrorBlock(bangumiError.orEmpty()) { bangumiReload++ }
                    }
                    bangumiResults.orEmpty().isEmpty() -> item { EmptyBlock("Bangumi 暂无匹配") }
                    else -> items(bangumiResults.orEmpty(), key = { it.id }) { item ->
                        AnimeRowCard(
                            item = item,
                            onClick = { onDetail(item) },
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }
                }

                item {
                    Spacer(Modifier.height(12.dp))
                    SectionTitle(
                        title = "在线源",
                        actionLabel = if (enabledRules.isNotEmpty()) "${enabledRules.size} 个" else null,
                        onAction = null,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    )
                }
                if (enabledRules.isEmpty()) {
                    item { EmptyBlock("没有启用的规则，请到「我的 - 规则管理」添加") }
                } else {
                    items(enabledRules, key = { it.name }) { rule ->
                        RuleSourceCard(
                            rule = rule,
                            keyword = submitted,
                            subjectId = -1,
                            subjectTitle = submitted,
                            subjectCover = "",
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SearchHistoryBlock(onPick: (String) -> Unit) {
    val history by AppStore.searchHistory.collectAsState()
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
        if (history.isEmpty()) {
            EmptyBlock("输入番剧名称搜索，同时也会检索已启用的在线源")
            return@Column
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "最近搜索",
                style = MaterialTheme.typography.titleSmall,
                color = OboiColors.Text,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "清空",
                fontSize = 12.sp,
                color = OboiColors.TextHint,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { AppStore.clearSearchHistory() }
                    .padding(horizontal = 6.dp, vertical = 4.dp),
            )
        }
        Spacer(Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            history.forEach { q ->
                Text(
                    text = q,
                    fontSize = 13.sp,
                    color = OboiColors.TextSub,
                    maxLines = 1,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(OboiColors.SurfaceAlt)
                        .clickable { onPick(q) }
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                )
            }
        }
    }
}
