// Developed and designed by Dharam Karhana (Dk / dharamkarhana)
package com.cricketlivescore.data.api

import com.cricketlivescore.data.model.CricketMatch
import com.cricketlivescore.data.model.InningScore
import com.cricketlivescore.data.model.MatchFormat
import com.cricketlivescore.data.model.MatchLifecycle
import com.cricketlivescore.data.model.classifyMatchCategory
import com.cricketlivescore.data.model.detectWomenMatch
import com.cricketlivescore.data.model.sortMatchesSmartly
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.w3c.dom.Element
import org.xml.sax.InputSource
import java.io.IOException
import java.io.StringReader
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Zero-API-key lightweight live cricket scores fetcher using ESPNcricinfo's public RSS feed:
 * `https://www.espncricinfo.com/rss/livescores.xml`
 *
 * Used to offload casual 3x1 widget refreshes and keep live score previews working even when
 * both CricketData.org API keys reach their daily quota.
 */
class EspnLiveScoresRssClient(
    private val feedUrl: String = LIVE_SCORES_RSS_URL,
    private val httpClient: OkHttpClient = defaultHttpClient(),
    private val clockMillis: () -> Long = { System.currentTimeMillis() }
) {
    suspend fun fetchLiveScores(): ApiResult<List<CricketMatch>> = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(feedUrl)
            .get()
            .header("Accept", "application/rss+xml, application/xml, text/xml")
            .header("User-Agent", "CricketLiveScore/1.0 (Android)")
            .build()

        try {
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext ApiResult.Error(
                        ApiError.NetworkError("ESPNcricinfo RSS returned HTTP ${response.code}.")
                    )
                }
                val xml = response.body?.string().orEmpty()
                if (xml.isBlank()) {
                    return@withContext ApiResult.Error(
                        ApiError.ParseError("ESPNcricinfo live scores RSS feed was empty.")
                    )
                }
                val parsed = parseLiveScoresRssXml(xml = xml, nowMillis = clockMillis())
                ApiResult.Success(sortMatchesSmartly(parsed, clockMillis()))
            }
        } catch (_: IOException) {
            ApiResult.Error(
                ApiError.NetworkError("Unable to reach ESPNcricinfo live scores RSS feed.")
            )
        } catch (_: Exception) {
            ApiResult.Error(
                ApiError.ParseError("Unable to parse ESPNcricinfo live scores RSS feed.")
            )
        }
    }

    companion object {
        const val LIVE_SCORES_RSS_URL = "https://www.espncricinfo.com/rss/livescores.xml"

        fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .callTimeout(10, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()

        fun parseLiveScoresRssXml(
            xml: String,
            nowMillis: Long = System.currentTimeMillis()
        ): List<CricketMatch> {
            val factory = DocumentBuilderFactory.newInstance().apply {
                isNamespaceAware = false
                runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
                runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
                runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
                isExpandEntityReferences = false
            }
            val document = factory.newDocumentBuilder().parse(InputSource(StringReader(xml)))
            val items = document.getElementsByTagName("item")
            val matches = mutableListOf<CricketMatch>()

            val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            val isoFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            val todayDate = dateFormat.format(Date(nowMillis))
            val nowIso = isoFormat.format(Date(nowMillis))

            for (i in 0 until items.length) {
                val elem = items.item(i) as? Element ?: continue
                val title = elem.firstText("title").orEmpty().trim()
                if (title.isBlank()) continue
                val description = elem.firstText("description").orEmpty().trim()
                val guid = elem.firstText("guid").orEmpty().trim()
                val link = elem.firstText("link").orEmpty().trim()

                val match = parseTitleToMatch(
                    rawTitle = title,
                    rawDescription = description,
                    rawId = guid.ifBlank { link.ifBlank { "rss_${title.hashCode()}_$i" } },
                    dateStr = todayDate,
                    isoStr = nowIso
                )
                if (match != null) matches.add(match)
            }
            return matches
        }

        private fun parseTitleToMatch(
            rawTitle: String,
            rawDescription: String,
            rawId: String,
            dateStr: String,
            isoStr: String
        ): CricketMatch? {
            // Split ESPN RSS title like "India 276/4 * v Australia 275/5" or "England v South Africa"
            val sides = rawTitle.split(Regex("""\s+v(?:s\.?)?\s+""", RegexOption.IGNORE_CASE), limit = 2)
                .map { it.trim() }
                .filter { it.isNotEmpty() }
            if (sides.isEmpty()) return null

            val side1 = parseTeamSide(sides[0])
            val side2 = sides.getOrNull(1)?.let { parseTeamSide(it) }
            val teams = listOfNotNull(side1.name, side2?.name).filter { it.isNotBlank() }
            val innings = buildList {
                addAll(side1.innings)
                if (side2 != null) addAll(side2.innings)
            }

            val hasLiveStar = rawTitle.contains("*") || rawDescription.contains("*")
            val descLower = "$rawTitle $rawDescription".lowercase(Locale.US)
            val isMultiInningTest = rawTitle.contains("&") ||
                Regex("""\btest\b""").containsMatchIn(descLower) ||
                innings.size >= 3
            val format = when {
                isMultiInningTest -> MatchFormat.TEST
                descLower.contains("t20") || descLower.contains("big bash") ||
                    descLower.contains("bbl") || descLower.contains("ipl") ||
                    descLower.contains("psl") || descLower.contains("sa20") ||
                    descLower.contains("wpl") || descLower.contains("cpl") -> MatchFormat.T20I
                descLower.contains("odi") || descLower.contains("one-day") -> MatchFormat.ODI
                else -> MatchFormat.OTHER
            }

            val isResult = Regex("""\b(won|drawn|tied|abandoned|no result)\b""").containsMatchIn(descLower)
            val lifecycle = when {
                isResult -> MatchLifecycle.RESULT
                hasLiveStar || innings.isNotEmpty() -> MatchLifecycle.LIVE
                else -> MatchLifecycle.UPCOMING
            }

            val displayName = if (teams.size >= 2) "${teams[0]} vs ${teams[1]}" else rawTitle
            val statusText = when {
                rawDescription.isNotBlank() && rawDescription != rawTitle ->
                    rawDescription.replace("*", "").trim()
                lifecycle == MatchLifecycle.LIVE -> "Live • ESPNcricinfo RSS"
                lifecycle == MatchLifecycle.RESULT -> "Result • ESPNcricinfo RSS"
                else -> "Upcoming • ESPNcricinfo RSS"
            }

            return CricketMatch(
                id = "espn_rss_${rawId.hashCode().toUInt()}",
                name = displayName,
                format = format,
                rawMatchType = when (format) {
                    MatchFormat.TEST -> "test"
                    MatchFormat.ODI -> "odi"
                    MatchFormat.T20I -> "t20"
                    MatchFormat.OTHER -> "intl"
                },
                status = statusText,
                venue = "Live Feed (ESPNcricinfo RSS)",
                date = dateStr,
                dateTimeGmt = isoStr,
                seriesName = "ESPNcricinfo Live RSS",
                teams = teams,
                teamShortCodes = emptyMap(),
                innings = innings,
                lifecycle = lifecycle,
                category = classifyMatchCategory(displayName, "", format.badgeLabel, teams),
                isWomen = detectWomenMatch(displayName, rawDescription, format.badgeLabel, teams),
                sourceTag = "espn_rss"
            )
        }

        private data class ParsedSide(
            val name: String,
            val innings: List<InningScore>
        )

        private fun parseTeamSide(raw: String): ParsedSide {
            val cleaned = raw.replace("*", "").trim()
            // Match leading team name followed by first score token (e.g. "India 276/4 (45.2 ov)" or "India 320 & 145/3")
            val m = Regex("""^([A-Za-z][A-Za-z\s.'\-()]+?)\s+(\d+(?:/\d+)?(?:\s*\([\d.]+\s*(?:ov)?\))?(?:\s*&\s*\d+(?:/\d+)?(?:\s*\([\d.]+\s*(?:ov)?\))?)?)$""")
                .find(cleaned)
            if (m == null) {
                return ParsedSide(name = cleaned, innings = emptyList())
            }
            val teamName = m.groupValues[1].trim()
            val scoreStr = m.groupValues[2].trim()
            val parts = scoreStr.split("&").map { it.trim() }.filter { it.isNotEmpty() }
            val innPattern = Regex("""^(\d+)(?:/(\d+))?(?:\s*\(([\d.]+)\s*(?:ov)?\))?""")
            val innings = parts.mapIndexedNotNull { idx, part ->
                val im = innPattern.find(part) ?: return@mapIndexedNotNull null
                val r = im.groupValues[1].toIntOrNull() ?: return@mapIndexedNotNull null
                val w = im.groupValues[2].toIntOrNull() ?: 10
                val o = im.groupValues[3].toDoubleOrNull() ?: 0.0
                InningScore(runs = r, wickets = w, overs = o, inning = "$teamName Inning ${idx + 1}")
            }
            return ParsedSide(name = teamName, innings = innings)
        }

        private fun Element.firstText(tagName: String): String? {
            val nodes = getElementsByTagName(tagName)
            if (nodes.length == 0) return null
            return nodes.item(0)?.textContent
        }
    }
}
