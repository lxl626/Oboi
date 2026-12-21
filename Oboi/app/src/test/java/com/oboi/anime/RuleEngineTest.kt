package com.oboi.anime

import com.oboi.anime.data.BangumiApi
import com.oboi.anime.data.RestrictedJsonPath
import com.oboi.anime.data.RuleConfig
import com.oboi.anime.data.RuleEngine
import com.oboi.anime.data.Template
import com.oboi.anime.util.ImageUrls
import com.oboi.anime.util.MediaUtil
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate

class RuleEngineTest {

    @Test
    fun jsonPathReadsKeysIndexesAndWildcards() {
        val doc = JSONObject(
            """{"data":[{"name":"A","id":1},{"name":"B","id":2}],"nested":{"x":[{"u":"http://a"}]}}"""
        )
        val list = RestrictedJsonPath.read(doc, "$.data[*]")
        assertEquals(2, list.size)
        assertEquals("A", RestrictedJsonPath.readFirst(list[0], "$.name"))
        assertEquals(1, RestrictedJsonPath.readFirst(list[0], "$.id"))
        assertEquals("http://a", RestrictedJsonPath.readFirst(doc, "$.nested.x[0].u"))
        assertEquals(2, RestrictedJsonPath.read(doc, "$.data[*].id").size)
        assertEquals(1, RestrictedJsonPath.read(doc, "$['data'][0]['id']").first())
        assertEquals("B", RestrictedJsonPath.readFirst(doc, "$.data[1].name"))
    }

    @Test
    fun templateRendersAndEncodes() {
        val out = Template.render(
            "https://x/@source-@episodeNumber.html",
            mapOf("source" to "a b", "episodeNumber" to 3),
            encode = true,
        )
        assertEquals("https://x/a%20b-3.html", out)
        assertEquals("测试", Template.renderValue("@keyword", mapOf("keyword" to "测试")))
    }

    @Test
    fun normalizeEpisodeUrlHandlesRelativeAndScheme() {
        assertEquals(
            "https://site.com/a/b.html",
            RuleEngine.normalizeEpisodeUrl("https://site.com/", "/a/b.html"),
        )
        assertEquals(
            "https://site.com/x",
            RuleEngine.normalizeEpisodeUrl("https://site.com/", "http://site.com/x"),
        )
        assertEquals(
            "https://site.com/a/b",
            RuleEngine.normalizeEpisodeUrl("https://site.com/dir/page", "../a/b"),
        )
        assertEquals("", RuleEngine.normalizeEpisodeUrl("https://site.com/", "   "))
    }

    @Test
    fun xpathRuleSearchAndChaptersEndToEnd() {
        MockWebServer().use { server ->
            server.enqueue(
                MockResponse().setBody(
                    """
                    <html><body>
                      <div class="item">
                        <div class="thumb"></div>
                        <div class="info"><h5><a href="/v/1">进击的巨人</a></h5></div>
                      </div>
                      <div class="item">
                        <div class="thumb"></div>
                        <div class="info"><h5><a href="/v/2">鬼灭之刃</a></h5></div>
                      </div>
                    </body></html>
                    """.trimIndent()
                )
            )
            server.enqueue(
                MockResponse().setBody(
                    """
                    <html><body>
                      <div class="roads">
                        <div class="road"><ul><li><a href="/p/1">第1集</a></li><li><a href="/p/2">第2集</a></li></ul></div>
                        <div class="road"><ul><li><a href="/p/3">第1集</a></li></ul></div>
                      </div>
                    </body></html>
                    """.trimIndent()
                )
            )
            server.start()
            val base = server.url("/").toString()
            val rule = RuleConfig.fromJson(
                """
                {
                  "api":"5","type":"anime","name":"mock","version":"1.0",
                  "baseURL":"$base","searchURL":"${base}search?q=@keyword",
                  "searchList":"//div[@class='item']",
                  "searchName":"//div[2]/h5/a",
                  "searchResult":"//div[2]/h5/a",
                  "chapterRoads":"//div[@class='roads']/div[@class='road']",
                  "chapterResult":"//ul/li/a"
                }
                """.trimIndent()
            )
            val results = RuleEngine.search(rule, "巨人 测试")
            assertEquals(2, results.size)
            assertEquals("进击的巨人", results[0].name)
            assertEquals("/v/1", results[0].source)
            assertEquals("鬼灭之刃", results[1].name)

            val searchRequest = server.takeRequest()
            assertEquals("/search?q=%E5%B7%A8%E4%BA%BA%20%E6%B5%8B%E8%AF%95", searchRequest.path)

            val roads = RuleEngine.chapters(rule, results[0].source)
            assertEquals(2, roads.size)
            assertEquals("播放线路1", roads[0].name)
            assertEquals(2, roads[0].episodes.size)
            assertEquals("第1集", roads[0].episodes[0].name)
            assertTrue(roads[0].episodes[0].url, roads[0].episodes[0].url.endsWith("/p/1"))
            assertEquals(1, roads[1].episodes.size)
            server.takeRequest()
        }
    }

