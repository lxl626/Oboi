package com.oboi.anime.data

import org.json.JSONArray
import org.json.JSONObject

data class ApiRequestConfig(
    val method: String = "GET",
    val url: String = "",
    val headers: Map<String, Any> = emptyMap(),
    val query: Map<String, Any> = emptyMap(),
    val bodyType: String = "none",
    val body: Any? = null,
)

data class ApiSearchConfig(
    val request: ApiRequestConfig = ApiRequestConfig(),
    val listPath: String = "\$.data[*]",
    val namePath: String = "\$.name",
    val sourcePath: String = "\$.url",
    val sourceTemplate: String = "",
)

data class ApiEpisodePageConfig(
    val url: String = "",
    val query: Map<String, Any> = emptyMap(),
)

data class ApiChapterConfig(
    val request: ApiRequestConfig = ApiRequestConfig(),
    val format: String = "nested",
    val roadsPath: String = "\$.data.roads[*]",
    val roadNamePath: String = "\$.name",
    val episodesPath: String = "\$.episodes[*]",
    val episodeNamePath: String = "\$.name",
    val episodeUrlPath: String = "\$.url",
    val roadNamesPath: String = "",
    val roadEpisodesPath: String = "",
    val roadSeparator: String = "\$$$",
    val episodeSeparator: String = "#",
    val fieldSeparator: String = "\$",
    val variables: Map<String, String> = emptyMap(),
    val episodePage: ApiEpisodePageConfig? = null,
)

data class AntiCrawlerConfig(
    val enabled: Boolean = false,
    val captchaType: Int = 1,
    val captchaImage: String = "",
    val captchaInput: String = "",
    val captchaButton: String = "",
    val captchaDetectType: Int = 1,
    val captchaDetectValue: String = "",
    val captchaScript: String = "",
)

data class RuleConfig(
    val raw: String,
    val api: String,
    val type: String,
    val name: String,
    val version: String,
    val multiSources: Boolean,
    val useWebview: Boolean,
    val useNativePlayer: Boolean,
    val usePost: Boolean,
    val useLegacyParser: Boolean,
    val adBlocker: Boolean,
    val userAgent: String,
    val baseURL: String,
    val searchURL: String,
    val searchList: String,
    val searchName: String,
    val searchResult: String,
    val chapterRoads: String,
    val chapterResult: String,
    val referer: String,
    val searchMode: String,
    val chapterMode: String,
    val searchApi: ApiSearchConfig?,
    val chapterApi: ApiChapterConfig?,
    val antiCrawler: AntiCrawlerConfig?,
    val deprecated: Boolean,
) {
    val host: String
        get() = try {
            java.net.URI(baseURL.trim()).host ?: baseURL
        } catch (_: Exception) {
            baseURL
        }

    companion object {
        fun fromJson(raw: String): RuleConfig {
            val o = JSONObject(raw)
            return RuleConfig(
                raw = raw,
                api = o.optString("api", "1"),
                type = o.optString("type", "anime"),
                name = o.optString("name"),
                version = o.optString("version"),
                multiSources = o.optBoolean("muliSources", true),
                useWebview = o.optBoolean("useWebview", true),
                useNativePlayer = o.optBoolean("useNativePlayer", true),
                usePost = o.optBoolean("usePost", false),
                useLegacyParser = o.optBoolean("useLegacyParser", false),
                adBlocker = o.optBoolean("adBlocker", false),
                userAgent = o.optString("userAgent", ""),
                baseURL = o.optString("baseURL", ""),
                searchURL = o.optString("searchURL", ""),
                searchList = o.optString("searchList", ""),
                searchName = o.optString("searchName", ""),
                searchResult = o.optString("searchResult", ""),
                chapterRoads = o.optString("chapterRoads", ""),
                chapterResult = o.optString("chapterResult", ""),
                referer = o.optString("referer", ""),
                searchMode = normalizeMode(o.optString("searchMode", "xpath")),
                chapterMode = normalizeMode(o.optString("chapterMode", "xpath")),
                searchApi = o.optJSONObject("searchApiConfig")?.let { parseSearchApi(it) },
                chapterApi = o.optJSONObject("chapterApiConfig")?.let { parseChapterApi(it) },
                antiCrawler = o.optJSONObject("antiCrawlerConfig")?.let { parseAntiCrawler(it) },
                deprecated = o.optBoolean("deprecated", false),
            )
        }

        private fun normalizeMode(value: String?): String = if (value == "api") "api" else "xpath"

        private fun parseRequest(o: JSONObject?): ApiRequestConfig {
            if (o == null) return ApiRequestConfig()
            return ApiRequestConfig(
                method = o.optString("method", "GET").uppercase(),
                url = o.optString("url", ""),
                headers = o.optJSONObject("headers").toStringMap(),
                query = o.optJSONObject("query").toStringMap(),
                bodyType = o.optString("bodyType", "none"),
                body = o.opt("body"),
            )
        }

        private fun parseSearchApi(o: JSONObject): ApiSearchConfig {
            return ApiSearchConfig(
                request = parseRequest(o.optJSONObject("request")),
                listPath = o.optString("listPath", "\$.data[*]"),
                namePath = o.optString("namePath", "\$.name"),
                sourcePath = o.optString("sourcePath", "\$.url"),
                sourceTemplate = o.optString("sourceTemplate", "").trim(),
            )
        }

        private fun parseChapterApi(o: JSONObject): ApiChapterConfig {
            val vars = mutableMapOf<String, String>()
            o.optJSONObject("variables")?.let { v ->
                for (key in v.keys()) vars[key] = v.optString(key)
            }
            val page = o.optJSONObject("episodePage")?.let { p ->
                ApiEpisodePageConfig(url = p.optString("url", ""), query = p.optJSONObject("query").toStringMap())
            }
            return ApiChapterConfig(
                request = parseRequest(o.optJSONObject("request")),
                format = if (o.optString("format") == "delimited") "delimited" else "nested",
                roadsPath = o.optString("roadsPath", "\$.data.roads[*]"),
                roadNamePath = o.optString("roadNamePath", "\$.name"),
                episodesPath = o.optString("episodesPath", "\$.episodes[*]"),
                episodeNamePath = o.optString("episodeNamePath", "\$.name"),
                episodeUrlPath = o.optString("episodeUrlPath", "\$.url"),
                roadNamesPath = o.optString("roadNamesPath", ""),
                roadEpisodesPath = o.optString("roadEpisodesPath", ""),
                roadSeparator = o.optString("roadSeparator", "\$$$"),
                episodeSeparator = o.optString("episodeSeparator", "#"),
                fieldSeparator = o.optString("fieldSeparator", "\$"),
                variables = vars,
                episodePage = page,
            )
        }

        private fun parseAntiCrawler(o: JSONObject): AntiCrawlerConfig {
            return AntiCrawlerConfig(
                enabled = o.optBoolean("enabled", false),
                captchaType = o.optInt("captchaType", 1),
                captchaImage = o.optString("captchaImage", ""),
                captchaInput = o.optString("captchaInput", ""),
                captchaButton = o.optString("captchaButton", ""),
                captchaDetectType = o.optInt("captchaDetectType", 1),
                captchaDetectValue = o.optString("captchaDetectValue", ""),
                captchaScript = o.optString("captchaScript", ""),
            )
        }

        private fun JSONObject?.toStringMap(): Map<String, Any> {
            if (this == null) return emptyMap()
            val map = mutableMapOf<String, Any>()
            for (key in keys()) {
                map[key] = opt(key) ?: ""
            }
            return map
        }
    }
}
