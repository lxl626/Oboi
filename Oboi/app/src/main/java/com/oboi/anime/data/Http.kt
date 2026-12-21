package com.oboi.anime.data

import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

object Http {
    private val jsonType = "application/json; charset=utf-8".toMediaType()

    val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(12, TimeUnit.SECONDS)
        .callTimeout(25, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    // 用于多线路回退探测的快超时客户端（共享连接池）
    private val fastClient: OkHttpClient by lazy {
        client.newBuilder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .writeTimeout(8, TimeUnit.SECONDS)
            .callTimeout(14, TimeUnit.SECONDS)
            .build()
    }

    fun get(url: String, headers: Map<String, String> = emptyMap()): String {
        return getWithClient(client, url, headers)
    }

    private fun getWithClient(client: OkHttpClient, url: String, headers: Map<String, String>): String {
        val builder = Request.Builder().url(url).header("Accept-Language", "zh-CN,zh;q=0.9,ja;q=0.8")
        headers.forEach { (k, v) -> builder.header(k, v) }
        client.newCall(builder.build()).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
            return body
        }
    }

    /** 按顺序尝试多个地址，返回第一个成功响应 */
    fun getFirst(urls: List<String>, headers: Map<String, String> = emptyMap()): String {
        var lastError: Exception? = null
        for (url in urls) {
            try {
                return getWithClient(fastClient, url, headers)
            } catch (e: Exception) {
                lastError = e
            }
        }
        throw lastError ?: IllegalStateException("没有可访问的地址")
    }

    fun postJsonFirst(urls: List<String>, json: String, headers: Map<String, String> = emptyMap()): String {
        var lastError: Exception? = null
        for (url in urls) {
            try {
                return postJsonWithClient(fastClient, url, json, headers)
            } catch (e: Exception) {
                lastError = e
            }
        }
        throw lastError ?: IllegalStateException("没有可访问的地址")
    }

    private fun postJsonWithClient(client: OkHttpClient, url: String, json: String, headers: Map<String, String>): String {
        val builder = Request.Builder().url(url).post(json.toRequestBody(jsonType))
        headers.forEach { (k, v) -> builder.header(k, v) }
        client.newCall(builder.build()).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
            return body
        }
    }

    fun getWithStatus(url: String, headers: Map<String, String> = emptyMap()): Pair<Int, String> {
        val builder = Request.Builder().url(url).header("Accept-Language", "zh-CN,zh;q=0.9,ja;q=0.8")
        headers.forEach { (k, v) -> builder.header(k, v) }
        client.newCall(builder.build()).execute().use { resp ->
            return resp.code to resp.body?.string().orEmpty()
        }
    }

    fun postJson(url: String, json: String, headers: Map<String, String> = emptyMap()): String {
        val builder = Request.Builder().url(url).post(json.toRequestBody(jsonType))
        headers.forEach { (k, v) -> builder.header(k, v) }
        client.newCall(builder.build()).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
            return body
        }
    }

    fun postRaw(url: String, body: String, contentType: String?, headers: Map<String, String> = emptyMap()): String {
        val type = contentType?.toMediaType() ?: "text/plain; charset=utf-8".toMediaType()
        val builder = Request.Builder().url(url).post(body.toRequestBody(type))
        headers.forEach { (k, v) -> builder.header(k, v) }
        client.newCall(builder.build()).execute().use { resp ->
            val text = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
            return text
        }
    }

    fun postForm(url: String, form: Map<String, String>, headers: Map<String, String> = emptyMap()): String {
        val fb = FormBody.Builder()
        form.forEach { (k, v) -> fb.add(k, v) }
        val builder = Request.Builder().url(url).post(fb.build())
        headers.forEach { (k, v) -> builder.header(k, v) }
        client.newCall(builder.build()).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
            return body
        }
    }
}
