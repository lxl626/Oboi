package com.oboi.anime

import com.oboi.anime.data.Http
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Test

class HttpFallbackTest {

    @Test
    fun getFirstFallsBackToWorkingUrl() {
        MockWebServer().use { server ->
            server.enqueue(MockResponse().setBody("ok"))
            server.start()
            val good = server.url("/ok").toString()
            val body = Http.getFirst(listOf("http://127.0.0.1:1/unreachable", good))
            assertEquals("ok", body)
        }
    }

    @Test
    fun postJsonFirstFallsBack() {
        MockWebServer().use { server ->
            server.enqueue(MockResponse().setBody("""{"ok":true}"""))
            server.start()
            val good = server.url("/post").toString()
            val body = Http.postJsonFirst(listOf("http://127.0.0.1:1/x", good), """{"a":1}""")
            assertEquals("""{"ok":true}""", body)
        }
    }
}
