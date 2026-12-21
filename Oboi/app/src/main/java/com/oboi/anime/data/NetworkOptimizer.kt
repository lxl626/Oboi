package com.oboi.anime.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class NetProbe(
    val key: String,
    val label: String,
    val ok: Boolean,
    val latencyMs: Long,
    val at: Long,
)

/** 网络自动优化：定时对各线路测速，按延迟/可达性自动排序候选线路 */
object NetworkOptimizer {
    private var sp: SharedPreferences? = null
    val probes = MutableStateFlow<Map<String, NetProbe>>(emptyMap())

    private const val UA = "Oboi/1.0.0 (Android; anime client)"
    private const val STALE_MS = 6 * 60 * 60 * 1000L

    private val probeClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.SECONDS)
            .callTimeout(7, TimeUnit.SECONDS)
            .followRedirects(true)
            .retryOnConnectionFailure(false)
            .build()
    }

    data class Endpoint(
        val key: String,
        val label: String,
        val url: String,
        val image: Boolean = false,
        val acceptAnyHttp: Boolean = false,
    )

    val endpointList = listOf(
        Endpoint("bgm_api_official", "Bangumi 官方", "https://api.bgm.tv/v0/subjects/1"),
        Endpoint("bgm_api_proxy", "Bangumi 反代（bgmapi）", "https://bgmapi.anibt.net/v0/subjects/1"),
        Endpoint("bgm_next", "Bangumi Next", "https://next.bgm.tv/p1/calendar"),
        Endpoint("kazumi_mirror", "Kazumi 镜像", "https://api.kazumi.fyi/kazumi/v1/popular/subjects"),
        Endpoint("rule_repo", "规则仓库（gitcode）", "https://raw.gitcode.com/gh_mirrors/ka/KazumiRules/raw/main/index.json"),
        Endpoint("dandan", "弹弹play", "https://api.dandanplay.net/api/v2/search/episodes?anime=test", acceptAnyHttp = true),
        Endpoint("img_proxy", "图片反代（bgmimg）", "https://bgmimg.anibt.net/r/400/pic/cover/l/17/c7/554779_oPitO.jpg", image = true),
        Endpoint("img_direct", "图片直连（lain.bgm.tv）", "https://lain.bgm.tv/r/400/pic/cover/l/17/c7/554779_oPitO.jpg", image = true),
        Endpoint("img_wsrv", "图片镜像（wsrv.nl）", "https://wsrv.nl/?url=lain.bgm.tv%2Fr%2F400%2Fpic%2Fcover%2Fl%2F17%2Fc7%2F554779_oPitO.jpg", image = true),
    )

    @Synchronized
    fun init(context: Context) {
        if (sp != null) return
        val prefs = context.applicationContext.getSharedPreferences("oboi_net", Context.MODE_PRIVATE)
        sp = prefs
        probes.value = load(prefs)
    }

    fun isStale(maxAgeMs: Long = STALE_MS): Boolean {
        val map = probes.value
        if (map.isEmpty()) return true
        val latest = map.values.maxOfOrNull { it.at } ?: 0L
        return System.currentTimeMillis() - latest > maxAgeMs
    }

    suspend fun refresh(): Map<String, NetProbe> = withContext(Dispatchers.IO) {
        val results = coroutineScope {
            endpointList.map { ep -> async { probe(ep) } }.awaitAll()
        }.associateBy { it.key }
        probes.value = results
        save(results)
        results
    }

    private fun probe(ep: Endpoint): NetProbe {
        val start = System.currentTimeMillis()
        return try {
            val builder = Request.Builder()
                .url(ep.url)
                .header("User-Agent", UA)
                .header("Accept", if (ep.image) "image/*,*/*" else "application/json")
            if (ep.image) builder.header("Range", "bytes=0-2047")
            probeClient.newCall(builder.build()).execute().use { resp ->
                val contentType = resp.header("Content-Type").orEmpty()
                val ok = if (ep.image) {
                    resp.isSuccessful && contentType.startsWith("image/", ignoreCase = true)
                } else {
                    resp.isSuccessful || (ep.acceptAnyHttp && resp.code < 500)
                }
                NetProbe(ep.key, ep.label, ok, System.currentTimeMillis() - start, System.currentTimeMillis())
            }
        } catch (e: Exception) {
            NetProbe(ep.key, ep.label, false, -1, System.currentTimeMillis())
        }
    }

    // ---------- 线路排序 ----------

    /** Bangumi v0 API 线路（详情 / 剧集 / 搜索共用） */
    fun bangumiV0Bases(): List<String> {
        val official = "https://api.bgm.tv"
        val proxy = "https://bgmapi.anibt.net"
        val o = probes.value["bgm_api_official"]
        val p = probes.value["bgm_api_proxy"]
        return when {
            o == null && p == null -> listOf(official, proxy)
            (p?.ok == true) && (o?.ok != true) -> listOf(proxy, official)
            (o?.ok == true) && (p?.ok != true) -> listOf(official, proxy)
            (p?.ok == true && o?.ok == true) -> {
                if ((p.latencyMs <= o!!.latencyMs)) listOf(proxy, official) else listOf(official, proxy)
            }
            else -> listOf(proxy, official)
        }
    }

    /** Bangumi 每日时间表线路 */
    fun calendarBases(): List<String> {
        val mirror = "https://api.kazumi.fyi"
        val next = "https://next.bgm.tv"
        val m = probes.value["kazumi_mirror"]
        val n = probes.value["bgm_next"]
        return when {
            (m?.ok == true) && (n?.ok == true) ->
                if (m.latencyMs <= n.latencyMs) listOf(mirror, next) else listOf(next, mirror)
            (n?.ok == true) && (m?.ok != true) -> listOf(next, mirror)
            else -> listOf(mirror, next)
        }
    }

    /** Bangumi p1 详情兜底线路 */
    fun p1Bases(): List<String> {
        val next = "https://next.bgm.tv"
        val mirror = "https://api.kazumi.fyi"
        val n = probes.value["bgm_next"]
        val m = probes.value["kazumi_mirror"]
        return when {
            (m?.ok == true) && (n?.ok == true) ->
                if (m.latencyMs <= n.latencyMs) listOf(mirror, next) else listOf(next, mirror)
            (m?.ok == true) && (n?.ok != true) -> listOf(mirror, next)
            else -> listOf(next, mirror)
        }
    }

    /** 图片线路顺序（kind id） */
    fun imageRouteOrder(): List<String> {
        val defaults = listOf("proxy", "direct", "wsrv", "weserv")
        val probeMap = probes.value
        if (probeMap.isEmpty()) return defaults
        data class R(val kind: String, val probeKey: String)

        val known = listOf(R("proxy", "img_proxy"), R("direct", "img_direct"), R("wsrv", "img_wsrv"))
        val ok = known.filter { probeMap[it.probeKey]?.ok == true }
            .sortedBy { probeMap[it.probeKey]?.latencyMs ?: Long.MAX_VALUE }
            .map { it.kind }
        val unknown = known.filter { probeMap[it.probeKey] == null }.map { it.kind }
        val failed = known.filter { probeMap[it.probeKey]?.ok == false }.map { it.kind }
        val ordered = ok + unknown + failed
        return ordered + defaults.filterNot { ordered.contains(it) }
    }

    // ---------- 持久化 ----------

    private fun load(prefs: SharedPreferences): Map<String, NetProbe> {
        val map = HashMap<String, NetProbe>()
        try {
            val obj = JSONObject(prefs.getString("probes", "{}"))
            for (key in obj.keys()) {
                val e = obj.optJSONObject(key) ?: continue
                val label = endpointList.firstOrNull { it.key == key }?.label ?: key
                map[key] = NetProbe(
                    key = key,
                    label = label,
                    ok = e.optBoolean("ok", false),
                    latencyMs = e.optLong("latency", -1),
                    at = e.optLong("at", 0),
                )
            }
        } catch (_: Exception) {
        }
        return map
    }

    private fun save(results: Map<String, NetProbe>) {
        val obj = JSONObject()
        results.forEach { (key, p) ->
            obj.put(key, JSONObject().apply {
                put("ok", p.ok)
                put("latency", p.latencyMs)
                put("at", p.at)
            })
        }
        sp?.edit()?.putString("probes", obj.toString())?.apply()
    }
}
