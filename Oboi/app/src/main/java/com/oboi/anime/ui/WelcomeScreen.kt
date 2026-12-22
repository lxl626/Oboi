package com.oboi.anime.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oboi.anime.R
import com.oboi.anime.data.AppStore
import com.oboi.anime.data.Changelog
import com.oboi.anime.ui.theme.OboiColors
import kotlinx.coroutines.launch

private data class FeatureIntro(val icon: String, val title: String, val desc: String)

/** 首次进入：欢迎语 + 软件介绍 + 功能介绍 + 用户须知，阅读确认后进入应用 */
@Composable
fun WelcomeScreen(onConfirm: () -> Unit) {
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState(pageCount = { 4 })
    val isLast = pagerState.currentPage == pagerState.pageCount - 1

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OboiColors.Bg)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) { page ->
            when (page) {
                0 -> WelcomeHeroPage()
                1 -> IntroTextPage()
                2 -> FeaturesPage()
                else -> NoticePage(onAgree = onConfirm)
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // 页点指示器
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(pagerState.pageCount) { index ->
                    val active = pagerState.currentPage == index
                    val width by animateDpAsState(
                        targetValue = if (active) 18.dp else 7.dp,
                        animationSpec = spring(dampingRatio = 0.7f),
                        label = "dot",
                    )
                    Box(
                        modifier = Modifier
                            .size(width = width, height = 7.dp)
                            .clip(CircleShape)
                            .background(if (active) OboiColors.Orange else OboiColors.Line),
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            if (isLast) {
                // 最后一页由页面内按钮确认
            } else {
                TextButton(onClick = { scope.launch { pagerState.animateScrollToPage(pagerState.pageCount - 1) } }) {
                    Text("跳过", color = OboiColors.TextHint, fontSize = 13.sp)
                }
                TextButton(onClick = { scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) } }) {
                    Text("下一页", color = OboiColors.OrangeDeep, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun WelcomeHeroPage() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Image(
            painter = painterResource(R.drawable.ic_oboi_avatar),
            contentDescription = "Oboi",
            modifier = Modifier
                .size(96.dp)
                .clip(RoundedCornerShape(24.dp)),
        )
        Spacer(Modifier.height(28.dp))
        Text(
            text = "欢迎来到 Oboi",
            style = MaterialTheme.typography.headlineMedium,
            color = OboiColors.Text,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = "简洁、快速的追番助手\n聚合 Bangumi 数据与社区播放源",
            fontSize = 15.sp,
            color = OboiColors.TextSub,
            lineHeight = 24.sp,
        )
    }
}

@Composable
private fun IntroTextPage() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp, vertical = 48.dp),
    ) {
        SectionBadge("软件介绍")
        Spacer(Modifier.height(16.dp))
        Text(
            text = "Oboi 是一款开源动漫观看应用",
            style = MaterialTheme.typography.titleLarge,
            color = OboiColors.Text,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(14.dp))
        NoticeBody(
            "番剧信息来自 Bangumi（番组计划）开放数据，提供热门榜单、每日放送、本季新番、搜索与详情。",
        )
        NoticeBody("在线播放由社区维护的 Kazumi 规则解析，可在应用内一键更新、自由启停各规则源。")
        NoticeBody("支持多线路自动优化、离线缓存与省流模式，弱网与无网环境也能顺畅浏览。")
    }
}

@Composable
private fun FeaturesPage() {
    val features = remember {
        listOf(
            FeatureIntro("🏠", "首页", "热门榜单、本季新番、继续观看，一屏直达"),
            FeatureIntro("📅", "时间表", "每周放送表，按星期追番不遗漏"),
            FeatureIntro("⭐", "追番", "收藏与观看历史，续播一键直达"),
            FeatureIntro("🎬", "播放器", "最高 4K 画质、倍速、自动连播、画中画、投屏"),
            FeatureIntro("💬", "弹幕", "接入弹弹play开放平台（自备凭据）"),
            FeatureIntro("⚡", "网络优化", "启动自动测速选线，多路封面加载"),
            FeatureIntro("📶", "省流模式", "小图封面、跳过预取、画质限 720P"),
            FeatureIntro("📦", "离线缓存", "番剧数据本地缓存，断网可看收藏详情"),
        )
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp, vertical = 48.dp),
    ) {
        SectionBadge("功能介绍")
        Spacer(Modifier.height(16.dp))
        features.forEach { feature ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(text = feature.icon, fontSize = 20.sp)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = feature.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = OboiColors.Text,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = feature.desc,
                        fontSize = 12.sp,
                        color = OboiColors.TextHint,
                        lineHeight = 17.sp,
                    )
                }
            }
        }
    }
}

@Composable
private fun NoticePage(onAgree: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp, vertical = 48.dp),
    ) {
        SectionBadge("用户须知")
        Spacer(Modifier.height(16.dp))
        NoticeItem("1", "本应用仅提供番剧信息展示与播放源解析，自身不存储、不上传任何视频内容。")
        NoticeItem("2", "播放源来自社区规则，内容与可用性由源站决定；请勿轻信视频源中的任何广告与站外跳转。")
        NoticeItem("3", "数据与规则分别来自 Bangumi 与开源社区，请合理使用，支持正版、尊重版权。")
        NoticeItem("4", "应用需要网络权限（加载番剧数据与封面）、Wi-Fi 状态权限（投屏设备发现）。")
        Spacer(Modifier.height(10.dp))
        SectionBadge("注意事项")
        Spacer(Modifier.height(12.dp))
        NoticeBody("部分规则源有反爬或验证码限制，失效时可在「规则管理」中禁用或更换。")
        NoticeBody("弹幕功能需自行申请弹弹play开放平台凭据，应用不代为注册。")
        NoticeBody("当前版本 ${Changelog.APP_VERSION}，更新内容见「我的 → 更新日志」。")
        Spacer(Modifier.height(12.dp))
        Spacer(Modifier.weight(1f))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(OboiColors.Orange)
                .clickable(onClick = onAgree)
                .padding(vertical = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "我已阅读并同意，开始使用",
                color = androidx.compose.ui.graphics.Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun SectionBadge(text: String) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(OboiColors.OrangeSoft),
    ) {
        Text(
            text = text,
            fontSize = 12.sp,
            color = OboiColors.OrangeDeep,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun NoticeItem(index: String, text: String) {
    Row(modifier = Modifier.padding(vertical = 6.dp)) {
        Text(
            text = index,
            fontSize = 12.sp,
            color = OboiColors.OrangeDeep,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.width(18.dp),
        )
        Text(
            text = text,
            fontSize = 13.sp,
            color = OboiColors.TextSub,
            lineHeight = 20.sp,
        )
    }
}

@Composable
private fun NoticeBody(text: String) {
    Text(
        text = text,
        fontSize = 13.sp,
        color = OboiColors.TextSub,
        lineHeight = 21.sp,
        modifier = Modifier.padding(vertical = 4.dp),
    )
}
