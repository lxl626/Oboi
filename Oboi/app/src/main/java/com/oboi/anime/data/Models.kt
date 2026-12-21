package com.oboi.anime.data

import org.json.JSONArray
import org.json.JSONObject

data class AnimeItem(
    val id: Int,
    val name: String,
    val nameCn: String,
    val summary: String,
    val cover: String,
    val coverLarge: String,
    val score: Double,
    val rank: Int,
    val ratingTotal: Int,
    val date: String,
    val eps: Int,
    val tags: List<String>,
    val info: String,
    val platform: String,
    val airWeekday: Int,
) {
    val title: String get() = nameCn.ifBlank { name }
    val coverUrl: String get() = coverLarge.ifBlank { cover }

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("nameCn", nameCn)
        put("summary", summary)
        put("cover", cover)
        put("coverLarge", coverLarge)
        put("score", score)
        put("rank", rank)
        put("ratingTotal", ratingTotal)
        put("date", date)
        put("eps", eps)
        put("tags", JSONArray(tags))
        put("info", info)
        put("platform", platform)
        put("airWeekday", airWeekday)
    }

    companion object {
        fun fromJson(o: JSONObject): AnimeItem {
            val images = o.optJSONObject("images")
            val common = images?.optString("common").orEmpty().ifBlank { images?.optString("medium").orEmpty() }
            val large = images?.optString("large").orEmpty().ifBlank { common }
            val rating = o.optJSONObject("rating")
            val tags = mutableListOf<String>()
            o.optJSONArray("tags")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val t = arr.opt(i)
                    val s = when (t) {
                        is String -> t
                        is JSONObject -> t.optString("name")
                        else -> ""
                    }
                    if (s.isNotBlank()) tags.add(s)
                }
            }
            o.optJSONArray("metaTags")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val s = arr.optString(i)
                    if (s.isNotBlank() && !tags.contains(s)) tags.add(s)
                }
            }
            val platform = o.optJSONObject("platform")
            val eps = o.optInt("eps", 0).let { if (it > 0) it else o.optInt("total_episodes", 0) }
            val date = o.optString("date").ifBlank { o.optString("air_date") }
            val info = o.optString("info")
            val weekday = o.optInt("air_weekday", 0)
            return AnimeItem(
                id = o.optInt("id", 0),
                name = o.optString("name"),
                nameCn = o.optString("nameCn").ifBlank { o.optString("name_cn") },
                summary = o.optString("summary"),
                cover = common,
                coverLarge = large,
                score = rating?.optDouble("score", 0.0) ?: 0.0,
                rank = rating?.optInt("rank", 0) ?: 0,
                ratingTotal = rating?.optInt("total", 0) ?: 0,
                date = date,
                eps = eps,
                tags = tags.distinct(),
                info = info,
                platform = platform?.optString("typeCN").orEmpty().ifBlank { platform?.optString("type").orEmpty() },
                airWeekday = weekday,
            )
        }
    }
}

data class EpisodeInfo(
    val id: Int,
    val name: String,
    val nameCn: String,
    val sort: Double,
    val ep: Double,
    val airdate: String,
) {
    val title: String get() = nameCn.ifBlank { name }.ifBlank { "第 ${ep.toInt()} 集" }
}

data class RuleSearchItem(
    val name: String,
    val source: String,
)

data class RuleEpisode(
    val name: String,
    val url: String,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("name", name)
        put("url", url)
    }

    companion object {
        fun fromJson(o: JSONObject) = RuleEpisode(o.optString("name"), o.optString("url"))
    }
}

data class Road(
    val name: String,
    val episodes: List<RuleEpisode>,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("name", name)
        put("episodes", JSONArray().apply { episodes.forEach { put(it.toJson()) } })
    }

    companion object {
        fun fromJson(o: JSONObject): Road {
            val arr = o.optJSONArray("episodes")
            val list = mutableListOf<RuleEpisode>()
            if (arr != null) for (i in 0 until arr.length()) {
                arr.optJSONObject(i)?.let { list.add(RuleEpisode.fromJson(it)) }
            }
            return Road(o.optString("name").ifBlank { "播放线路" }, list)
        }
    }
}

fun List<Road>.toJsonString(): String {
    val arr = JSONArray()
    forEach { arr.put(it.toJson()) }
    return arr.toString()
}

fun parseRoads(json: String): List<Road> {
    if (json.isBlank()) return emptyList()
    return try {
        val arr = JSONArray(json)
        val list = mutableListOf<Road>()
        for (i in 0 until arr.length()) {
            arr.optJSONObject(i)?.let { list.add(Road.fromJson(it)) }
        }
        list
    } catch (_: Exception) {
        emptyList()
    }
}

data class HistoryEntry(
    val subjectId: Int,
    val title: String,
    val cover: String,
    val keyword: String,
    val ruleName: String,
    val referer: String,
    val userAgent: String,
    val roadIndex: Int,
    val roadName: String,
    val episodeIndex: Int,
    val episodeName: String,
    val episodeUrl: String,
    val roadsJson: String,
    val positionMs: Long,
    val durationMs: Long,
    val updatedAt: Long,
) {
    val progress: Float
        get() = if (durationMs > 0) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f

    fun toJson(): JSONObject = JSONObject().apply {
        put("subjectId", subjectId)
        put("title", title)
        put("cover", cover)
        put("keyword", keyword)
        put("ruleName", ruleName)
        put("referer", referer)
        put("userAgent", userAgent)
        put("roadIndex", roadIndex)
        put("roadName", roadName)
        put("episodeIndex", episodeIndex)
        put("episodeName", episodeName)
        put("episodeUrl", episodeUrl)
        put("roadsJson", roadsJson)
        put("positionMs", positionMs)
        put("durationMs", durationMs)
        put("updatedAt", updatedAt)
    }

    companion object {
        fun fromJson(o: JSONObject) = HistoryEntry(
            subjectId = o.optInt("subjectId", -1),
            title = o.optString("title"),
            cover = o.optString("cover"),
            keyword = o.optString("keyword"),
            ruleName = o.optString("ruleName"),
            referer = o.optString("referer"),
            userAgent = o.optString("userAgent"),
            roadIndex = o.optInt("roadIndex", 0),
            roadName = o.optString("roadName"),
            episodeIndex = o.optInt("episodeIndex", 0),
            episodeName = o.optString("episodeName"),
            episodeUrl = o.optString("episodeUrl"),
            roadsJson = o.optString("roadsJson"),
            positionMs = o.optLong("positionMs", 0),
            durationMs = o.optLong("durationMs", 0),
            updatedAt = o.optLong("updatedAt", 0),
        )
    }
}

data class PlaybackData(
    val subjectId: Int,
    val title: String,
    val cover: String,
    val keyword: String,
    val ruleName: String,
    val referer: String,
    val userAgent: String,
    val roads: List<Road>,
    val roadIndex: Int,
    val episodeIndex: Int,
    val startPositionMs: Long = 0L,
)
