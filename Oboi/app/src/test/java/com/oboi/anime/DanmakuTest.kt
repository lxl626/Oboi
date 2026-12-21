package com.oboi.anime

import com.oboi.anime.data.DanmakuApi
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import java.security.MessageDigest
import java.util.Base64

class DanmakuTest {

    @Test
    fun signatureMatchesDandanplaySpec() {
        val appId = "abc"
        val secret = "xyz"
        val timestamp = 1700000000L
        val path = "/api/v2/comment/123"
        val expected = Base64.getEncoder().encodeToString(
            MessageDigest.getInstance("SHA-256")
                .digest((appId + timestamp + path + secret).toByteArray(Charsets.UTF_8))
        )
        assertEquals(expected, DanmakuApi.sign(appId, secret, timestamp, path))

        val headers = DanmakuApi.authHeaders(appId, secret, path, timestamp)
        assertEquals(appId, headers["X-AppId"])
        assertEquals("1700000000", headers["X-Timestamp"])
        assertEquals(expected, headers["X-Signature"])
        assertEquals("1", headers["X-Auth"])
        assertEquals(DanmakuApi.sign(appId, secret, timestamp, path), headers["X-Signature"])
    }

    @Test
    fun parseCommentsConvertsTimeModeAndColor() {
        val raw = """{"count":3,"comments":[
            {"cid":1,"p":"12.5,1,16777215,123","m":"前方高能"},
            {"cid":2,"p":"3,5,16711680,456","m":"顶部弹幕"},
            {"cid":3,"p":"0.5,4,255,789","m":"底部"},
            {"cid":4,"p":"bad,m","m":"忽略"},
            {"cid":5,"p":"1,1,0,0","m":""}
        ]}"""
        val list = DanmakuApi.parseComments(raw)
        assertEquals(3, list.size)
        assertEquals(500L, list[0].timeMs)
        assertEquals("底部", list[0].text)
        assertEquals(4, list[0].mode)
        assertEquals(0xFF0000FF.toInt(), list[0].color)
        assertEquals(3000L, list[1].timeMs)
        assertEquals(5, list[1].mode)
        assertEquals(0xFFFF0000.toInt(), list[1].color)
        assertEquals(12500L, list[2].timeMs)
        assertEquals("前方高能", list[2].text)
        assertEquals(0xFFFFFFFF.toInt(), list[2].color)
    }

    @Test
    fun parseEpisodesAndEpisodeNumber() {
        val eps = DanmakuApi.parseEpisodes(
            JSONObject(
                """{"episodes":[{"episodeId":101,"episodeTitle":"第1话","episodeNumber":1},{"episodeId":"102","episodeTitle":"","episodeNumber":"2"},{"episodeId":0}]}"""
            )
        )
        assertEquals(2, eps.size)
        assertEquals(101L, eps[0].episodeId)
        assertEquals(1, eps[0].number)
        assertEquals(102L, eps[1].episodeId)
        assertEquals(2, eps[1].number)
        assertEquals("第2集", eps[1].title)

        assertEquals(12, DanmakuApi.parseEpisodeNumber("第12集", 3))
        assertEquals(7, DanmakuApi.parseEpisodeNumber("EP07", 1))
        assertEquals(9, DanmakuApi.parseEpisodeNumber("特别篇", 8))
        assertEquals(1, DanmakuApi.parseEpisodeNumber(null, 0))
    }
}
