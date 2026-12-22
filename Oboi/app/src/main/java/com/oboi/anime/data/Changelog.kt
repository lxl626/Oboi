package com.oboi.anime.data

/** 更新日志条目：每次发版在 entries 头部插入一条，栏目自动展示 */
data class ChangelogEntry(
    val version: String,
    val date: String,
    val items: List<String>,
)

object Changelog {
    const val APP_VERSION = "1.1.0"

    val entries = listOf(
        ChangelogEntry(
            version = "1.1.0",
            date = "2026-12-22",
            items = listOf(
                "全新界面布局：欢迎页、栏目化设置页、更新日志栏目，每个功能都有独立介绍",
                "首次进入增加软件介绍与用户须知，阅读确认后即可使用",
                "新增设置中心：播放、观看、网络与流量、数据、关于分组管理",
                "新增省流模式：小尺寸封面、跳过预取、自动画质限制 720P",
                "新增离线缓存：番剧详情与剧集离线可看，断网也能浏览收藏",
                "封面加载优化：缩略图优先、多线路自动切换、失败线路降权",
                "播放器增强：画中画、自动连播、耳机拔出自动暂停",
                "网络自动优化：启动测速自动选线，图片线路自学习",
                "新增搜索历史、首页继续观看、详情页分享",
                "投屏（DLNA）与弹幕（弹弹play）支持",
            ),
        ),
        ChangelogEntry(
            version = "1.0.0",
            date = "2026-12-21",
            items = listOf(
                "首个版本：Kazumi 规则体系在线播放，内置 14 条规则源",
                "Bangumi 数据：热门、每日时间表、本季新番、搜索、详情",
                "Media3 播放器：HLS/MP4、画质至 4K、倍速、选集、全屏",
                "追番收藏与观看历史续播",
            ),
        ),
    )
}
