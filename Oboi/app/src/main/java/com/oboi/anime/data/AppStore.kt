package com.oboi.anime.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONArray
import org.json.JSONObject

data class RuleUpdateResult(
    val updated: Int,
    val total: Int,
    val source: String,
    val error: String? = null,
)

data class RuleStat(
    val success: Int = 0,
    val fail: Int = 0,
    val lastSuccessAt: Long = 0,
)

object AppStore {
    private var sp: SharedPreferences? = null
    private var appContext: Context? = null
    private var initialized = false

    val favorites = MutableStateFlow<List<AnimeItem>>(emptyList())
    val history = MutableStateFlow<List<HistoryEntry>>(emptyList())
    val rules = MutableStateFlow<List<RuleConfig>>(emptyList())
    val disabledRules = MutableStateFlow<Set<String>>(emptySet())
    val repoUrl = MutableStateFlow("")
    val preferredQuality = MutableStateFlow("auto")
    val preferredSpeed = MutableStateFlow(1.0f)
    val danmakuEnabled = MutableStateFlow(true)
    val dandanAppId = MutableStateFlow("")
    val dandanSecret = MutableStateFlow("")
    val searchHistory = MutableStateFlow<List<String>>(emptyList())
    val autoNext = MutableStateFlow(true)
    val imageProxy = MutableStateFlow("")
    val ruleStats = MutableStateFlow<Map<String, RuleStat>>(emptyMap())
    val onboarded = MutableStateFlow(false)
    val dataSaver = MutableStateFlow(false)

    private val cache = HashMap<Int, AnimeItem>()

    @Synchronized
    fun init(context: Context) {
        if (initialized) return
        val app = context.applicationContext
        appContext = app
        val prefs = app.getSharedPreferences("oboi_store", Context.MODE_PRIVATE)
        sp = prefs
        loadFavorites(prefs)
        loadHistory(prefs)
        repoUrl.value = prefs.getString("repo_url", "").orEmpty()
        preferredQuality.value = prefs.getString("pref_quality", "auto") ?: "auto"
        preferredSpeed.value = prefs.getFloat("pref_speed", 1.0f)
        danmakuEnabled.value = prefs.getBoolean("danmaku_enabled", true)
        dandanAppId.value = prefs.getString("dandan_app_id", "").orEmpty()
        dandanSecret.value = prefs.getString("dandan_secret", "").orEmpty()
        autoNext.value = prefs.getBoolean("auto_next", true)
        imageProxy.value = prefs.getString("image_proxy", "").orEmpty()
        onboarded.value = prefs.getBoolean("onboarded", false)
        dataSaver.value = prefs.getBoolean("data_saver", false)
        loadSearchHistory(prefs)
        loadRuleStats(prefs)
        BangumiCache.init(app)
        loadRules(app, prefs)
        initialized = true
    }

    private fun requirePrefs(): SharedPreferences {
        return sp ?: throw IllegalStateException("AppStore 未初始化")
    }

    // ---------- 番剧缓存 ----------

    fun cacheAnime(item: AnimeItem) {
        if (item.id != 0) cache[item.id] = item
    }

    fun cachedAnime(id: Int): AnimeItem? = cache[id]

    // ---------- 追番 ----------

    private fun loadFavorites(prefs: SharedPreferences) {
        try {
            val arr = JSONArray(prefs.getString("favorites_json", "[]"))
            val list = mutableListOf<AnimeItem>()
            for (i in 0 until arr.length()) {
                arr.optJSONObject(i)?.let { list.add(AnimeItem.fromJson(it)) }
            }
            favorites.value = list
        } catch (_: Exception) {
            favorites.value = emptyList()
        }
    }

    private fun persistFavorites() {
        val arr = JSONArray()
        favorites.value.forEach { arr.put(it.toJson()) }
        requirePrefs().edit().putString("favorites_json", arr.toString()).apply()
    }

