package com.oboi.anime.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.security.MessageDigest
import java.util.Base64

data class Danmaku(
    val timeMs: Long,
    val mode: Int,
    val color: Int,
    val text: String,
)

data class DanmakuEpisode(
    val episodeId: Long,
    val title: String,
    val number: Int,
)

/** 弹弹play 开放平台弹幕接口（需要用户自行申请的 AppId / AppSecret） */
object DanmakuApi {
    private const val BASE = "https://api.dandanplay.net"
    private const val UA = "Oboi/1.0.0 (Android; anime client)"

    fun sign(appId: String, secret: String, timestamp: Long, path: String): String {
        val payload = appId + timestamp.toString() + path + secret
        val digest = MessageDigest.getInstance("SHA-256").digest(payload.toByteArray(Charsets.UTF_8))
        return Base64.getEncoder().encodeToString(digest)
    }

    fun authHeaders(appId: String, secret: String, path: String, timestamp: Long = System.currentTimeMillis() / 1000): Map<String, String> {
        return mapOf(
            "X-AppId" to appId,
            "X-Timestamp" to timestamp.toString(),
            "X-Signature" to sign(appId, secret, timestamp, path),
            "X-Auth" to "1",
            "User-Agent" to UA,
            "Accept" to "application/json",
        )
    }

    fun parseEpisodes(json: JSONObject): List<DanmakuEpisode> {
        val arr = json.optJSONArray("episodes") ?: return emptyList()
        val list = mutableListOf<DanmakuEpisode>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optLong("episodeId", 0)
            if (id <= 0) continue
            val number = o.optString("episodeNumber").trim().toDoubleOrNull()?.toInt()
                ?: o.optInt("episodeNumber", 0).takeIf { it > 0 }
                ?: (i + 1)
            val title = o.optString("episodeTitle").trim().ifBlank { "第${number}集" }
            list.add(DanmakuEpisode(id, title, number))
        }
        return list
    }

    fun parseComments(raw: String): List<Danmaku> {
        val root = runCatching { JSONObject(raw) }.getOrNull() ?: return emptyList()
        val arr = root.optJSONArray("comments") ?: return emptyList()
        val list = mutableListOf<Danmaku>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val p = o.optString("p")
            val text = o.optString("m")
            if (p.isBlank() || text.isBlank()) continue
            val parts = p.split(',')
            if (parts.size < 4) continue
            val timeSec = parts[0].toDoubleOrNull() ?: continue
            val mode = parts[1].toIntOrNull() ?: 1
            val rgb = parts[2].toLongOrNull()?.toInt() ?: 0xFFFFFF
            list.add(
                Danmaku(
                    timeMs = (timeSec * 1000.0).toLong().coerceAtLeast(0),
                    mode = mode,
                    color = (0xFF000000.toInt()) or (rgb and 0xFFFFFF),
                    text = text,
                )
            )
        }
        list.sortBy { it.timeMs }
        return list
    }

    private fun pickEpisode(episodes: List<DanmakuEpisode>, episodeNumber: Int): DanmakuEpisode? {
        if (episodes.isEmpty()) return null
        return episodes.firstOrNull { it.number == episodeNumber }
            ?: episodes.getOrNull(episodeNumber - 1)
            ?: episodes.firstOrNull()
    }

    /** 从剧集名称解析集数（如“第12集”“12话”“EP12”），解析不到则用序号+1 */
    fun parseEpisodeNumber(name: String?, index: Int): Int {
        if (!name.isNullOrBlank()) {
            Regex("(\\d+)").find(name)?.groupValues?.get(1)?.toIntOrNull()?.let {
                if (it in 1..9999) return it
            }
        }
        return index + 1
    }

    suspend fun findEpisodeId(subjectId: Int, title: String, episodeNumber: Int): Long? =
        withContext(Dispatchers.IO) {
            val appId = AppStore.dandanAppId.value.trim()
            val secret = AppStore.dandanSecret.value.trim()
            if (appId.isBlank() || secret.isBlank()) return@withContext null

            if (subjectId > 0) {
                val path = "/api/v2/bangumi/bgmtv/$subjectId"
                val episodes = runCatching {
                    parseEpisodes(
                        JSONObject(Http.get(BASE + path, authHeaders(appId, secret, path)))
                    )
                }.getOrDefault(emptyList())
                pickEpisode(episodes, episodeNumber)?.let { return@withContext it.episodeId }
            }

            val path = "/api/v2/search/episodes"
            val url = BASE + path + "?anime=" + TextCodec.encodeComponent(title)
            val animes = runCatching {
                JSONObject(Http.get(url, authHeaders(appId, secret, path))).optJSONArray("animes")
            }.getOrNull() ?: return@withContext null
            for (i in 0 until animes.length()) {
                val anime = animes.optJSONObject(i) ?: continue
                pickEpisode(parseEpisodes(anime), episodeNumber)?.let { return@withContext it.episodeId }
            }
            null
        }

    suspend fun fetchComments(episodeId: Long): List<Danmaku> = withContext(Dispatchers.IO) {
        val appId = AppStore.dandanAppId.value.trim()
        val secret = AppStore.dandanSecret.value.trim()
        if (appId.isBlank() || secret.isBlank()) return@withContext emptyList()
        val path = "/api/v2/comment/$episodeId"
        val url = BASE + path + "?withRelated=true&chConvert=0"
        val raw = Http.get(url, authHeaders(appId, secret, path))
        parseComments(raw)
    }
}
