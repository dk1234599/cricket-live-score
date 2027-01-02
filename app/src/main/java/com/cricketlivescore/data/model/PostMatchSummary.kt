// Developed and designed by Dharam Karhana (Dk / dharamkarhana)
package com.cricketlivescore.data.model

import java.net.URLEncoder
import java.util.Locale

data class PlayerAward(
    val name: String,
    val roleLabel: String,
    val statLine: String
)

data class MatchRecordItem(
    val label: String,
    val value: String,
    val sublabel: String
)

data class PresenterQuote(
    val speaker: String,
    val quote: String,
    val source: String
)

data class PostMatchSummary(
    val playerOfTheMatch: PlayerAward?,
    val playerOfTheSeries: PlayerAward?,
    val records: List<MatchRecordItem>,
    val quotes: List<PresenterQuote>,
    val presentationSearchUrl: String
)

/**
 * Auto-computes post-match awards, nifty statistical records, and presentation quotes
 * strictly from the archived scorecard + optional linked news RSS articles (0 extra API hits).
 */
fun computePostMatchSummary(
    match: CricketMatch,
    scorecard: MatchScorecard?,
    newsArticles: List<NewsArticle> = emptyList()
): PostMatchSummary {
    val allInnings = scorecard?.innings.orEmpty()
    val allBatting = allInnings.flatMap { inn -> inn.batting.map { inn.inning to it } }
    val allBowling = allInnings.flatMap { inn -> inn.bowling.map { inn.inning to it } }

    // 1. Player of the Match (with combined batting + bowling stats from scorecard)
    val potmAward = scorecard?.playerOfTheMatch?.takeIf { it.isNotBlank() }?.let { potmName ->
        PlayerAward(
            name = potmName,
            roleLabel = "Player of the Match",
            statLine = computePlayerMatchStatLine(potmName, allBatting, allBowling)
        )
    } ?: inferTopPerformer(allBatting, allBowling)

    // 2. Player of the Series (when returned by API)
    val potsAward = scorecard?.playerOfTheSeries?.takeIf { it.isNotBlank() }?.let { potsName ->
        PlayerAward(
            name = potsName,
            roleLabel = "Player of the Series",
            statLine = "Series Standout"
        )
    }

    // 3. Auto-computed match records & stats
    val records = buildList {
        // Highest score
        allBatting.maxByOrNull { it.second.runs }?.let { (inningName, row) ->
            if (row.runs > 0) {
                val star = if (row.isNotOut) "*" else ""
                add(
                    MatchRecordItem(
                        label = "Highest Score",
                        value = "${row.runs}$star (${row.balls})",
                        sublabel = "${row.name} • ${compactInningLabel(inningName)}"
                    )
                )
            }
        }

        // Best bowling figures (highest wickets, tie-broken by fewest runs conceded)
        allBowling
            .filter { it.second.wickets > 0 }
            .minWithOrNull(compareByDescending<Pair<String, BowlingRow>> { it.second.wickets }.thenBy { it.second.runs })
            ?.let { (inningName, row) ->
                add(
                    MatchRecordItem(
                        label = "Best Bowling",
                        value = "${row.wickets}/${row.runs} (${formatOvers(row.overs)})",
                        sublabel = "${row.name} • Econ ${String.format(Locale.US, "%.1f", row.economy)}"
                    )
                )
            }

        // Most sixes
        allBatting
            .filter { it.second.sixes > 0 }
            .maxByOrNull { it.second.sixes }
            ?.let { (_, row) ->
                add(
                    MatchRecordItem(
                        label = "Most Sixes",
                        value = "${row.sixes} six${if (row.sixes == 1) "" else "es"}",
                        sublabel = "${row.name} (${row.runs} off ${row.balls})"
                    )
                )
            }

        // Most fours
        allBatting
            .filter { it.second.fours > 0 }
            .maxByOrNull { it.second.fours }
            ?.let { (_, row) ->
                add(
                    MatchRecordItem(
                        label = "Most Fours",
                        value = "${row.fours} four${if (row.fours == 1) "" else "s"}",
                        sublabel = "${row.name} (${row.runs} off ${row.balls})"
                    )
                )
            }

        // Highest strike rate (prefer >= 10 balls faced)
        val srPool = allBatting.filter { it.second.balls >= 10 }.ifEmpty {
            allBatting.filter { it.second.balls > 0 && it.second.runs >= 10 }
        }
        srPool.maxByOrNull { it.second.strikeRate }?.let { (_, row) ->
            add(
                MatchRecordItem(
                    label = "Highest SR",
                    value = String.format(Locale.US, "%.1f", row.strikeRate),
                    sublabel = "${row.name} (${row.runs} off ${row.balls})"
                )
            )
        }

        // Biggest run-rate / scoring swing across innings
        val scoredInnings = allInnings.mapNotNull { inn ->
            val r = inn.totalRuns ?: inn.batting.sumOf { it.runs }.takeIf { it > 0 }
            val o = inn.totalOvers
            val rr = inn.runRate ?: if (r != null && o != null) calculateRunRate(r, o) else null
            if (r != null && rr != null) Triple(inn.inning, r, rr) else null
        }
        if (scoredInnings.size >= 2) {
            val top = scoredInnings.maxBy { it.third }
            val low = scoredInnings.minBy { it.third }
            val swing = top.third - low.third
            if (swing > 0.05) {
                add(
                    MatchRecordItem(
                        label = "Run-Rate Swing",
                        value = "+${String.format(Locale.US, "%.2f", swing)} rpo",
                        sublabel = "${compactInningLabel(top.first)} (${String.format(Locale.US, "%.1f", top.third)}) vs ${compactInningLabel(low.first)}"
                    )
                )
            }
        }

        // Turning point / biggest batting share in an innings
        val biggestImpact = allInnings.mapNotNull { inn ->
            val total = (inn.totalRuns ?: inn.batting.sumOf { it.runs }).coerceAtLeast(1)
            val topBat = inn.batting.maxByOrNull { it.runs } ?: return@mapNotNull null
            val pct = (topBat.runs * 100) / total
            if (topBat.runs >= 25 && pct >= 28) {
                MatchRecordItem(
                    label = "Turning Point",
                    value = "$pct% of total",
                    sublabel = "${topBat.name}'s ${topBat.runs} in ${compactInningLabel(inn.inning)}"
                )
            } else {
                null
            }
        }.firstOrNull()
        biggestImpact?.let { add(it) }
    }

    // 4. Presenter quotes from API or matched news RSS headlines
    val quotes = buildList {
        scorecard?.postMatchQuotes.orEmpty().forEach { raw ->
            val clean = raw.trim()
            if (clean.isNotEmpty()) {
                val splitIdx = clean.indexOf(':')
                if (splitIdx in 2..36) {
                    add(
                        PresenterQuote(
                            speaker = clean.substring(0, splitIdx).trim(),
                            quote = clean.substring(splitIdx + 1).trim().trim('"'),
                            source = "Match Presentation"
                        )
                    )
                } else {
                    add(
                        PresenterQuote(
                            speaker = "Post-Match",
                            quote = clean.trim('"'),
                            source = "Match Presentation"
                        )
                    )
                }
            }
        }

        if (isEmpty() && newsArticles.isNotEmpty()) {
            val teamTokens = match.teams.mapNotNull { t ->
                val clean = t.trim().lowercase(Locale.US)
                clean.takeIf { it.length >= 3 }
            }
            val matchedArticles = newsArticles.filter { article ->
                val titleLower = article.title.lowercase(Locale.US)
                val teamHits = teamTokens.count { titleLower.contains(it) }
                val hasQuoteCue = titleLower.contains("\"") ||
                    titleLower.contains("'") ||
                    titleLower.contains("says") ||
                    titleLower.contains("said") ||
                    titleLower.contains("captain") ||
                    titleLower.contains("presentation") ||
                    titleLower.contains("reacts") ||
                    titleLower.contains("admits") ||
                    titleLower.contains("proud") ||
                    titleLower.contains("credits")
                teamHits >= 2 && hasQuoteCue || (teamHits >= 1 && titleLower.contains("presentation"))
            }.take(2)

            matchedArticles.forEach { article ->
                add(
                    PresenterQuote(
                        speaker = article.sourceName.ifBlank { article.feedLabel },
                        quote = article.title.trim(),
                        source = article.feedLabel
                    )
                )
            }
        }
    }

    val query = "${match.displayTitle} ${match.date} post match presentation quotes"
    val encoded = runCatching { URLEncoder.encode(query, "UTF-8") }.getOrDefault(query)
    val searchUrl = "https://www.google.com/search?q=espncricinfo+$encoded"

    return PostMatchSummary(
        playerOfTheMatch = potmAward,
        playerOfTheSeries = potsAward,
        records = records,
        quotes = quotes,
        presentationSearchUrl = searchUrl
    )
}