    @Test
    fun apiRuleSearchAndDelimitedChaptersEndToEnd() {
        val dollar = "$"
        val sep3 = "$$$"
        MockWebServer().use { server ->
            server.enqueue(MockResponse().setBody("""{"list":[{"name":"番剧A","id":"42"},{"name":"番剧B","id":"43"}]}"""))
            server.enqueue(
                MockResponse().setBody(
                    """{"data":{"vod_play_from":"线路一${sep3}线路二","vod_play_url":"第1集${dollar}id-1-1#第2集${dollar}id-1-2${sep3}第1集${dollar}id-2-1"}}"""
                )
            )
            server.start()
            val base = server.url("/").toString()
            val rule = RuleConfig.fromJson(
                """
                {
                  "api":"10","type":"anime","name":"apimock","version":"1.0","baseURL":"$base",
                  "searchMode":"api","chapterMode":"api","searchURL":"",
                  "searchApiConfig":{
                    "request":{"method":"GET","url":"${base}search","query":{"wd":"@keyword"}},
                    "listPath":"$.list[*]","namePath":"$.name","sourcePath":"$.id"
                  },
                  "chapterApiConfig":{
                    "request":{"method":"GET","url":"${base}detail","query":{"id":"@source"}},
                    "format":"delimited",
                    "roadNamesPath":"$.data.vod_play_from","roadEpisodesPath":"$.data.vod_play_url",
                    "roadSeparator":"$sep3","episodeSeparator":"#","fieldSeparator":"$dollar",
                    "episodePage":{"url":"${base}play","query":{"id":"@source","ep":"@episodeUrl"}}
                  }
                }
                """.trimIndent()
            )
            val items = RuleEngine.search(rule, "番剧")
            assertEquals(2, items.size)
            assertEquals("42", items[0].source)
            assertEquals("番剧A", items[0].name)
            assertEquals("/search?wd=%E7%95%AA%E5%89%A7", server.takeRequest().path)

            val roads = RuleEngine.chapters(rule, "42")
            assertEquals(2, roads.size)
            assertEquals("线路一", roads[0].name)
            assertEquals(2, roads[0].episodes.size)
            assertEquals("第1集", roads[0].episodes[0].name)
            assertTrue(roads[0].episodes[0].url, roads[0].episodes[0].url.contains("/play?id=42&ep=id-1-1"))
            assertEquals("线路二", roads[1].name)
            assertEquals(1, roads[1].episodes.size)
            assertEquals("/detail?id=42", server.takeRequest().path)
        }
    }

    @Test
    fun apiRulePostSearchAndNestedChaptersEndToEnd() {
        MockWebServer().use { server ->
            server.enqueue(MockResponse().setBody("""{"data":[{"name_cn":"番剧A","id":42}]}"""))
            server.enqueue(
                MockResponse().setBody(
                    """{"roads":[{"name":"主线","eps":[{"name":"01","url":"/watch/1"},{"name":"02","url":"/watch/2"}]},{"name":"副线","eps":[{"name":"01","url":"/watch/3"}]}]}"""
                )
            )
            server.start()
            val base = server.url("/").toString()
            val rule = RuleConfig.fromJson(
                """
                {
                  "api":"10","type":"anime","name":"nestedmock","version":"1.0","baseURL":"$base",
                  "searchMode":"api","chapterMode":"api","searchURL":"",
                  "searchApiConfig":{
                    "request":{
                      "method":"POST","url":"${base}post","headers":{"Content-Type":"application/json"},
                      "bodyType":"json","body":{"keyword":"@keyword","filter":{"type":[2]}}
                    },
                    "listPath":"$.data[*]","namePath":"$.name_cn","sourcePath":"$.id"
                  },
                  "chapterApiConfig":{
                    "request":{"method":"GET","url":"${base}nested","query":{"id":"@source"}},
                    "format":"nested","roadsPath":"$.roads[*]","roadNamePath":"$.name",
                    "episodesPath":"$.eps[*]","episodeNamePath":"$.name","episodeUrlPath":"$.url"
                  }
                }
                """.trimIndent()
            )
            val items = RuleEngine.search(rule, "番剧")
            assertEquals(1, items.size)
            assertEquals("42", items[0].source)
            val postRequest = server.takeRequest()
            assertEquals("POST", postRequest.method)
            assertEquals("/post", postRequest.path)
            assertTrue(postRequest.body.readUtf8().contains("\"keyword\":\"番剧\""))

            val roads = RuleEngine.chapters(rule, "42")
            assertEquals(2, roads.size)
            assertEquals("主线", roads[0].name)
            assertEquals(2, roads[0].episodes.size)
            assertEquals("02", roads[0].episodes[1].name)
            assertTrue(roads[0].episodes[1].url, roads[0].episodes[1].url.endsWith("/watch/2"))
            assertEquals("副线", roads[1].name)
            assertEquals("/nested?id=42", server.takeRequest().path)
        }
    }

