package com.oboi.anime.data

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.htmlcleaner.CleanerProperties
import org.htmlcleaner.DomSerializer
import org.htmlcleaner.HtmlCleaner
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import org.w3c.dom.Document
import org.w3c.dom.Element
import org.w3c.dom.Node
import org.w3c.dom.NodeList
import java.net.URI
import javax.xml.xpath.XPathConstants
import javax.xml.xpath.XPathFactory

class RuleException(message: String) : Exception(message)

object RuleEngine {
    private const val DEFAULT_UA =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"

    private val cleanerProps = CleanerProperties().apply {
        isNamespacesAware = false
        isUseCdataForScriptAndStyle = false
        isTranslateSpecialEntities = true
        isAdvancedXmlEscape = true
    }

    @Synchronized
    fun htmlToDocument(html: String): Document {
        val tagNode = HtmlCleaner(cleanerProps).clean(html)
        return DomSerializer(cleanerProps, false).createDOM(tagNode)
    }

    // ---------- 公共入口 ----------

    fun search(rule: RuleConfig, keyword: String): List<RuleSearchItem> {
        return if (rule.searchMode == "api") {
            apiSearch(rule, keyword)
        } else {
            xpathSearch(rule, keyword)
        }
    }

    fun chapters(rule: RuleConfig, source: String): List<Road> {
        return if (rule.chapterMode == "api") {
            apiChapters(rule, source)
        } else {
            xpathChapters(rule, source)
        }
    }

    private data class CacheEntry<T>(val value: T, val expiresAt: Long)

    private val searchCache = java.util.concurrent.ConcurrentHashMap<String, CacheEntry<List<RuleSearchItem>>>()
    private val chapterCache = java.util.concurrent.ConcurrentHashMap<String, CacheEntry<List<Road>>>()
    private const val CACHE_TTL_MS = 10 * 60_000L

    fun searchCached(rule: RuleConfig, keyword: String): List<RuleSearchItem> {
        val key = rule.name + "|" + keyword
        val now = System.currentTimeMillis()
        searchCache[key]?.let { if (it.expiresAt > now) return it.value }
        val result = search(rule, keyword)
        if (searchCache.size > 200) searchCache.clear()
        searchCache[key] = CacheEntry(result, now + CACHE_TTL_MS)
        return result
    }

    fun chaptersCached(rule: RuleConfig, source: String): List<Road> {
        val key = rule.name + "|" + source
        val now = System.currentTimeMillis()
        chapterCache[key]?.let { if (it.expiresAt > now) return it.value }
        val result = chapters(rule, source)
        if (chapterCache.size > 200) chapterCache.clear()
        chapterCache[key] = CacheEntry(result, now + CACHE_TTL_MS)
        return result
    }

    fun clearCache() {
        searchCache.clear()
        chapterCache.clear()
    }

    // ---------- XPath 规则 ----------

    private fun xpathSearch(rule: RuleConfig, keyword: String): List<RuleSearchItem> {
        if (rule.searchURL.isBlank()) throw RuleException("搜索地址为空")
        var url = rule.searchURL.replace("@keyword", TextCodec.encodeComponent(keyword))
        val headers = baseHeaders(rule)
        val html: String
        if (rule.usePost) {
            val parsed = url.toHttpUrlOrNull() ?: throw RuleException("搜索地址无效")
            val form = LinkedHashMap<String, String>()
            for (i in 0 until parsed.querySize) {
                form[parsed.queryParameterName(i)] = parsed.queryParameterValue(i).orEmpty()
            }
            url = parsed.newBuilder().query(null).build().toString()
            html = Http.postForm(url, form, headers)
        } else {
            html = Http.get(url, headers)
        }
        val doc = htmlToDocument(html)
        val listExpr = rule.searchList.trim()
        if (listExpr.isEmpty()) throw RuleException("searchList 为空")
        val nodes = evalNodes(doc, listExpr)
        val items = mutableListOf<RuleSearchItem>()
        for (node in nodes) {
            val name = evalText(node, relativeExpr(rule.searchName))
            val src = evalHref(node, relativeExpr(rule.searchResult))
            if (name.isNotEmpty() && src.isNotEmpty()) {
                items.add(RuleSearchItem(name, src))
            }
        }
        return items
    }

