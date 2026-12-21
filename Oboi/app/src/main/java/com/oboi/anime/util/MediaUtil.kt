package com.oboi.anime.util

import java.net.URI
import java.net.URLDecoder

object MediaUtil {
    private val VIDEO_REGEX = Regex(
        """https?://[^\s"'<>\\]+?\.(?:m3u8|mp4)(?:\?[^\s"'<>\\]*)?""",
        RegexOption.IGNORE_CASE
    )

    fun isDirectMedia(url: String): Boolean {
        val base = url.substringBefore('?').substringBefore('#').lowercase()
        return base.endsWith(".m3u8") || base.endsWith(".mp4") ||
            base.endsWith(".flv") || base.endsWith(".mkv")
    }

    fun isPlaylistText(text: String?): Boolean {
        return text != null && text.trimStart().startsWith("#EXTM3U")
    }

    /** 如果整个链接是直链就返回；否则从编码过的地址参数里还原 m3u8/mp4 直链 */
    fun decodeVideoSource(input: String): String {
        var url = input.trim()
        if (url.startsWith("//")) url = "https:$url"
        if (isDirectMedia(url)) return url
        var decoded = url
        repeat(3) {
            decoded = runCatching { URLDecoder.decode(decoded, "UTF-8") }.getOrDefault(decoded)
        }
        val fixed = decoded.replace("%3A", ":").replace("%2F", "/").replace("%3a", ":").replace("%2f", "/")
        val starts = Regex("https?://", RegexOption.IGNORE_CASE).findAll(fixed).map { it.range.first }.toList()
        for (start in starts.asReversed()) {
            var candidate = fixed.substring(start)
            val cut = candidate.indexOfFirst {
                it == ' ' || it == '"' || it == '\'' || it == '<' || it == '>' || it == '\\'
            }
            if (cut >= 0) candidate = candidate.substring(0, cut)
            if (isDirectMedia(candidate)) return candidate
        }
        VIDEO_REGEX.find(fixed)?.let { return it.value }
        return url
    }

    data class QualityVariant(
        val label: String,
        val resolution: String,
        val width: Int,
        val height: Int,
        val bandwidth: Long,
        val url: String,
    ) {
        val summary: String
            get() = buildString {
                if (resolution.isNotBlank()) append(resolution.replace("x", "×"))
                if (bandwidth > 0) {
                    if (isNotEmpty()) append(" · ")
                    append(String.format("%.1f Mbps", bandwidth / 1_000_000.0))
                }
            }
    }

    fun isMasterPlaylist(text: String): Boolean = text.contains("#EXT-X-STREAM-INF")

    fun parseMasterPlaylist(text: String, baseUrl: String): List<QualityVariant> {
        val lines = text.lines().map { it.trim() }
        val out = mutableListOf<QualityVariant>()
        var i = 0
        while (i < lines.size) {
            val line = lines[i]
            if (line.startsWith("#EXT-X-STREAM-INF")) {
                val bandwidth = Regex("BANDWIDTH=(\\d+)").find(line)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
                val res = Regex("RESOLUTION=(\\d+)x(\\d+)").find(line)
                val w = res?.groupValues?.get(1)?.toIntOrNull() ?: 0
                val h = res?.groupValues?.get(2)?.toIntOrNull() ?: 0
                var j = i + 1
                while (j < lines.size && (lines[j].isEmpty() || lines[j].startsWith("#"))) j++
                if (j < lines.size) {
                    val uri = absolutize(lines[j], baseUrl)
                    out.add(
                        QualityVariant(
                            label = qualityLabel(h),
                            resolution = res?.value ?: "",
                            width = w,
                            height = h,
                            bandwidth = bandwidth,
                            url = uri,
                        )
                    )
                }
                i = j
            }
            i++
        }
        return out.sortedByDescending { it.height.toLong() * 1_000_000L + it.bandwidth / 1000 }
    }

    fun qualityLabel(height: Int): String = when {
        height >= 2000 -> "4K"
        height >= 1000 -> "1080P"
        height >= 700 -> "720P"
        height >= 400 -> "480P"
        height > 0 -> "${height}P"
        else -> "源画质"
    }

    /** 把 m3u8 里所有相对 URI 改写为绝对地址，便于下载后本地播放 */
    fun absolutizePlaylist(text: String, baseUrl: String): String {
        val out = StringBuilder()
        val uriRegex = Regex("URI=\"([^\"]+)\"")
        for (rawLine in text.lines()) {
            val line = rawLine.trim()
            if (line.isEmpty()) {
                out.append('\n')
                continue
            }
            if (line.startsWith("#")) {
                out.append(uriRegex.replace(line) { m -> "URI=\"${absolutize(m.groupValues[1], baseUrl)}\"" }).append('\n')
            } else {
                out.append(absolutize(line, baseUrl)).append('\n')
            }
        }
        return out.toString()
    }

    fun absolutize(uri: String, baseUrl: String): String {
        val u = uri.trim()
        if (u.startsWith("http://") || u.startsWith("https://")) return u
        return try {
            URI(baseUrl).resolve(u).toString()
        } catch (_: Exception) {
            u
        }
    }

    fun formatTime(ms: Long): String {
        if (ms <= 0) return "00:00"
        val total = ms / 1000
        val h = total / 3600
        val m = (total % 3600) / 60
        val s = total % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
    }

    fun qualityLimit(code: String, auto: Boolean = false): Pair<Int, Int> {
        return when (code) {
            "4k" -> 3840 to 2160
            "1080p" -> 1920 to 1080
            "720p" -> 1280 to 720
            "480p" -> 854 to 480
            else -> 3840 to 2160
        }
    }
}