    fun isFavorite(id: Int): Boolean = favorites.value.any { it.id == id }

    fun toggleFavorite(item: AnimeItem) {
        val list = favorites.value.toMutableList()
        val idx = list.indexOfFirst { it.id == item.id }
        if (idx >= 0) list.removeAt(idx) else list.add(0, item)
        favorites.value = list
        persistFavorites()
    }

    // ---------- 历史 ----------

    private fun loadHistory(prefs: SharedPreferences) {
        try {
            val arr = JSONArray(prefs.getString("history_json", "[]"))
            val list = mutableListOf<HistoryEntry>()
            for (i in 0 until arr.length()) {
                arr.optJSONObject(i)?.let { list.add(HistoryEntry.fromJson(it)) }
            }
            history.value = list
        } catch (_: Exception) {
            history.value = emptyList()
        }
    }

    private fun persistHistory() {
        val arr = JSONArray()
        history.value.forEach { arr.put(it.toJson()) }
        requirePrefs().edit().putString("history_json", arr.toString()).apply()
    }

    fun upsertHistory(entry: HistoryEntry) {
        val list = history.value
            .filterNot { it.subjectId == entry.subjectId && it.ruleName == entry.ruleName }
            .toMutableList()
        list.add(0, entry)
        history.value = list.take(100)
        persistHistory()
    }

    fun removeHistory(entry: HistoryEntry) {
        history.value = history.value.filterNot {
            it.subjectId == entry.subjectId && it.ruleName == entry.ruleName && it.episodeUrl == entry.episodeUrl
        }
        persistHistory()
    }

    fun clearHistory() {
        history.value = emptyList()
        persistHistory()
    }

    // ---------- 规则 ----------

    private fun compareVersion(a: String, b: String): Int {
        val pa = a.split('.').mapNotNull { it.trim().toIntOrNull() }
        val pb = b.split('.').mapNotNull { it.trim().toIntOrNull() }
        val n = maxOf(pa.size, pb.size)
        for (i in 0 until n) {
            val x = pa.getOrElse(i) { 0 }
            val y = pb.getOrElse(i) { 0 }
            if (x != y) return x - y
        }
        return 0
    }

    private fun loadRules(app: Context, prefs: SharedPreferences) {
        val merged = LinkedHashMap<String, RuleConfig>()
        try {
            val arr = JSONArray(prefs.getString("rules_json", "[]"))
            for (i in 0 until arr.length()) {
                val raw = arr.optString(i)
                runCatching { RuleConfig.fromJson(raw) }.getOrNull()?.let { merged[it.name] = it }
            }
        } catch (_: Exception) {
        }
        // 内置规则：首次启动时写入，版本更高时覆盖
        try {
            val assets = app.assets
            val files = assets.list("rules") ?: emptyArray()
            for (file in files) {
                if (!file.endsWith(".json") || file == "index.json") continue
                val raw = assets.open("rules/$file").bufferedReader().use { it.readText() }
                val rule = runCatching { RuleConfig.fromJson(raw) }.getOrNull() ?: continue
                val existing = merged[rule.name]
                if (existing == null || compareVersion(rule.version, existing.version) > 0) {
                    merged[rule.name] = rule
                }
            }
        } catch (_: Exception) {
        }
        rules.value = merged.values.sortedBy { it.name.lowercase() }
        disabledRules.value = prefs.getStringSet("disabled_rules", emptySet()) ?: emptySet()
        persistRules()
    }

    private fun persistRules() {
        val arr = JSONArray()
        rules.value.forEach { arr.put(it.raw) }
        requirePrefs().edit().putString("rules_json", arr.toString()).apply()
    }

    fun toggleRule(name: String) {
        val set = disabledRules.value.toMutableSet()
        if (set.contains(name)) set.remove(name) else set.add(name)
        disabledRules.value = set
        requirePrefs().edit().putStringSet("disabled_rules", set).apply()
    }