    private fun xpathChapters(rule: RuleConfig, source: String): List<Road> {
        val url = normalizeEpisodeUrl(rule.baseURL, source)
        val html = Http.get(url, baseHeaders(rule))
        val doc = htmlToDocument(html)
        val roadsExpr = rule.chapterRoads.trim()
        if (roadsExpr.isEmpty()) throw RuleException("chapterRoads 为空")
        val roadNodes = evalNodes(doc, roadsExpr)
        val roads = mutableListOf<Road>()
        for (roadNode in roadNodes) {
            val epNodes = evalNodes(roadNode, relativeExpr(rule.chapterResult.trim()))
            val episodes = mutableListOf<RuleEpisode>()
            for (node in epNodes) {
                val href = evalHref(node, "self::node()").ifBlank { rawHrefOf(node) }
                if (href.isBlank()) continue
                var name = evalText(node, "self::node()").replace(Regex("\\s+"), "")
                if (name.isBlank()) name = "第${episodes.size + 1}集"
                episodes.add(RuleEpisode(name, normalizeEpisodeUrl(rule.baseURL, href)))
            }
            if (episodes.isNotEmpty()) {
                roads.add(Road("播放线路${roads.size + 1}", episodes))
            }
        }
        if (roads.isEmpty()) throw RuleException("未解析到播放线路")
        return roads
    }

    // ---------- API 规则 ----------

    private fun apiSearch(rule: RuleConfig, keyword: String): List<RuleSearchItem> {
        val cfg = rule.searchApi ?: throw RuleException("缺少 searchApiConfig")
        val vars = mapOf<String, Any?>("keyword" to keyword)
        val raw = executeApiRequest(cfg.request, rule, vars)
        val document = decodeJson(raw)
        val nodes = RestrictedJsonPath.read(document, cfg.listPath)
        val items = mutableListOf<RuleSearchItem>()
        for (node in nodes) {
            val name = stringValue(RestrictedJsonPath.readFirst(node, cfg.namePath))
            val source = stringValue(RestrictedJsonPath.readFirst(node, cfg.sourcePath))
            if (name.isEmpty() || source.isEmpty()) continue
            val src = if (cfg.sourceTemplate.isEmpty()) {
                source
            } else {
                cfg.sourceTemplate.replace("@source", TextCodec.encodeComponent(source))
            }
            items.add(RuleSearchItem(name, src))
        }
        return items
    }

    private fun apiChapters(rule: RuleConfig, source: String): List<Road> {
        val cfg = rule.chapterApi ?: throw RuleException("缺少 chapterApiConfig")
        val raw = executeApiRequest(cfg.request, rule, mapOf<String, Any?>("source" to source))
        val document = decodeJson(raw)
        val rootVars = mutableMapOf<String, Any?>("source" to source)
        for ((key, path) in cfg.variables) {
            val value = RestrictedJsonPath.readFirst(document, path)
                ?: throw RuleException("章节响应变量 $key 未匹配到值: $path")
            rootVars[key] = value
        }
        val roads = if (cfg.format == "delimited") {
            parseDelimited(cfg, document, rootVars, rule.baseURL)
        } else {
            parseNested(cfg, document, rootVars, rule.baseURL)
        }
        if (roads.isEmpty()) throw RuleException("未解析到播放线路")
        return roads
    }

