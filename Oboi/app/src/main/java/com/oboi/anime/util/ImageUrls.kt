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

    fun candidates(url: String): List<String> = candidatesWithKind(url).map { it.url }

    /** 自定义代理 → 已学习到的线路 → 探测排序线路 → 兜底顺序 */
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
        val encoded = TextCodec.encodeComponent(host + pathQuery)
        val map = LinkedHashMap<Kind, String>()
        map[Kind.PROXY] = if (host == "lain.bgm.tv") {
            "https://bgmimg.anibt.net$pathQuery"
        } else {
            "https://bgmapi.anibt.net$pathQuery"
        }
        map[Kind.DIRECT] = url
        map[Kind.WSRV] = "https://wsrv.nl/?url=$encoded"
        map[Kind.WESERV] = "https://images.weserv.nl/?url=$encoded"

        val order = NetworkOptimizer.imageRouteOrder().toMutableList()
        AppStore.imageRouteFor(host)?.let { learned ->
            Kind.entries.firstOrNull { it.id == learned }?.let { kind ->
                order.remove(kind.id)
                order.add(0, kind.id)
            }
        }
        val seen = result.map { it.kind }.toMutableSet()
        for (kindId in order) {
            val kind = Kind.entries.firstOrNull { it.id == kindId } ?: continue
            if (kind in seen) continue
            val candidateUrl = map[kind] ?: continue
            result.add(Candidate(kind, candidateUrl))
            seen.add(kind)
        }
        for ((kind, candidateUrl) in map) {
            if (kind !in seen) {
                result.add(Candidate(kind, candidateUrl))
                seen.add(kind)
            }
        }
        return result
    }
}
