package com.oboi.anime.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.time.LocalDate

object BangumiApi {
    private const val MIRROR = "https://api.kazumi.fyi"
    private const val UA = "Oboi/1.0.0 (Android; anime client)"

    private fun headers(): Map<String, String> = mapOf(
        "User-Agent" to UA,
        "Accept" to "application/json",
    )

    suspend fun fetchPopular(): List<AnimeItem> = withContext(Dispatchers.IO) {
        val body = Http.get("$MIRROR/kazumi/v1/popular/subjects", headers())
        BangumiCache.write("popular", body)
        parsePopular(body)
    }

    fun cachedPopular(): List<AnimeItem>? {
        val raw = BangumiCache.read("popular") ?: return null
        return runCatching { parsePopular(raw) }.getOrNull()
    }

    private fun parsePopular(body: String): List<AnimeItem> {
        val arr = JSONObject(body).optJSONArray("data") ?: return emptyList()
        return parseArray(arr)
    }

    suspend fun fetchCalendar(): List<List<AnimeItem>> = withContext(Dispatchers.IO) {
        val urls = NetworkOptimizer.calendarBases().map { "$it/p1/calendar" }
        val body = Http.getFirst(urls, headers())
        BangumiCache.write("calendar", body)
        parseCalendar(JSONObject(body))
    }

    fun cachedCalendar(): List<List<AnimeItem>>? {
        val raw = BangumiCache.read("calendar") ?: return null
        return runCatching { parseCalendar(JSONObject(raw)) }.getOrNull()
    }

    suspend fun fetchSeason(start: String, end: String): List<List<AnimeItem>> = withContext(Dispatchers.IO) {
        val body = Http.get("$MIRROR/kazumi/v1/calendar/season?start=$start&end=$end", headers())
        BangumiCache.write("season_${start}_$end", body)
        parseCalendar(JSONObject(body))
    }

    fun cachedSeason(start: String, end: String): List<AnimeItem>? {
        val raw = BangumiCache.read("season_${start}_$end") ?: return null
        return runCatching {
            parseCalendar(JSONObject(raw)).flatten().distinctBy { it.id }
        }.getOrNull()
    }

    suspend fun search(keyword: String): List<AnimeItem> = withContext(Dispatchers.IO) {
        val payload = JSONObject().apply {
            put("keyword", keyword)
            put("sort", "match")
            put("filter", JSONObject().apply { put("type", JSONArray().put(2)) })
        }.toString()
        val urls = NetworkOptimizer.bangumiV0Bases().map { "$it/v0/search/subjects?limit=24&offset=0" }
        val body = Http.postJsonFirst(urls, payload, headers())
        val arr = JSONObject(body).optJSONArray("data") ?: return@withContext emptyList()
        parseArray(arr)
    }

    suspend fun subjectDetail(id: Int): AnimeItem? = withContext(Dispatchers.IO) {
        val urls = NetworkOptimizer.bangumiV0Bases().map { "$it/v0/subjects/$id" } +
            NetworkOptimizer.p1Bases().map { "$it/p1/subjects/$id" }
        try {
            val body = Http.getFirst(urls, headers())
            BangumiCache.write("subject_$id", body)
            AnimeItem.fromJson(JSONObject(body))
        } catch (e: Exception) {
            // 离线兜底：网络不可用时返回上次缓存的详情
            val cached = BangumiCache.read("subject_$id") ?: throw e
            AnimeItem.fromJson(JSONObject(cached))
        }
    }

    suspend fun episodes(id: Int): List<EpisodeInfo> = withContext(Dispatchers.IO) {
        val urls = NetworkOptimizer.bangumiV0Bases()
            .map { "$it/v0/episodes?subject_id=$id&type=0&limit=100&offset=0" } +
            NetworkOptimizer.p1Bases()
                .map { "$it/p1/episodes?subject_id=$id&type=0&limit=100&offset=0" }
        val body = try {
            val fetched = Http.getFirst(urls, headers())
            BangumiCache.write("episodes_$id", fetched)
            fetched
        } catch (e: Exception) {
            BangumiCache.read("episodes_$id") ?: throw e
        }
        val arr = JSONObject(body).optJSONArray("data") ?: return@withContext emptyList()
        val list = mutableListOf<EpisodeInfo>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            list.add(
                EpisodeInfo(
                    id = o.optInt("id"),
                    name = o.optString("name"),
                    nameCn = o.optString("name_cn"),
                    sort = o.optDouble("sort", 0.0),
                    ep = o.optDouble("ep", 0.0),
                    airdate = o.optString("airdate"),
                )
            )
        }
        list
    }

    private fun parseArray(arr: JSONArray): List<AnimeItem> {
        val list = mutableListOf<AnimeItem>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            try {
                list.add(AnimeItem.fromJson(o))
            } catch (_: Exception) {
            }
        }
        return list
    }

    private fun parseCalendar(root: JSONObject): List<List<AnimeItem>> {
        val days = mutableListOf<List<AnimeItem>>()
        for (d in 1..7) {
            val dayList = mutableListOf<AnimeItem>()
            val arr = root.optJSONArray(d.toString())
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val entry = arr.optJSONObject(i) ?: continue
                    val subject = entry.optJSONObject("subject") ?: entry
                    try {
                        val item = AnimeItem.fromJson(subject)
                        if (item.id != 0) dayList.add(item)
                    } catch (_: Exception) {
                    }
                }
            }
            days.add(dayList)
        }
        return days
    }

    /** 当前季度（1/4/7/10 月起始）的起止日期 */
    fun currentSeasonRange(today: LocalDate = LocalDate.now()): Pair<String, String> {
        val month = ((today.monthValue - 1) / 3) * 3 + 1
        val start = LocalDate.of(today.year, month, 1)
        val end = start.plusMonths(3).minusDays(1)
        return start.toString() to end.toString()
    }

    fun parseCalendarForTest(raw: String): List<List<AnimeItem>> = parseCalendar(JSONObject(raw))

    fun parseJsonValue(raw: String): Any? = JSONTokener(raw).nextValue()
}
