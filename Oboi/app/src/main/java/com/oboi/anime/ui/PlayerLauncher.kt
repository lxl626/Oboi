package com.oboi.anime.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import com.oboi.anime.data.HistoryEntry
import com.oboi.anime.data.PlaybackData
import com.oboi.anime.data.PlayerLaunch
import com.oboi.anime.data.parseRoads

fun launchPlayer(context: Context, data: PlaybackData) {
    PlayerLaunch.current = data
    val intent = Intent(context, PlayerActivity::class.java)
    if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    context.startActivity(intent)
}

fun resumeFromHistory(context: Context, entry: HistoryEntry) {
    val roads = parseRoads(entry.roadsJson)
    if (roads.isEmpty()) return
    val roadIndex = entry.roadIndex.coerceIn(0, roads.size - 1)
    val episodeCount = roads[roadIndex].episodes.size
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
            roadIndex = roadIndex,
            episodeIndex = entry.episodeIndex.coerceIn(0, (episodeCount - 1).coerceAtLeast(0)),
            startPositionMs = entry.positionMs,
        ),
    )
}