    fun isRuleEnabled(name: String): Boolean = !disabledRules.value.contains(name)

    fun enabledRules(): List<RuleConfig> = rules.value.filter { !disabledRules.value.contains(it.name) }

    fun saveRule(raw: String): Boolean {
        val rule = runCatching { RuleConfig.fromJson(raw) }.getOrNull() ?: return false
        if (rule.name.isBlank()) return false
        val list = rules.value.toMutableList()
        val idx = list.indexOfFirst { it.name == rule.name }
        if (idx >= 0) list[idx] = rule else list.add(rule)
        rules.value = list.sortedBy { it.name.lowercase() }
        persistRules()
        return true
    }

    fun deleteRule(name: String) {
        rules.value = rules.value.filterNot { it.name == name }
        persistRules()
    }

    fun setRepoUrl(url: String) {
        repoUrl.value = url
        requirePrefs().edit().putString("repo_url", url).apply()
    }

    suspend fun refreshRules(): RuleUpdateResult {
        val repos = RuleRepository.buildRepoList(repoUrl.value)
        val found = RuleRepository.fetchCatalog(repos)
            ?: return RuleUpdateResult(0, 0, "", "规则仓库无法访问，请检查网络")
        val (base, catalog) = found
        val current = rules.value.associateBy { it.name }
        val additions = mutableListOf<RuleConfig>()
        for (item in catalog) {
            val existing = current[item.name]
            if (existing != null && compareVersion(item.version, existing.version) <= 0) continue
            val raw = try {
                RuleRepository.fetchRule(base, item.name)
            } catch (_: Exception) {
                continue
            }
            val rule = runCatching { RuleConfig.fromJson(raw) }.getOrNull() ?: continue
            if (rule.deprecated) continue
            additions.add(rule)
        }
        if (additions.isNotEmpty()) {
            val merged = rules.value.associateBy { it.name }.toMutableMap()
            additions.forEach { merged[it.name] = it }
            rules.value = merged.values.sortedBy { it.name.lowercase() }
            persistRules()
        }
        return RuleUpdateResult(additions.size, catalog.size, base)
    }

    suspend fun installRuleByName(name: String): Boolean {
        val repos = RuleRepository.buildRepoList(repoUrl.value)
        for (base in repos) {
            try {
                val raw = RuleRepository.fetchRule(base, name)
                if (saveRule(raw)) return true
            } catch (_: Exception) {
            }
        }
        return false
    }

    // ---------- 设置 ----------

    fun setPreferredQuality(value: String) {
        preferredQuality.value = value
        requirePrefs().edit().putString("pref_quality", value).apply()
    }

    fun setPreferredSpeed(value: Float) {
        preferredSpeed.value = value
        requirePrefs().edit().putFloat("pref_speed", value).apply()
    }

    fun setDanmakuEnabled(value: Boolean) {
        danmakuEnabled.value = value
        requirePrefs().edit().putBoolean("danmaku_enabled", value).apply()
    }

    fun setDandanCredentials(appId: String, secret: String) {
        val id = appId.trim()
        val key = secret.trim()
        dandanAppId.value = id
        dandanSecret.value = key
        requirePrefs().edit()
            .putString("dandan_app_id", id)
            .putString("dandan_secret", key)
            .apply()
    }

    // ---------- 搜索历史 ----------

    private fun loadSearchHistory(prefs: SharedPreferences) {
        val list = mutableListOf<String>()
        try {
            val arr = JSONArray(prefs.getString("search_history", "[]"))
            for (i in 0 until arr.length()) {
                val q = arr.optString(i)
                if (q.isNotBlank()) list.add(q)
            }
        } catch (_: Exception) {
        }
        searchHistory.value = list.take(12)
    }

    private fun persistSearchHistory() {
        val arr = JSONArray()
        searchHistory.value.forEach { arr.put(it) }
        requirePrefs().edit().putString("search_history", arr.toString()).apply()
    }

