package com.oboi.anime.data

import android.content.Context
import java.io.File

/** Bangumi 接口响应磁盘缓存：先用旧数据秒开，再静默刷新 */
object BangumiCache {
    private var dir: File? = null

    @Synchronized
    fun init(context: Context) {
        if (dir != null) return
        val d = File(context.applicationContext.cacheDir, "bangumi_cache")
        d.mkdirs()
        dir = d
    }

    private fun fileFor(key: String): File? {
        val base = dir ?: return null
        val safe = key.replace(Regex("[^A-Za-z0-9_.-]"), "_")
        return File(base, "$safe.json")
    }

    fun read(key: String): String? {
        return try {
            val file = fileFor(key) ?: return null
            if (!file.isFile || file.length() <= 0) return null
            file.readText()
        } catch (_: Exception) {
            null
        }
    }

    fun write(key: String, value: String) {
        try {
            val file = fileFor(key) ?: return
            file.writeText(value)
        } catch (_: Exception) {
        }
    }
}
