package com.cricketlivescore.data.api

import com.cricketlivescore.data.model.ReactionFeedResult
import com.cricketlivescore.data.model.ReactionItem
import com.cricketlivescore.data.model.ReactionPlatform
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
import java.util.Locale
import java.util.concurrent.TimeUnit
import javax.xml.parsers.DocumentBuilderFactory

data class ReactionRssSource(
    val platform: ReactionPlatform,
    val url: String
)

interface CricketReactionsRepository {
    suspend fun fetchReactions(forceRefresh: Boolean = false): ApiResult<ReactionFeedResult>
}

/**
 * Fetches key-less public RSS search feeds for viral cricket reactions, shorts, and previews
 * across YouTube, Instagram, X, and JioHotstar (no brittle HTML scraping).
 */
class CricketReactionsClient(
    private val sources: List<ReactionRssSource> = DEFAULT_SOURCES,
    private val httpClient: OkHttpClient = defaultHttpClient(),
    private val cacheTtlMillis: Long = DEFAULT_CACHE_TTL_MS,
    private val clockMillis: () -> Long = { System.currentTimeMillis() }
) : CricketReactionsRepository {

    private var cachedResult: ReactionFeedResult? = null
    private var cachedAtMillis: Long = 0L

    override suspend fun fetchReactions(forceRefresh: Boolean): ApiResult<ReactionFeedResult> =
        withContext(Dispatchers.IO) {
            val now = clockMillis()
            val cached = cachedResult
            if (!forceRefresh && cached != null && (now - cachedAtMillis) < cacheTtlMillis) {
                return@withContext ApiResult.Success(cached.copy(fromCache = true))
            }

            val outcomes = coroutineScope {
                sources.map { src ->
                    async { src to fetchSingleFeed(src) }
                }.map { it.await() }
            }

            val loaded = mutableListOf<ReactionPlatform>()
            val failed = mutableListOf<ReactionPlatform>()
            val collected = mutableListOf<ReactionItem>()

            outcomes.forEach { (src, list) ->
                if (list != null) {
                    loaded.add(src.platform)
                    collected.addAll(list)
                } else {
                    failed.add(src.platform)
                }
            }

            if (collected.isEmpty() && loaded.isEmpty()) {
                return@withContext ApiResult.Error(
                    ApiError.NetworkError(
                        "Unable to load social reactions right now. Use the platform shortcuts above or pull to retry."
                    )
                )
            }

            val deduped = collected
                .distinctBy { it.title.lowercase(Locale.US).replace(Regex("""[^a-z0-9]+"""), " ").trim().take(72) }
                .sortedByDescending { it.publishedAtMillis }
                .take(40)

            val result = ReactionFeedResult(
                items = deduped,
                loadedPlatforms = loaded,
                failedPlatforms = failed,
                fromCache = false
            )
            cachedResult = result
            cachedAtMillis = clockMillis()
            ApiResult.Success(result)
        }

    private fun fetchSingleFeed(source: ReactionRssSource): List<ReactionItem>? {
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
                parseReactionRssXml(xml, source.platform)
            }
        } catch (_: IOException) {
            null
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        const val DEFAULT_CACHE_TTL_MS = 5L * 60L * 1000L

        val DEFAULT_SOURCES = listOf(
            ReactionRssSource(
                platform = ReactionPlatform.YOUTUBE,
                url = "https://news.google.com/rss/search?q=cricket+shorts+OR+highlights+OR+reaction+youtube&hl=en-IN&gl=IN&ceid=IN:en"
            ),
            ReactionRssSource(
                platform = ReactionPlatform.INSTAGRAM,
                url = "https://news.google.com/rss/search?q=cricket+viral+instagram+reel&hl=en-IN&gl=IN&ceid=IN:en"
            ),
            ReactionRssSource(
                platform = ReactionPlatform.X,
                url = "https://news.google.com/rss/search?q=cricket+viral+reaction+twitter+OR+fans&hl=en-IN&gl=IN&ceid=IN:en"
            ),
            ReactionRssSource(
                platform = ReactionPlatform.HOTSTAR,
                url = "https://news.google.com/rss/search?q=cricket+JioHotstar+OR+Hotstar+preview+OR+highlights&hl=en-IN&gl=IN&ceid=IN:en"
            )
        )

        fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .callTimeout(15, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()

        fun parseReactionRssXml(xml: String, platform: ReactionPlatform): List<ReactionItem> {
            val factory = DocumentBuilderFactory.newInstance().apply {
                isNamespaceAware = false
                runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
                runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
                runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
                isExpandEntityReferences = false
            }
            val document = factory.newDocumentBuilder().parse(InputSource(StringReader(xml)))
            val nodes = document.getElementsByTagName("item")
            val items = mutableListOf<ReactionItem>()

            for (i in 0 until nodes.length) {
                val el = nodes.item(i) as? Element ?: continue
                val rawTitle = el.firstText("title").orEmpty().trim()
                val link = el.firstText("link").orEmpty().trim()
                val pubDate = el.firstText("pubDate").orEmpty().trim()
                val explicitSource = el.firstText("source")?.trim()?.takeIf { it.isNotEmpty() }

                if (rawTitle.isBlank() || link.isBlank()) continue
                if (!link.startsWith("https://") && !link.startsWith("http://")) continue

                val (cleanTitle, suffixSource) = splitGoogleSuffix(rawTitle)
                val publisher = decodeEntities(explicitSource ?: suffixSource ?: platform.label)

                items.add(
                    ReactionItem(
                        id = "${platform.name}_${link.hashCode()}_$i",
                        title = decodeEntities(cleanTitle),
                        link = link,
                        platform = platform,
                        publisherName = publisher,
                        publishedAtMillis = CricketNewsClient.parseRssDateMillis(pubDate),
                        rawPubDate = pubDate
                    )
                )
                if (items.size >= 12) break
            }
            return items
        }

        private fun Element.firstText(tagName: String): String? {
            val n = getElementsByTagName(tagName)
            return if (n.length > 0) n.item(0)?.textContent else null
        }

        private fun splitGoogleSuffix(rawTitle: String): Pair<String, String?> {
            val idx = rawTitle.lastIndexOf(" - ")
            if (idx > 12 && idx + 3 < rawTitle.length) {
                val headline = rawTitle.substring(0, idx).trim()
                val source = rawTitle.substring(idx + 3).trim()
                if (source.length in 2..40) return headline to source
            }
            return rawTitle to null
        }

        private fun decodeEntities(input: String): String = input
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&nbsp;", " ")
    }
}