    private fun parseNested(
        cfg: ApiChapterConfig,
        document: Any?,
        rootVars: Map<String, Any?>,
        baseUrl: String,
    ): List<Road> {
        val hasRoads = cfg.roadsPath.isNotBlank()
        val roadNodes = if (hasRoads) {
            RestrictedJsonPath.read(document, cfg.roadsPath)
        } else {
            listOf(document)
        }
        val roads = mutableListOf<Road>()
        for ((roadIndex, roadNode) in roadNodes.withIndex()) {
            val roadName = if (hasRoads && cfg.roadNamePath.isNotBlank()) {
                stringValue(RestrictedJsonPath.readFirst(roadNode, cfg.roadNamePath))
            } else ""
            val episodeNodes = RestrictedJsonPath.read(roadNode, cfg.episodesPath)
            val episodes = mutableListOf<RuleEpisode>()
            for ((episodeIndex, epNode) in episodeNodes.withIndex()) {
                val epName = stringValue(RestrictedJsonPath.readFirst(epNode, cfg.episodeNamePath))
                val rawUrl = if (cfg.episodeUrlPath.isBlank()) "" else {
                    stringValue(RestrictedJsonPath.readFirst(epNode, cfg.episodeUrlPath))
                }
                val pageUrl = resolveEpisodeUrl(
                    cfg, rootVars, rawUrl, roadIndex, episodeIndex, baseUrl
                )
                if (pageUrl.isEmpty()) continue
                episodes.add(
                    RuleEpisode(epName.ifEmpty { "第${episodeIndex + 1}集" }, pageUrl)
                )
            }
            if (episodes.isNotEmpty()) {
                roads.add(Road(roadName.ifEmpty { "播放线路${roads.size + 1}" }, episodes))
            }
        }
        return roads
    }

    private fun parseDelimited(
        cfg: ApiChapterConfig,
        document: Any?,
        rootVars: Map<String, Any?>,
        baseUrl: String,
    ): List<Road> {
        val namesValue = stringValue(RestrictedJsonPath.readFirst(document, cfg.roadNamesPath))
        val episodesValue = stringValue(RestrictedJsonPath.readFirst(document, cfg.roadEpisodesPath))
        if (episodesValue.isEmpty()) return emptyList()
        val roadNames = namesValue.split(cfg.roadSeparator)
        val roadGroups = episodesValue.split(cfg.roadSeparator)
        val roads = mutableListOf<Road>()
        for ((roadIndex, group) in roadGroups.withIndex()) {
            val episodes = mutableListOf<RuleEpisode>()
            for ((episodeIndex, entryRaw) in group.split(cfg.episodeSeparator).withIndex()) {
                val entry = entryRaw.trim()
                if (entry.isEmpty()) continue
                val sepIndex = entry.indexOf(cfg.fieldSeparator)
                if (sepIndex < 0) continue
                val name = entry.substring(0, sepIndex).trim()
                val rawUrl = entry.substring(sepIndex + cfg.fieldSeparator.length).trim()
                val pageUrl = resolveEpisodeUrl(cfg, rootVars, rawUrl, roadIndex, episodeIndex, baseUrl)
                if (pageUrl.isEmpty()) continue
                episodes.add(RuleEpisode(name.ifEmpty { "第${episodeIndex + 1}集" }, pageUrl))
            }
            if (episodes.isNotEmpty()) {
                val configured = roadNames.getOrNull(roadIndex)?.trim().orEmpty()
                roads.add(Road(configured.ifEmpty { "播放线路${roads.size + 1}" }, episodes))
            }
        }
        return roads
    }

    private fun resolveEpisodeUrl(
        cfg: ApiChapterConfig,
        rootVars: Map<String, Any?>,
        rawUrl: String,
        roadIndex: Int,
        episodeIndex: Int,
        baseUrl: String,
    ): String {
        val page = cfg.episodePage ?: return normalizeEpisodeUrl(baseUrl, rawUrl)
        if (page.url.isBlank()) throw RuleException("播放页地址模板不能为空")
        val vars = mutableMapOf<String, Any?>()
        vars.putAll(rootVars)
        vars["episodeUrl"] = rawUrl
        vars["roadIndex"] = roadIndex
        vars["roadNumber"] = roadIndex + 1
        vars["episodeIndex"] = episodeIndex
        vars["episodeNumber"] = episodeIndex + 1
        val path = Template.render(page.url, vars, encode = true)
        val uri = try {
            URI(path)
        } catch (e: Exception) {
            throw RuleException("剧集页面 URL 无效: $path")
        }
        val merged = LinkedHashMap<String, String>()
        parseQueryInto(uri.rawQuery, merged)
        for ((k, v) in page.query) {
            merged[Template.render(k, vars)] = Template.renderValue(v, vars)?.toString() ?: ""
        }
        val finalUrl = if (merged.isEmpty()) path else "$path?${encodeQuery(merged)}"
        return normalizeEpisodeUrl(baseUrl, finalUrl)
    }

