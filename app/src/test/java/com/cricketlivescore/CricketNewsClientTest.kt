package com.cricketlivescore

import com.cricketlivescore.data.api.ApiError
import com.cricketlivescore.data.api.ApiResult
import com.cricketlivescore.data.api.CricketNewsClient
import com.cricketlivescore.data.api.RssFeedSource
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class CricketNewsClientTest {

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
    fun fetchNews_mergesDeduplicatesAndHandlesPartialFailure() = runTest {
        val googleXml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <rss version="2.0">
              <channel>
                <item>
                  <title>India clinch thrilling T20I win over Australia - Cricbuzz</title>
                  <link>https://news.google.com/articles/1</link>
                  <pubDate>Thu, 31 Dec 2026 16:00:00 +0000</pubDate>
                  <source url="https://cricbuzz.com">Cricbuzz</source>
                </item>
                <item>
                  <title>Adelaide Strikers &amp; Melbourne Stars preview - ESPN</title>
                  <link>https://news.google.com/articles/2</link>
                  <pubDate>Thu, 31 Dec 2026 15:00:00 +0000</pubDate>
                </item>
              </channel>
            </rss>
        """.trimIndent()

        val espnXml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <rss version="2.0">
              <channel>
                <item>
                  <title>BBL showdown: Stars aim to bounce back</title>
                  <link>https://www.espncricinfo.com/story/bbl-showdown</link>
                  <pubDate>Thu, 31 Dec 2026 17:00:00 +0000</pubDate>
                </item>
              </channel>
            </rss>
        """.trimIndent()

        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse = when (request.path) {
                "/google" -> MockResponse().setResponseCode(200).setBody(googleXml)
                "/espn" -> MockResponse().setResponseCode(200).setBody(espnXml)
                else -> MockResponse().setResponseCode(404)
            }
        }

        val sources = listOf(
            RssFeedSource("Google News", server.url("/google").toString()),
            RssFeedSource("ESPNcricinfo", server.url("/espn").toString())
        )
        val client = CricketNewsClient(sources = sources, cacheTtlMillis = 60_000L)

        val result = client.fetchNews(forceRefresh = true)
        assertTrue(result is ApiResult.Success)
        val feed = (result as ApiResult.Success).value
        assertEquals(3, feed.articles.size)
        assertEquals(2, feed.loadedSources.size)
        assertTrue(feed.failedSources.isEmpty())

        assertEquals("BBL showdown: Stars aim to bounce back", feed.articles[0].title)
        assertEquals("ESPNcricinfo", feed.articles[0].sourceName)
        assertEquals("India clinch thrilling T20I win over Australia", feed.articles[1].title)
        assertEquals("Cricbuzz", feed.articles[1].sourceName)
        assertEquals("Adelaide Strikers & Melbourne Stars preview", feed.articles[2].title)

        val cachedResult = client.fetchNews(forceRefresh = false)
        assertTrue((cachedResult as ApiResult.Success).value.fromCache)
        assertEquals(2, server.requestCount)
    }

    @Test
    fun fetchNews_whenOneFeedFails_returnsOtherFeedWithFailedList() = runTest {
        val validXml = """
            <rss version="2.0"><channel>
              <item>
                <title>Test match set for pink ball thriller</title>
                <link>https://www.espncricinfo.com/story/pink-ball</link>
                <pubDate>Thu, 31 Dec 2026 14:00:00 +0000</pubDate>
              </item>
            </channel></rss>
        """.trimIndent()

        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse = when (request.path) {
                "/fail" -> MockResponse().setResponseCode(500)
                "/ok" -> MockResponse().setResponseCode(200).setBody(validXml)
                else -> MockResponse().setResponseCode(404)
            }
        }

        val client = CricketNewsClient(
            sources = listOf(
                RssFeedSource("Google News", server.url("/fail").toString()),
                RssFeedSource("ESPNcricinfo", server.url("/ok").toString())
            )
        )

        val result = client.fetchNews(forceRefresh = true)
        assertTrue(result is ApiResult.Success)
        val feed = (result as ApiResult.Success).value
        assertEquals(1, feed.articles.size)
        assertEquals(listOf("Google News"), feed.failedSources)
        assertEquals(listOf("ESPNcricinfo"), feed.loadedSources)
    }

    @Test
    fun fetchNews_whenAllFeedsFail_returnsNetworkError() = runTest {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse =
                MockResponse().setResponseCode(503)
        }

        val client = CricketNewsClient(
            sources = listOf(
                RssFeedSource("Google News", server.url("/f1").toString()),
                RssFeedSource("ESPNcricinfo", server.url("/f2").toString())
            )
        )

        val result = client.fetchNews(forceRefresh = true)
        assertTrue(result is ApiResult.Error)
        assertTrue((result as ApiResult.Error).error is ApiError.NetworkError)
    }
}
