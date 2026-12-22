package com.oboi.anime.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oboi.anime.data.Changelog
import com.oboi.anime.ui.components.SimpleTopBar
import com.oboi.anime.ui.theme.OboiColors

/** 更新日志栏目：每次发版在 Changelog.entries 头部插入即自动展示 */
@Composable
fun ChangelogScreen(onBack: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OboiColors.Bg)
    ) {
        SimpleTopBar(title = "更新日志", onBack = onBack)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                start = 16.dp, end = 16.dp, bottom = 24.dp,
            ),
        ) {
            items(Changelog.entries) { entry ->
                val isLatest = entry === Changelog.entries.first()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 14.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(OboiColors.SurfaceAlt)
                        .padding(14.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "v${entry.version}",
                            style = MaterialTheme.typography.titleMedium,
                            color = OboiColors.Text,
                            fontWeight = FontWeight.Bold,
                        )
                        if (isLatest) {
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "最新",
                                fontSize = 10.sp,
                                color = OboiColors.OrangeDeep,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(OboiColors.OrangeSoft)
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = entry.date,
                            fontSize = 12.sp,
                            color = OboiColors.TextHint,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    entry.items.forEach { line ->
                        Row(
                            modifier = Modifier.padding(vertical = 3.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Box(
                                modifier = Modifier
                                    .padding(top = 7.dp)
                                    .size(4.dp)
                                    .clip(CircleShape)
                                    .background(OboiColors.Orange),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = line,
                                fontSize = 13.sp,
                                color = OboiColors.TextSub,
                                lineHeight = 19.sp,
                            )
                        }
                    }
                }
            }
        }
    }
}
