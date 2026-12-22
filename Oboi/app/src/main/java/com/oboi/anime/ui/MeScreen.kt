package com.oboi.anime.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Article
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oboi.anime.R
import com.oboi.anime.data.AppStore
import com.oboi.anime.data.Changelog
import com.oboi.anime.ui.theme.OboiColors

/** 我的：用户区 + 功能栏目（每项带介绍），设置与更新日志独立成页 */
@Composable
fun MeScreen(
    onRules: () -> Unit,
    onSettings: () -> Unit,
    onChangelog: () -> Unit,
) {
    val favorites by AppStore.favorites.collectAsState()
    val history by AppStore.history.collectAsState()
    val rules by AppStore.rules.collectAsState()
    val disabled by AppStore.disabledRules.collectAsState()
    val activeRules = rules.size - disabled.size

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 24.dp)
    ) {
        Text(
            text = "我的",
            style = MaterialTheme.typography.titleLarge,
            color = OboiColors.Text,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(top = 12.dp, bottom = 10.dp),
        )

        // 用户卡片
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(OboiColors.OrangeSoft)
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                painter = painterResource(R.drawable.ic_oboi_avatar),
                contentDescription = "Oboi",
                modifier = Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(14.dp)),
            )
            Spacer(Modifier.width(13.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Oboi",
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    color = OboiColors.Text,
                )
                Text(
                    text = "v${Changelog.APP_VERSION} · 简洁快速的追番助手",
                    fontSize = 12.sp,
                    color = OboiColors.TextSub,
                )
            }
        }

        // 数据概览
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            StatCard("收藏", favorites.size, Modifier.weight(1f))
            StatCard("观看记录", history.size, Modifier.weight(1f))
            StatCard("启用规则", activeRules, Modifier.weight(1f))
        }

        Spacer(Modifier.height(14.dp))

        // 功能栏目
        MeEntry(
            icon = Icons.Outlined.Settings,
            title = "设置",
            desc = "播放、弹幕、网络与流量、数据等偏好设置",
            onClick = onSettings,
        )
        MeEntry(
            icon = Icons.Outlined.Article,
            title = "更新日志",
            desc = "查看每个版本的更新内容",
            value = Changelog.APP_VERSION,
            onClick = onChangelog,
        )
        MeEntry(
            icon = Icons.Outlined.Extension,
            title = "规则管理",
            desc = "播放源规则启停、导入与在线更新（Kazumi 规则体系）",
            value = "${rules.size} 条",
            onClick = onRules,
        )

        Spacer(Modifier.height(6.dp))
        Text(
            text = "番剧信息来自 Bangumi，播放源由社区规则解析（规则仓库 KazumiRules）。\n请勿轻信视频源中的任何广告，支持正版。",
            fontSize = 12.sp,
            color = OboiColors.TextHint,
            lineHeight = 18.sp,
            modifier = Modifier.padding(top = 10.dp),
        )
    }
}

@Composable
private fun StatCard(label: String, count: Int, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, OboiColors.Line, RoundedCornerShape(12.dp))
            .background(OboiColors.Bg)
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "$count",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = OboiColors.OrangeDeep,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            fontSize = 11.sp,
            color = OboiColors.TextHint,
        )
    }
}

@Composable
private fun MeEntry(
    icon: ImageVector,
    title: String,
    desc: String,
    value: String = "",
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp)
            .clip(RoundedCornerShape(14.dp))
            .border(1.dp, OboiColors.Line, RoundedCornerShape(14.dp))
            .background(OboiColors.Bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = OboiColors.OrangeDeep,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = OboiColors.Text,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = desc,
                fontSize = 11.5.sp,
                color = OboiColors.TextHint,
                lineHeight = 16.sp,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        if (value.isNotBlank()) {
            Text(
                text = value,
                fontSize = 12.sp,
                color = OboiColors.TextHint,
            )
            Spacer(Modifier.width(2.dp))
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = OboiColors.TextHint,
            modifier = Modifier.size(18.dp),
        )
    }
}
