package com.cricketlivescore.data.api

import com.cricketlivescore.data.model.NewsArticle
import com.cricketlivescore.data.model.NewsFeedResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.w3c.dom.Element
import org.xml.sax.InputSource
import java.io.IOException
import java.io.StringReader
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import javax.xml.parsers.DocumentBuilderFactory

data class RssFeedSource(
    val label: String,
    val url: String
)

interface CricketNewsRepository {
    suspend fun fetchNews(forceRefresh: Boolean = false): ApiResult<NewsFeedResult>
}

/**
 * Fetches and merges free, key-less cricket RSS feeds from Google News and ESPNcricinfo
 * using OkHttp and standard XML DOM parsing (works identically on Android and JVM unit tests).
 */
class CricketNewsClient(
    private val sources: List<RssFeedSource> = DEFAULT_SOURCES,
    private val httpClient: OkHttpClient = defaultHttpClient(),
    private val cacheTtlMillis: Long = DEFAULT_CACHE_TTL_MS,
    private val clockMillis: () -> Long = { System.currentTimeMillis() }
) : CricketNewsRepository {

    private var cachedResult: NewsFeedResult? = null
    private var cachedAtMillis: Long = 0L

    override suspend fun fetchNews(forceRefresh: Boolean): ApiResult<NewsFeedResult> =
        withContext(Dispatchers.IO) {
            val now = clockMillis()
            val cached = cachedResult
            if (!forceRefresh && cached != null && (now - cachedAtMillis) < cacheTtlMillis) {
                return@withContext ApiResult.Success(cached.copy(fromCache = true))
            }

            val outcomes = coroutineScope {
                sources.map { source ->
                    async {
                        source to fetchSingleFeed(source)
                    }
                }.map { it.await() }
            }

            val loaded = mutableListOf<String>()
            val failed = mutableListOf<String>()
            val allArticles = mutableListOf<NewsArticle>()

            outcomes.forEach { (source, articles) ->
                if (articles != null) {
                    loaded.add(source.label)
                    allArticles.addAll(articles)
                } else {
                    failed.add(source.label)
                }
            }

            if (allArticles.isEmpty() && loaded.isEmpty()) {
                return@withContext ApiResult.Error(
                    ApiError.NetworkError(
                        "Unable to load cricket news feeds right now. Check your connection and pull to retry."
                    )
                )
            }

            val deduped = allArticles
                .distinctBy { normalizeHeadlineKey(it.title) }
                .sortedByDescending { it.publishedAtMillis }
                .take(40)

            val result = NewsFeedResult(
                articles = deduped,
                loadedSources = loaded,
                failedSources = failed,
                fromCache = false
            )
            cachedResult = result
            cachedAtMillis = clockMillis()
            ApiResult.Success(result)
        }

    private fun fetchSingleFeed(source: RssFeedSource): List<NewsArticle>? {
        val request = Request.Builder()
            .url(source.url)
            .get()
            .header("Accept", "application/rss+xml, application/xml, text/xml")
            .header("User-Agent", "CricketLiveScore/1.0 (Android)")
            .build()

        return try {
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val xml = response.body?.string().orEmpty()
                if (xml.isBlank()) return null
                parseRssXml(xml, source.label)
            }
        } catch (_: IOException) {
            null
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        const val GOOGLE_NEWS_URL =
            "https://news.google.com/rss/search?q=cricket+match+score&hl=en-IN&gl=IN&ceid=IN:en"
        const val ESPNCRICINFO_URL =
            "https://www.espncricinfo.com/rss/content/story/feeds/0.xml"
        const val BBC_SPORT_CRICKET_URL =
            "https://feeds.bbci.co.uk/sport/cricket/rss.xml"
        const val DEFAULT_CACHE_TTL_MS = 5L * 60L * 1000L // 5 minutes

        val DEFAULT_SOURCES = listOf(
            RssFeedSource(label = "Google News", url = GOOGLE_NEWS_URL),
            RssFeedSource(label = "ESPNcricinfo", url = ESPNCRICINFO_URL),
            RssFeedSource(label = "BBC Sport", url = BBC_SPORT_CRICKET_URL)
        )

        fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .callTimeout(15, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()

        fun parseRssXml(xml: String, feedLabel: String): List<NewsArticle> {
            val factory = DocumentBuilderFactory.newInstance().apply {
                isNamespaceAware = false
                runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
                runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
                runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
                isExpandEntityReferences = false
            }
            val document = factory.newDocumentBuilder().parse(InputSource(StringReader(xml)))
            val items = document.getElementsByTagName("item")
            val articles = mutableListOf<NewsArticle>()

            for (i in 0 until items.length) {
                val element = items.item(i) as? Element ?: continue
                val rawTitle = element.firstText("title").orEmpty().trim()
                val link = element.firstText("link").orEmpty().trim()
                val rawPubDate = element.firstText("pubDate").orEmpty().trim()
                val explicitSource = element.firstText("source")?.trim()?.takeIf { it.isNotEmpty() }

                if (rawTitle.isBlank() || link.isBlank()) continue
                if (!link.startsWith("https://") && !link.startsWith("http://")) continue

                val (cleanTitle, suffixSource) = splitTitleAndSource(rawTitle, feedLabel)
                val sourceName = explicitSource ?: suffixSource ?: feedLabel
                val decodedTitle = decodeBasicHtmlEntities(cleanTitle)
                val decodedSource = decodeBasicHtmlEntities(sourceName)

                articles.add(
                    NewsArticle(
                        id = "${feedLabel}_${link.hashCode()}_${i}",
                        title = decodedTitle,
                        link = link,
                        sourceName = decodedSource,
                        feedLabel = feedLabel,
                        publishedAtMillis = parseRssDateMillis(rawPubDate),
                        rawPubDate = rawPubDate
                    )
                )
            }
            return articles
        }

        private fun Element.firstText(tagName: String): String? {
            val nodes = getElementsByTagName(tagName)
            if (nodes.length == 0) return null
            return nodes.item(0)?.textContent
        }

        private fun splitTitleAndSource(rawTitle: String, feedLabel: String): Pair<String, String?> {
            if (feedLabel == "Google News") {
                val idx = rawTitle.lastIndexOf(" - ")
                if (idx > 12 && idx + 3 < rawTitle.length) {
                    val headline = rawTitle.substring(0, idx).trim()
                    val source = rawTitle.substring(idx + 3).trim()
                    if (source.length in 2..40) {
                        return headline to source
                    }
                }
            }
            return rawTitle to null
        }

        private fun normalizeHeadlineKey(title: String): String {
            return title.lowercase(Locale.US)
                .replace(Regex("""[^a-z0-9]+"""), " ")
                .trim()
                .take(72)
        }

        private fun decodeBasicHtmlEntities(input: String): String {
            return input
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replace("&apos;", "'")
                .replace("&nbsp;", " ")
        }

        fun parseRssDateMillis(rawDate: String): Long {
            val clean = rawDate.trim()
            if (clean.isEmpty()) return 0L
            val patterns = listOf(
                "EEE, dd MMM yyyy HH:mm:ss Z",
                "EEE, d MMM yyyy HH:mm:ss Z",
                "EEE, dd MMM yyyy HH:mm:ss zzz",
                "EEE, d MMM yyyy HH:mm:ss zzz",
                "yyyy-MM-dd'T'HH:mm:ss'Z'",
                "yyyy-MM-dd'T'HH:mm:ssZ"
            )
            for (pattern in patterns) {
                val parsed = runCatching {
                    SimpleDateFormat(pattern, Locale.US).apply {
                        timeZone = TimeZone.getTimeZone("GMT")
                    }.parse(clean)?.time
                }.getOrNull()
                if (parsed != null) return parsed
            }
            return 0L
        }
    }
}