    @Test
    fun bundledRulesAllParse() {
        val dir = File("src/main/assets/rules")
        assertTrue("rules dir missing: " + dir.absolutePath, dir.isDirectory)
        val files = dir.listFiles { file -> file.name.endsWith(".json") && file.name != "index.json" } ?: emptyArray()
        assertEquals(14, files.size)
        files.forEach { file ->
            val rule = RuleConfig.fromJson(file.readText())
            assertTrue("empty name in ${file.name}", rule.name.isNotBlank())
            assertTrue("empty baseURL in ${file.name}", rule.baseURL.isNotBlank())
            if (rule.searchMode == "api") assertNotNull("missing searchApiConfig in ${file.name}", rule.searchApi)
            if (rule.chapterMode == "api") assertNotNull("missing chapterApiConfig in ${file.name}", rule.chapterApi)
        }
    }

    @Test
    fun mediaUtilDecodesAndParsesPlaylists() {
        assertEquals(
            "https://cdn.com/index.m3u8?token=1",
            MediaUtil.decodeVideoSource("https://a.com/play?url=https%3A%2F%2Fcdn.com%2Findex.m3u8%3Ftoken%3D1"),
        )
        assertEquals("https://cdn.com/a.m3u8", MediaUtil.decodeVideoSource("https://cdn.com/a.m3u8"))
        assertTrue(MediaUtil.isDirectMedia("https://cdn.com/v.mp4?x=1"))

        val master = """
            #EXTM3U
            #EXT-X-STREAM-INF:BANDWIDTH=800000,RESOLUTION=640x360
            360p/index.m3u8
            #EXT-X-STREAM-INF:BANDWIDTH=8000000,RESOLUTION=3840x2160
            4k/index.m3u8
            #EXT-X-STREAM-INF:BANDWIDTH=2800000,RESOLUTION=1280x720
            720p/index.m3u8
        """.trimIndent()
        assertTrue(MediaUtil.isMasterPlaylist(master))
        val variants = MediaUtil.parseMasterPlaylist(master, "https://cdn.com/master/index.m3u8")
        assertEquals(3, variants.size)
        assertEquals("4K", variants[0].label)
        assertEquals("https://cdn.com/master/4k/index.m3u8", variants[0].url)
        assertEquals("720P", variants[1].label)
        assertEquals("360P", variants[2].label)

        val playlist = "#EXTM3U\n#EXT-X-KEY:METHOD=AES-128,URI=\"key.bin\"\n#EXTINF:10,\nseg/1.ts\n"
        val absolute = MediaUtil.absolutizePlaylist(playlist, "https://cdn.com/hls/index.m3u8")
        assertTrue(absolute, absolute.contains("URI=\"https://cdn.com/hls/key.bin\""))
        assertTrue(absolute, absolute.contains("https://cdn.com/hls/seg/1.ts"))

        assertEquals("01:05", MediaUtil.formatTime(65_000))
        assertEquals("1:01:05", MediaUtil.formatTime(3_665_000))
    }

    @Test
    fun seasonRangeIsQuarterBased() {
        val range = BangumiApi.currentSeasonRange(LocalDate.of(2026, 12, 21))
        assertEquals("2026-10-01" to "2026-12-31", range)
        val range2 = BangumiApi.currentSeasonRange(LocalDate.of(2026, 1, 5))
        assertEquals("2026-01-01" to "2026-03-31", range2)
    }