private fun computePlayerMatchStatLine(
    name: String,
    allBatting: List<Pair<String, BattingRow>>,
    allBowling: List<Pair<String, BowlingRow>>
): String {
    val norm = name.trim().lowercase(Locale.US)
    val last = norm.split(Regex("\\s+")).lastOrNull().orEmpty()
    fun matches(candidate: String): Boolean {
        val c = candidate.trim().lowercase(Locale.US)
        return c == norm || c.contains(norm) || norm.contains(c) || (last.length >= 4 && c.endsWith(last))
    }

    val parts = buildList {
        allBatting.filter { matches(it.second.name) && (it.second.runs > 0 || it.second.balls > 0) }
            .forEach { (_, b) ->
                val star = if (b.isNotOut) "*" else ""
                add("${b.runs}$star (${b.balls})")
            }
        allBowling.filter { matches(it.second.name) && it.second.wickets > 0 }
            .forEach { (_, bw) ->
                add("${bw.wickets}/${bw.runs}")
            }
    }
    return if (parts.isNotEmpty()) parts.joinToString(" & ") else "Standout match performance"
}

private fun inferTopPerformer(
    allBatting: List<Pair<String, BattingRow>>,
    allBowling: List<Pair<String, BowlingRow>>
): PlayerAward? {
    val scores = LinkedHashMap<String, Int>()
    allBatting.forEach { (_, b) ->
        val pts = b.runs + (b.sixes * 2) + if (b.isNotOut) 5 else 0
        scores[b.name] = (scores[b.name] ?: 0) + pts
    }
    allBowling.forEach { (_, bw) ->
        val pts = bw.wickets * 24 + bw.maidens * 4
        scores[bw.name] = (scores[bw.name] ?: 0) + pts
    }
    val top = scores.maxByOrNull { it.value } ?: return null
    if (top.value < 25) return null
    return PlayerAward(
        name = top.key,
        roleLabel = "Top Performer",
        statLine = computePlayerMatchStatLine(top.key, allBatting, allBowling)
    )
}

private fun compactInningLabel(raw: String): String {
    val clean = raw.trim()
    if (clean.isEmpty()) return "Inn"
    return clean
        .replace(Regex("""\s+Inning\s*""", RegexOption.IGNORE_CASE), " Inn ")
        .replace(Regex("""\s+Innings\s*""", RegexOption.IGNORE_CASE), " Inn ")
        .take(18)
        .trim()
}
