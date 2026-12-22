package com.oboi.anime.util

import com.oboi.anime.data.AppStore
import com.oboi.anime.data.NetworkOptimizer
import com.oboi.anime.data.TextCodec
import java.net.URI

data class RemoteImage(val url: String)

object ImageUrls {
    enum class Kind(val id: String) {
        CUSTOM("custom"),
        PROXY("proxy"),
        DIRECT("direct"),
        WSRV("wsrv"),
        WESERV("weserv"),
    }

    data class Candidate(val kind: Kind, val url: String)

    private val proxiedHosts = setOf("lain.bgm.tv", "api.bgm.tv")

    /** Bangumi 图床自带缩略图服务；省流模式用更小的 200px 变体 */
    private fun thumbPrefix(): String = if (AppStore.dataSaver.value) "/r/200" else "/r/400"

    fun candidates(url: String): List<String> = candidatesWithKind(url).map { it.url }

    /** 自定义代理 → 已学习到的线路 → 探测排序线路（近期失败降权）→ 缩略图优先、原图兜底 */
    fun candidatesWithKind(originalUrl: String): List<Candidate> {
        val url = originalUrl.trim()
        if (url.isEmpty()) return emptyList()
        val uri = runCatching { URI(url) }.getOrNull() ?: return listOf(Candidate(Kind.DIRECT, url))
        val host = uri.host.orEmpty()
        val result = mutableListOf<Candidate>()

        // 用户自定义图片代理（{url} 为完整图片地址占位符）
        val custom = AppStore.imageProxy.value.trim()
        if (custom.isNotEmpty()) {
            val encoded = TextCodec.encodeComponent(url)
            val customUrl = if (custom.contains("{url}")) {
                custom.replace("{url}", encoded)
            } else {
                custom + encoded
            }
            result.add(Candidate(Kind.CUSTOM, customUrl))
        }

        if (host !in proxiedHosts) {
            if (result.isEmpty()) result.add(Candidate(Kind.DIRECT, url))
            return result
        }

        val pathQuery = (uri.rawPath ?: "/") + (uri.rawQuery?.let { "?$it" } ?: "")

        val order = NetworkOptimizer.imageRouteOrder().toMutableList()
        AppStore.imageRouteFor(host)?.let { learned ->
            if (order.remove(learned)) order.add(0, learned)
        }
        val recentFail = order.filter { AppStore.imageRouteRecentFail(host, it) }
        if (recentFail.isNotEmpty()) {
            order.removeAll(recentFail.toSet())
            order.addAll(recentFail)
        }

        fun buildSet(pq: String): List<Candidate> {
            val list = mutableListOf<Candidate>()
            val seenUrls = result.mapTo(HashSet()) { it.url }
            for (kindId in order) {
                val kind = Kind.entries.firstOrNull { it.id == kindId } ?: continue
                val candidate = Candidate(kind, routeUrl(kind, host, pq, url, pathQuery))
                if (seenUrls.add(candidate.url)) list.add(candidate)
            }
            return list
        }

        val thumbPath = if (pathQuery.startsWith("/pic/")) thumbPrefix() + pathQuery else pathQuery

        // 缩略图一套线路先行，原图一套兜底
        result.addAll(buildSet(thumbPath))
        if (thumbPath != pathQuery) {
            result.addAll(buildSet(pathQuery))
        }
        return result
    }

    private fun routeUrl(
        kind: Kind,
        host: String,
        pathQuery: String,
        originalUrl: String,
        originalPathQuery: String,
    ): String {
        return when (kind) {
            Kind.PROXY -> if (host == "lain.bgm.tv") {
                "https://bgmimg.anibt.net$pathQuery"
            } else {
                "https://bgmapi.anibt.net$pathQuery"
            }
            Kind.DIRECT -> if (pathQuery == originalPathQuery) {
                originalUrl
            } else {
                "https://$host$pathQuery"
            }
            Kind.WSRV -> "https://wsrv.nl/?url=${TextCodec.encodeComponent(host + pathQuery)}"
            Kind.WESERV -> "https://images.weserv.nl/?url=${TextCodec.encodeComponent(host + pathQuery)}"
            Kind.CUSTOM -> originalUrl
        }
    }
}