    fun addSearchHistory(query: String) {
        val q = query.trim()
        if (q.isEmpty()) return
        val list = searchHistory.value.filterNot { it == q }.toMutableList()
        list.add(0, q)
        searchHistory.value = list.take(12)
        persistSearchHistory()
    }

    fun removeSearchHistory(query: String) {
        searchHistory.value = searchHistory.value.filterNot { it == query }
        persistSearchHistory()
    }

    fun clearSearchHistory() {
        searchHistory.value = emptyList()
        persistSearchHistory()
    }

    // ---------- 播放 / 图片设置 ----------

    fun setAutoNext(value: Boolean) {
        autoNext.value = value
        requirePrefs().edit().putBoolean("auto_next", value).apply()
    }

    fun setImageProxy(value: String) {
        val trimmed = value.trim()
        imageProxy.value = trimmed
        requirePrefs().edit().putString("image_proxy", trimmed).apply()
    }

    fun setOnboarded() {
        onboarded.value = true
        requirePrefs().edit().putBoolean("onboarded", true).apply()
    }

    fun setDataSaver(on: Boolean) {
        dataSaver.value = on
        requirePrefs().edit().putBoolean("data_saver", on).apply()
    }

    // ---------- 规则统计与图片线路学习 ----------

    private fun loadRuleStats(prefs: SharedPreferences) {
        val map = HashMap<String, RuleStat>()
        try {
            val obj = JSONObject(prefs.getString("rule_stats", "{}") ?: "{}")
            for (key in obj.keys()) {
                val e = obj.optJSONObject(key) ?: continue
                map[key] = RuleStat(e.optInt("s", 0), e.optInt("f", 0), e.optLong("t", 0))
            }
        } catch (_: Exception) {
        }
        ruleStats.value = map
    }

    private fun persistRuleStats() {
        val obj = JSONObject()
        ruleStats.value.forEach { (k, v) ->
            obj.put(k, JSONObject().apply {
                put("s", v.success)
                put("f", v.fail)
                put("t", v.lastSuccessAt)
            })
        }
        requirePrefs().edit().putString("rule_stats", obj.toString()).apply()
    }

    fun recordRuleResult(name: String, ok: Boolean) {
        val map = ruleStats.value.toMutableMap()
        val old = map[name] ?: RuleStat()
        map[name] = if (ok) {
            old.copy(success = old.success + 1, lastSuccessAt = System.currentTimeMillis())
        } else {
            old.copy(fail = old.fail + 1)
        }
        ruleStats.value = map
        persistRuleStats()
    }

    fun imageRouteFor(host: String): String? = try {
        requirePrefs().getString("img_route_$host", null)
    } catch (_: Exception) {
        null
    }

    fun setImageRoute(host: String, kindId: String) {
        try {
            requirePrefs().edit().putString("img_route_$host", kindId).apply()
        } catch (_: Exception) {
        }
    }

    // 图片线路近期失败记录（进程内存，10 分钟过期；加载频繁不走持久化）
    private val imageRouteFails = HashMap<String, Long>()

    @Synchronized
    fun markImageRouteFail(host: String, kindId: String) {
        imageRouteFails["$host|$kindId"] = System.currentTimeMillis()
    }

    @Synchronized
    fun clearImageRouteFail(host: String, kindId: String) {
        imageRouteFails.remove("$host|$kindId")
    }

    @Synchronized
    fun imageRouteRecentFail(host: String, kindId: String): Boolean {
        val at = imageRouteFails["$host|$kindId"] ?: return false
        if (System.currentTimeMillis() - at > IMAGE_ROUTE_FAIL_TTL_MS) {
            imageRouteFails.remove("$host|$kindId")
            return false
        }
        return true
    }

    private const val IMAGE_ROUTE_FAIL_TTL_MS = 10 * 60 * 1000L
}

object PlayerLaunch {
    var current: PlaybackData? = null
}