    private fun executeApiRequest(
        cfg: ApiRequestConfig,
        rule: RuleConfig,
        vars: Map<String, Any?>,
    ): String {
        val method = cfg.method.uppercase()
        if (method != "GET" && method != "POST") throw RuleException("仅支持 GET/POST")
        val renderedUrl = Template.render(cfg.url.trim(), vars, encode = true)
        if (renderedUrl.isBlank()) throw RuleException("API 请求 URL 不能为空")
        val builder = renderedUrl.toHttpUrlOrNull()?.newBuilder()
            ?: throw RuleException("API 请求 URL 无效: $renderedUrl")
        for ((k, v) in cfg.query) {
            val name = Template.render(k, vars)
            val value = Template.renderValue(v, vars)?.toString() ?: ""
            builder.addQueryParameter(name, value)
        }
        val headers = baseHeaders(rule)
        for ((k, v) in cfg.headers) {
            headers[Template.render(k, vars)] = Template.renderValue(v, vars)?.toString() ?: ""
        }
        val url = builder.build().toString()
        if (method == "GET") return Http.get(url, headers)
        return when (cfg.bodyType) {
            "json" -> {
                headers["Content-Type"] = "application/json"
                val rendered = Template.renderValue(cfg.body, vars)
                val body = when (rendered) {
                    is JSONObject -> rendered.toString()
                    is JSONArray -> rendered.toString()
                    null -> "{}"
                    else -> rendered.toString()
                }
                Http.postRaw(url, body, "application/json; charset=utf-8", headers)
            }
            "form" -> {
                headers["Content-Type"] = "application/x-www-form-urlencoded"
                val form = LinkedHashMap<String, String>()
                val body = Template.renderValue(cfg.body, vars)
                if (body is JSONObject) {
                    for (k in body.keys()) form[k] = body.opt(k)?.toString() ?: ""
                }
                Http.postForm(url, form, headers)
            }
            else -> Http.postRaw(url, "", null, headers)
        }
    }

    // ---------- 通用工具 ----------

    private fun baseHeaders(rule: RuleConfig): MutableMap<String, String> {
        val headers = LinkedHashMap<String, String>()
        headers["Accept-Language"] = "zh-CN,zh;q=0.9,ja;q=0.8"
        val ref = rule.referer.ifBlank { rule.baseURL }
        if (ref.isNotBlank()) headers["Referer"] = if (ref.endsWith("/")) ref else "$ref/"
        headers["User-Agent"] = rule.userAgent.ifBlank { DEFAULT_UA }
        return headers
    }

    internal fun relativeExpr(expr: String): String {
        val trimmed = expr.trim()
        return if (trimmed.startsWith("//")) ".$trimmed" else trimmed
    }

    internal fun evalNodes(context: Node, expr: String): List<Node> {
        if (expr.isBlank()) return emptyList()
        val xpath = XPathFactory.newInstance().newXPath()
        val result = xpath.evaluate(expr, context, XPathConstants.NODESET) as? NodeList
            ?: return emptyList()
        val nodes = ArrayList<Node>(result.length)
        for (i in 0 until result.length) {
            result.item(i)?.let { nodes.add(it) }
        }
        return nodes
    }

    internal fun evalText(context: Node, expr: String): String {
        if (expr.isBlank()) return ""
        val nodes = evalNodes(context, expr)
        val node = nodes.firstOrNull() ?: return ""
        return textOf(node).trim()
    }

    internal fun evalHref(context: Node, expr: String): String {
        if (expr.isBlank()) return ""
        val nodes = evalNodes(context, expr)
        val node = nodes.firstOrNull() ?: return ""
        return rawHrefOf(node)
    }

    internal fun textOf(node: Node): String {
        return if (node.nodeType == Node.ATTRIBUTE_NODE) {
            node.nodeValue.orEmpty()
        } else {
            node.textContent.orEmpty()
        }
    }

    internal fun rawHrefOf(node: Node): String {
        if (node.nodeType == Node.ATTRIBUTE_NODE) return node.nodeValue?.trim().orEmpty()
        val element = node as? Element ?: return ""
        return element.getAttribute("href").trim()
    }

    private fun decodeJson(raw: String): Any? {
        return try {
            JSONTokener(raw).nextValue()
        } catch (e: Exception) {
            throw RuleException("API 响应不是有效 JSON")
        }
    }

