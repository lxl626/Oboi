package com.oboi.anime.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray

data class CatalogItem(
    val name: String,
    val version: String,
    val lastUpdate: Long,
    val antiCrawlerEnabled: Boolean,
    val author: String,
)

object RuleRepository {
    const val DEFAULT_REPO = "https://raw.gitcode.com/gh_mirrors/ka/KazumiRules/raw/main/"
    private val FALLBACK_REPOS = listOf(
        "https://raw.githubusercontent.com/Predidit/KazumiRules/main/",
        "https://fastly.jsdelivr.net/gh/Predidit/KazumiRules@main/",
    )
    private const val UA = "Oboi/1.0.0 (Android; anime client)"

    private fun headers() = mapOf("User-Agent" to UA, "Accept" to "application/json, text/plain, */*")

    fun normalizeRepo(input: String): String {
        var value = input.trim()
        if (value.isEmpty()) return ""
        if (!value.startsWith("http://") && !value.startsWith("https://")) value = "https://$value"
        if (value.endsWith("index.json")) value = value.removeSuffix("index.json")
        if (!value.endsWith("/")) value += "/"
        return value
    }

    fun buildRepoList(custom: String): List<String> {
        val list = mutableListOf<String>()
        val normalized = normalizeRepo(custom)
        if (normalized.isNotBlank()) list.add(normalized)
        list.add(DEFAULT_REPO)
        list.addAll(FALLBACK_REPOS)
        return list.distinct()
    }

    suspend fun fetchCatalog(repos: List<String>): Pair<String, List<CatalogItem>>? =
        withContext(Dispatchers.IO) {
            for (base in repos) {
                try {
                    val text = Http.get(base + "index.json", headers())
                    val arr = JSONArray(text)
                    val items = ArrayList<CatalogItem>()
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val name = o.optString("name").trim()
                        if (name.isEmpty()) continue
                        items.add(
                            CatalogItem(
                                name = name,
                                version = o.optString("version"),
                                lastUpdate = o.optLong("lastUpdate", 0),
                                antiCrawlerEnabled = o.optBoolean("antiCrawlerEnabled", false),
                                author = o.optString("author"),
                            )
                        )
                    }
                    if (items.isNotEmpty()) return@withContext base to items
                } catch (_: Exception) {
                }
            }
            null
        }

    suspend fun fetchRule(base: String, name: String): String = withContext(Dispatchers.IO) {
        Http.get(base + name + ".json", headers())
    }
}
