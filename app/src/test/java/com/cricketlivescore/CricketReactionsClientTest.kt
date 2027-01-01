package com.cricketlivescore

import com.cricketlivescore.data.api.ApiResult
import com.cricketlivescore.data.api.CricketReactionsClient
import com.cricketlivescore.data.api.ReactionRssSource
import com.cricketlivescore.data.model.ReactionPlatform
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class CricketReactionsClientTest {

    private lateinit var server: MockWebServer

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun fetchReactions_parsesMultiplePlatformsCachesAndHandlesPartialFailure() = runTest {
        val ytXml = """
            <rss version="2.0"><channel>
              <item>
                <title>Incredible final over six highlights - YouTube Sports</title>
                <link>https://www.youtube.com/watch?v=abc123</link>
                <pubDate>Fri, 01 Jan 2027 02:30:00 +0000</pubDate>
              </item>
            </channel></rss>
        """.trimIndent()
        val hotstarXml = """
            <rss version="2.0"><channel>
              <item>
                <title>Watch Ind vs Aus preview on JioHotstar - Hotstar</title>
                <link>https://www.hotstar.com/in/sports/cricket</link>
                <pubDate>Fri, 01 Jan 2027 03:00:00 +0000</pubDate>
              </item>
            </channel></rss>
        """.trimIndent()

        server.enqueue(MockResponse().setResponseCode(200).setBody(ytXml))
        server.enqueue(MockResponse().setResponseCode(500))
        server.enqueue(MockResponse().setResponseCode(200).setBody(hotstarXml))

        val client = CricketReactionsClient(
            sources = listOf(
                ReactionRssSource(ReactionPlatform.YOUTUBE, server.url("/yt").toString()),
                ReactionRssSource(ReactionPlatform.INSTAGRAM, server.url("/ig").toString()),
                ReactionRssSource(ReactionPlatform.HOTSTAR, server.url("/hs").toString())
            ),
            cacheTtlMillis = 60_000L
        )

        val result = client.fetchReactions(forceRefresh = true)
        assertTrue(result is ApiResult.Success)
        val feed = (result as ApiResult.Success).value
        assertEquals(2, feed.items.size)
        assertEquals(ReactionPlatform.HOTSTAR, feed.items[0].platform)
        assertEquals(ReactionPlatform.YOUTUBE, feed.items[1].platform)
        assertEquals("Incredible final over six highlights", feed.items[1].title)
        assertEquals(listOf(ReactionPlatform.INSTAGRAM), feed.failedPlatforms)

        // Cached second call makes zero extra requests
        val cached = client.fetchReactions(forceRefresh = false)
        assertTrue((cached as ApiResult.Success).value.fromCache)
        assertEquals(3, server.requestCount)
    }
}
