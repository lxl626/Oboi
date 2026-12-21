package com.oboi.anime.util

import android.content.Context
import coil.ImageLoader
import coil.decode.DataSource
import coil.decode.ImageSource
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.fetch.SourceResult
import coil.key.Keyer
import coil.request.Options
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import com.oboi.anime.data.AppStore
import java.io.IOException
import java.net.URI
import java.util.concurrent.TimeUnit

class MultiRouteImageFetcher(
    private val data: RemoteImage,
    private val context: Context,
) : Fetcher {

    override suspend fun fetch(): FetchResult {
        val candidates = ImageUrls.candidatesWithKind(data.url)
        require(candidates.isNotEmpty()) { "图片地址为空" }
        return withContext(Dispatchers.IO) {
            var lastError: Exception? = null
            val host = runCatching { URI(data.url).host }.getOrNull().orEmpty()
            for (candidate in candidates) {
                var resp: Response? = null
                try {
                    val request = Request.Builder()
                        .url(candidate.url)
                        .header("User-Agent", IMAGE_UA)
                        .header("Referer", "https://bgm.tv/")
                        .header("Accept", "image/avif,image/webp,image/apng,image/*,*/*;q=0.8")
                        .build()
                    resp = client.newCall(request).execute()
                    if (!resp.isSuccessful) throw IOException("HTTP ${resp.code}")
                    val body = resp.body ?: throw IOException("空响应体")
                    val mime = body.contentType()?.toString()
                    if (mime != null && !mime.startsWith("image/", ignoreCase = true)) {
                        throw IOException("非图片响应: $mime")
                    }
                    val source = body.source()
                    if (!source.request(64)) throw IOException("图片内容为空")
                    if (host.isNotEmpty()) {
                        AppStore.setImageRoute(host, candidate.kind.id)
                        AppStore.clearImageRouteFail(host, candidate.kind.id)
                    }
                    // 成功路径把流所有权交给 Coil，解码完成后由 Coil 关闭 ImageSource；此处关闭会导致 Coil 读到已关闭的流
                    return@withContext SourceResult(
                        source = ImageSource(source, context),
                        mimeType = mime,
                        dataSource = DataSource.NETWORK,
                    )
                } catch (e: Exception) {
                    resp?.close()
                    if (host.isNotEmpty()) AppStore.markImageRouteFail(host, candidate.kind.id)
                    lastError = e
                }
            }
            throw IOException("图片加载失败", lastError)
        }
    }

    class Factory(private val context: Context) : Fetcher.Factory<RemoteImage> {
        override fun create(data: RemoteImage, options: Options, imageLoader: ImageLoader): Fetcher =
            MultiRouteImageFetcher(data, context)
    }

    companion object {
        const val IMAGE_UA =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"

        private val client: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .connectTimeout(4, TimeUnit.SECONDS)
                .readTimeout(8, TimeUnit.SECONDS)
                .callTimeout(10, TimeUnit.SECONDS)
                .followRedirects(true)
                .retryOnConnectionFailure(true)
                .build()
        }
    }
}

class RemoteImageKeyer : Keyer<RemoteImage> {
    override fun key(data: RemoteImage, options: Options): String = "remote:" + data.url
}