    private fun stringValue(value: Any?): String {
        return when (value) {
            null -> ""
            is String -> value.trim()
            is JSONObject, is JSONArray -> value.toString()
            else -> value.toString().trim()
        }
    }

    private fun parseQueryInto(rawQuery: String?, target: MutableMap<String, String>) {
        if (rawQuery.isNullOrBlank()) return
        for (pair in rawQuery.split("&")) {
            val idx = pair.indexOf('=')
            val key = if (idx >= 0) pair.substring(0, idx) else pair
            val value = if (idx >= 0) pair.substring(idx + 1) else ""
            target[TextCodec.decodeComponent(key)] = TextCodec.decodeComponent(value)
        }
    }

    private fun encodeQuery(params: Map<String, String>): String {
        return params.entries.joinToString("&") { (k, v) ->
            "${TextCodec.encodeComponent(k)}=${TextCodec.encodeComponent(v)}"
        }
    }

    fun normalizeEpisodeUrl(baseUrl: String, raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        val rawUri = try {
            URI(trimmed)
        } catch (_: Exception) {
            null
        }
        val baseUri = try {
            URI(baseUrl.trim())
        } catch (_: Exception) {
            null
        }
        val hasValidBase = baseUri != null && baseUri.scheme != null && !baseUri.host.isNullOrEmpty()
        var resolved: URI? = when {
            rawUri != null && rawUri.scheme != null && !rawUri.host.isNullOrEmpty() -> rawUri
            hasValidBase -> try {
                baseUri!!.resolve(trimmed)
            } catch (_: Exception) {
                null
            }
            else -> null
        }
        if (resolved == null || resolved.host.isNullOrEmpty()) return trimmed
        if (hasValidBase && isHttp(baseUri!!.scheme) && isHttp(resolved.scheme) &&
            resolved.scheme != baseUri.scheme && resolved.host == baseUri.host &&
            resolved.port == baseUri.port
        ) {
            resolved = URI(
                baseUri.scheme, resolved.userInfo, resolved.host, resolved.port,
                resolved.path, resolved.query.takeIf { !it.isNullOrEmpty() }, resolved.fragment.takeIf { !it.isNullOrEmpty() }
            )
        }
        return try {
            val query = resolved.query?.takeIf { it.isNotEmpty() }
            val fragment = resolved.fragment?.takeIf { it.isNotEmpty() }
            URI(resolved.scheme, resolved.userInfo, resolved.host, resolved.port, resolved.path, query, fragment).toString()
        } catch (_: Exception) {
            resolved.toString()
        }
    }

    private fun isHttp(scheme: String?): Boolean = scheme == "http" || scheme == "https"
}

internal object Template {
    private val regex = Regex("(?<![A-Za-z0-9_])@([A-Za-z_][A-Za-z0-9_]*)")
    private val exactRegex = Regex("^@([A-Za-z_][A-Za-z0-9_]*)$")

    fun render(template: String, vars: Map<String, Any?>, encode: Boolean = false): String {
        return regex.replace(template) { m ->
            val name = m.groupValues[1]
            if (!vars.containsKey(name)) throw RuleException("缺少模板变量 @$name")
            val value = vars[name]?.toString() ?: ""
            if (encode) TextCodec.encodeComponent(value) else value
        }
    }

    fun renderValue(value: Any?, vars: Map<String, Any?>, encode: Boolean = false): Any? {
        return when (value) {
            is String -> {
                val exact = exactRegex.matchEntire(value)
                if (exact != null) {
                    val name = exact.groupValues[1]
                    if (!vars.containsKey(name)) throw RuleException("缺少模板变量 @$name")
                    vars[name]
                } else {
                    render(value, vars, encode)
                }
            }
            is JSONArray -> {
                val out = JSONArray()
                for (i in 0 until value.length()) out.put(renderValue(value.opt(i), vars, encode))
                out
            }
            is JSONObject -> {
                val out = JSONObject()
                for (key in value.keys()) {
                    out.put(render(key, vars, encode), renderValue(value.opt(key), vars, encode))
                }
                out
            }
            else -> value
        }
    }
}