    @Test
    fun liveMirrorPopularAndCalendarParse() {
        val popular = try {
            runBlocking { BangumiApi.fetchPopular() }
        } catch (_: Exception) {
            emptyList()
        }
        assumeTrue("mirror unreachable in this environment", popular.isNotEmpty())
        assertTrue(popular.first().id > 0)
        assertTrue(popular.first().coverUrl.startsWith("http"))
        assertTrue(popular.first().title.isNotBlank())

        val calendar = try {
            runBlocking { BangumiApi.fetchCalendar() }
        } catch (_: Exception) {
            emptyList()
        }
        assertEquals(7, calendar.size)
        assertTrue(calendar.sumOf { it.size } > 0)

        val range = BangumiApi.currentSeasonRange()
        val season = runBlocking { BangumiApi.fetchSeason(range.first, range.second) }
        assertEquals(7, season.size)
        assertTrue(season.sumOf { it.size } > 0)
    }

    @Test
    fun imageUrlCandidatesAddMirrorFallback() {
        val direct = "https://lain.bgm.tv/r/400/pic/cover/l/17/c7/554779_oPitO.jpg"
        val list = ImageUrls.candidates(direct)
        assertEquals(4, list.size)
        assertEquals("https://bgmimg.anibt.net/r/400/pic/cover/l/17/c7/554779_oPitO.jpg", list[0])
        assertTrue("direct missing: " + list.joinToString(), list.contains(direct))
        assertTrue("wsrv missing", list.any { it.startsWith("https://wsrv.nl/?url=") })
        assertTrue("weserv missing", list.any { it.startsWith("https://images.weserv.nl/?url=") })

        val api = "https://api.bgm.tv/v0/subjects/624923/image?type=large"
        val apiList = ImageUrls.candidates(api)
        assertTrue("bgmapi missing: " + apiList.joinToString(), apiList.contains("https://bgmapi.anibt.net/v0/subjects/624923/image?type=large"))
        assertEquals(1, ImageUrls.candidates("https://example.com/a.jpg").size)
        assertEquals(0, ImageUrls.candidates("  ").size)
    }

    @Test
    fun imageUrlCandidatesPreferThumbVariant() {
        // 原图路径：缩略图一套线路先行，原图兜底
        val origin = "https://lain.bgm.tv/pic/cover/l/17/c7/554779_oPitO.jpg"
        val list = ImageUrls.candidates(origin)
        assertEquals(8, list.size)
        assertEquals("https://bgmimg.anibt.net/r/400/pic/cover/l/17/c7/554779_oPitO.jpg", list[0])
        assertTrue("thumb direct missing", list.contains("https://lain.bgm.tv/r/400/pic/cover/l/17/c7/554779_oPitO.jpg"))
        assertTrue("origin fallback missing", list.contains(origin))
        // 已是缩略图的路径不重复加变体
        val thumb = "https://lain.bgm.tv/r/400/pic/cover/l/17/c7/554779_oPitO.jpg"
        assertEquals(4, ImageUrls.candidates(thumb).size)
        // 非 /pic/ 路径不加缩略变体
        val api = "https://api.bgm.tv/v0/subjects/624923/image?type=large"
        assertEquals(4, ImageUrls.candidates(api).size)
    }

    @Test
    fun ruleSearchCacheAvoidsDuplicateRequests() {
        MockWebServer().use { server ->
            server.enqueue(
                MockResponse().setBody(
                    """<div class="item"><div class="thumb"></div><div class="info"><h5><a href="/v/1">缓存番剧</a></h5></div></div>"""
                )
            )
            server.start()
            val base = server.url("/").toString()
            val rule = RuleConfig.fromJson(
                """
                {
                  "api":"5","type":"anime","name":"cachetest","version":"1.0","baseURL":"$base",
                  "searchURL":"${base}search?q=@keyword",
                  "searchList":"//div[@class='item']",
                  "searchName":"//div[2]/h5/a",
                  "searchResult":"//div[2]/h5/a"
                }
                """.trimIndent()
            )
            RuleEngine.clearCache()
            val first = RuleEngine.searchCached(rule, "缓存")
            val second = RuleEngine.searchCached(rule, "缓存")
            assertEquals(1, first.size)
            assertEquals(1, second.size)
            assertEquals(1, server.requestCount)
            server.takeRequest()
        }
    }
}
