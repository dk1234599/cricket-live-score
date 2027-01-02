// Developed and designed by Dharam Karhana (Dk / dharamkarhana)
package com.cricketlivescore.data.model

import kotlinx.serialization.Serializable
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import kotlin.math.floor
import kotlin.math.roundToInt

@Serializable
data class CricketApiResponse(
    val status: String = "",
    val data: List<MatchDto>? = null,
    val reason: String? = null,
    val info: ApiInfoDto? = null
)

@Serializable
data class CricScoreResponse(
    val status: String = "",
    val data: List<CricScoreDto>? = null,
    val reason: String? = null,
    val info: ApiInfoDto? = null
)

@Serializable
data class CricScoreDto(
    val id: String = "",
    val dateTimeGMT: String? = null,
    val matchType: String = "",
    val status: String = "",
    val ms: String? = null,
    val t1: String = "",
    val t2: String = "",
    val t1s: String? = null,
    val t2s: String? = null,
    val series: String? = null,
    val venue: String? = null
)

@Serializable
data class ApiInfoDto(
    val hitsToday: Int? = null,
    val hitsLimit: Int? = null,
    val totalRows: Int? = null,
    val offsetRows: Int? = null
)

@Serializable
data class TeamInfoDto(
    val name: String = "",
    val shortname: String? = null,
    val img: String? = null
)

@Serializable
data class MatchDto(
    val id: String = "",
    val name: String = "",
    val matchType: String = "",
    val status: String = "",
    val venue: String = "",
    val date: String = "",
    val dateTimeGMT: String? = null,
    val series: String? = null,
    val teams: List<String> = emptyList(),
    val teamInfo: List<TeamInfoDto> = emptyList(),
    val score: List<ScoreDto> = emptyList(),
    val matchStarted: Boolean? = null,
    val matchEnded: Boolean? = null
)

@Serializable
data class ScoreDto(
    val r: Int = 0,
    val w: Int = 0,
    val o: Double = 0.0,
    val inning: String = ""
)

enum class MatchFormat(val badgeLabel: String) {
    TEST("TEST"),
    ODI("ODI"),
    T20I("T20I"),
    OTHER("INTL");

    companion object {
        fun fromApiType(raw: String): MatchFormat {
            return when (raw.trim().lowercase(Locale.US)) {
                "test" -> TEST
                "odi" -> ODI
                "t20", "t20i" -> T20I
                else -> OTHER
            }
        }
    }
}

enum class FormatIconType {
    TEST_DAY,
    TEST_DAY_NIGHT,
    ODI,
    T20_BAT_BALL
}

enum class DataSourceServer(val label: String, val subtitle: String) {
    AUTO_MERGE("Auto (Merged)", "currentMatches + cricScore backup"),
    PRIMARY("Primary", "currentMatches (paginated)"),
    BACKUP("Backup", "cricScore live feed")
}

enum class MatchCategory(val label: String) {
    INTERNATIONAL("International"),
    DOMESTIC("Domestic"),
    LEAGUE("Leagues")
}

enum class MatchCategoryFilter(val label: String) {
    ALL("All"),
    INTERNATIONAL("International"),
    DOMESTIC("Domestic"),
    LEAGUES("Leagues"),
    WOMEN("Women");

    fun matches(match: CricketMatch): Boolean = when (this) {
        ALL -> true
        INTERNATIONAL -> match.category == MatchCategory.INTERNATIONAL
        DOMESTIC -> match.category == MatchCategory.DOMESTIC
        LEAGUES -> match.category == MatchCategory.LEAGUE
        WOMEN -> match.isWomen
    }
}

enum class MatchesTab(val label: String) {
    LIVE("Live"),
    RECENT("Recent"),
    SCHEDULED("Scheduled")
}

enum class MainTab(val label: String) {
    HOME("Home"),
    MATCHES("Matches"),
    REACTIONS("Reactions"),
    NEWS("News"),
    MORE("More")
}

enum class DetailTab(val label: String) {
    SCORECARD("Scorecard"),
    COMMENTARY("Commentary"),
    LIVE_ANIMATION("Live"),
    INFO("Info")
}

enum class MatchLifecycle(val badgeLabel: String, val sortOrder: Int) {
    LIVE("LIVE", 0),
    UPCOMING("UPCOMING", 1),
    RESULT("RESULT", 2)
}

data class QuotaInfo(
    val hitsToday: Int,
    val hitsLimit: Int
) {
    val isExhausted: Boolean get() = hitsLimit > 0 && hitsToday >= hitsLimit
    val remaining: Int get() = (hitsLimit - hitsToday).coerceAtLeast(0)
    val usageFraction: Float
        get() = if (hitsLimit > 0) (hitsToday.toFloat() / hitsLimit.toFloat()).coerceIn(0f, 1f) else 0f
    val displayText: String get() = "$hitsToday/$hitsLimit calls"
}

data class InningScore(
    val runs: Int,
    val wickets: Int,
    val overs: Double,
    val inning: String
) {
    val runRate: Double? = calculateRunRate(runs, overs)

    val formattedScore: String
        get() = "$runs/$wickets"

    /** Cricbuzz-style hyphenated score (e.g., 167-5). */
    val formattedHyphenScore: String
        get() = "$runs-$wickets"

    val formattedOvers: String
        get() = formatOvers(overs)

    /** Combined score + overs notation (e.g., 167-5 (20)). */
    val formattedScoreWithOvers: String
        get() = if (overs > 0.0) "$formattedHyphenScore ($formattedOvers)" else formattedHyphenScore

    val formattedRunRate: String?
        get() = runRate?.let { String.format(Locale.US, "%.2f", it) }

    val cleanInningTitle: String
        get() = inning.trim().ifBlank { "Innings" }
}

data class CricketMatch(
    val id: String,
    val name: String,
    val format: MatchFormat,
    val rawMatchType: String,
    val status: String,
    val venue: String,
    val date: String,
    val dateTimeGmt: String?,
    val seriesName: String?,
    val teams: List<String>,
    val teamShortCodes: Map<String, String>,
    val teamLogoUrls: Map<String, String> = emptyMap(),
    val innings: List<InningScore>,
    val lifecycle: MatchLifecycle,
    val category: MatchCategory,
    val isWomen: Boolean,
    val sourceTag: String = "currentMatches"
) {
    val conditions: List<MatchCondition>
        get() = detectMatchConditions(status = status, format = format)

    val testDay: Int?
        get() = detectTestMatchDay(
            format = format,
            lifecycle = lifecycle,
            status = status,
            name = name,
            startMillis = sortTimestampMillis,
            nowMillis = System.currentTimeMillis()
        )

    fun logoUrlForTeam(teamName: String): String? =
        teamLogoUrls[teamName.trim().lowercase(Locale.US)]

    val displayTitle: String
        get() = name.ifBlank {
            if (teams.size >= 2) "${teams[0]} vs ${teams[1]}" else teams.firstOrNull().orEmpty()
        }

    val displayFormatLabel: String
        get() = if (format != MatchFormat.OTHER) {
            format.badgeLabel
        } else {
            rawMatchType.trim().uppercase(Locale.US).ifBlank { format.badgeLabel }
        }

    val isDayNightTest: Boolean
        get() = format == MatchFormat.TEST && detectDayNightTest(
            name = name,
            series = seriesName.orEmpty(),
            venue = venue,
            status = status
        )

    val formatIconType: FormatIconType
        get() = when {
            isDayNightTest -> FormatIconType.TEST_DAY_NIGHT
            format == MatchFormat.TEST -> FormatIconType.TEST_DAY
            format == MatchFormat.ODI -> FormatIconType.ODI
            else -> FormatIconType.T20_BAT_BALL
        }

    /**
     * Compact Cricbuzz-style card header: "Match number/name • Series / Venue".
     */
    val cardHeaderLine: String
        get() {
            val commaSplit = name.split(",", limit = 2).map { it.trim() }.filter { it.isNotEmpty() }
            val matchPart = when {
                commaSplit.size == 2 -> commaSplit[1]
                !seriesName.isNullOrBlank() && name.isNotBlank() -> name.trim()
                else -> displayTitle
            }
            val contextPart = when {
                !seriesName.isNullOrBlank() -> seriesName.trim()
                commaSplit.size == 2 -> commaSplit[0]
                venue.isNotBlank() && venue != "Venue TBD" -> venue.substringAfterLast(",").trim()
                else -> displayFormatLabel
            }
            return if (contextPart.isNotBlank() && !matchPart.equals(contextPart, ignoreCase = true)) {
                "$matchPart  •  $contextPart"
            } else {
                matchPart
            }
        }

    val displayDate: String
        get() = formatDisplayDate(date)

    /** Epoch milliseconds used for deterministic sorting of Recent (desc) and Scheduled (asc). */
    val sortTimestampMillis: Long
        get() = parseMatchTimestampMillis(dateTimeGmt, date)

    fun shortCodeForTeam(teamName: String): String {
        val exact = teamShortCodes[teamName.trim().lowercase(Locale.US)]
        if (!exact.isNullOrBlank()) return exact.uppercase(Locale.US).take(4)
        return teamInitials(teamName)
    }

    /**
     * Returns all innings associated with [teamName] in order.
     */
    fun inningsForTeam(teamName: String): List<InningScore> {
        val normalizedTeam = teamName.trim().lowercase(Locale.US)
        if (normalizedTeam.isEmpty()) return emptyList()

        return innings.filter { score ->
            val normalizedInning = score.inning.trim().lowercase(Locale.US)
            normalizedInning.startsWith(normalizedTeam) ||
                normalizedInning.contains("$normalizedTeam inning") ||
                normalizedInning.contains("$normalizedTeam innings")
        }
    }

    /**
     * Returns any innings that could not be matched to a listed team name.
     */
    fun unmatchedInnings(): List<InningScore> {
        if (teams.isEmpty()) return innings
        val matched = teams.flatMap { inningsForTeam(it) }.toSet()
        return innings.filterNot { it in matched }
    }

    /**
     * Strict check: actively LIVE matches only (excludes terminal result statuses and stale >48h matches
     * unless there is an explicit active in-progress cue).
     */
    fun isActivelyLive(nowMillis: Long): Boolean {
        if (lifecycle != MatchLifecycle.LIVE) return false
        if (hasTerminalResultStatus(status)) return false

        val ts = sortTimestampMillis
        if (ts <= 0L) return true
        val ageMillis = nowMillis - ts
        val fortyEightHours = 48L * MILLIS_PER_HOUR

        if (ageMillis <= fortyEightHours) return true

        // Older than 48h: only keep live if explicitly in progress (e.g. a multi-day Test match)
        val hasExplicitActiveCue = hasActiveInProgressStatus(status)
        if (!hasExplicitActiveCue) return false

        val hardCapHours = if (format == MatchFormat.TEST) 6L * 24L else 72L
        return ageMillis <= hardCapHours * MILLIS_PER_HOUR
    }
}

private const val MILLIS_PER_HOUR = 60L * 60L * 1000L

enum class ActiveApiSource(val label: String) {
    PRIMARY_KEY("Primary Key"),
    BACKUP_KEY("Backup Key"),
    RSS_FALLBACK("RSS Fallback")
}

data class MatchesResult(
    val matches: List<CricketMatch>,
    val quota: QuotaInfo?,
    val activeSourceLabel: String = "Primary (currentMatches)",
    val fromCache: Boolean = false,
    val activeKeySource: ActiveApiSource = ActiveApiSource.PRIMARY_KEY,
    val hasMore: Boolean = false,
    val nextOffset: Int = 0,
    val fallbackNotice: String? = null
)

fun MatchDto.toDomain(nowMillis: Long = System.currentTimeMillis()): CricketMatch {
    val format = MatchFormat.fromApiType(matchType)
    val mappedInnings = score.map { dto ->
        InningScore(
            runs = dto.r,
            wickets = dto.w,
            overs = dto.o,
            inning = dto.inning
        )
    }
    val cleanTeams = teams.filter { it.isNotBlank() }
    val shortCodeMap = buildMap {
        teamInfo.forEach { info ->
            val code = info.shortname?.trim()
            if (info.name.isNotBlank() && !code.isNullOrBlank()) {
                put(info.name.trim().lowercase(Locale.US), code.uppercase(Locale.US))
            }
        }
    }
    val logoUrlMap = buildMap {
        teamInfo.forEach { info ->
            val url = info.img?.trim()
            if (info.name.isNotBlank() && !url.isNullOrBlank() &&
                url.startsWith("https://") && !url.contains("g_cricket", ignoreCase = true)
            ) {
                put(info.name.trim().lowercase(Locale.US), url)
            }
        }
    }
    val rawLifecycle = inferLifecycle(
        matchStarted = matchStarted,
        matchEnded = matchEnded,
        status = status,
        hasScores = mappedInnings.isNotEmpty()
    )
    val ts = parseMatchTimestampMillis(dateTimeGMT, date)
    val lifecycle = tightenStaleLifecycle(rawLifecycle, status, ts, format, nowMillis)
    val isWomen = detectWomenMatch(
        name = name,
        series = series.orEmpty(),
        matchType = matchType,
        teams = cleanTeams
    )
    val category = classifyMatchCategory(
        name = name,
        series = series.orEmpty(),
        matchType = matchType,
        teams = cleanTeams
    )
    return CricketMatch(
        id = id.ifBlank { "${name}_${date}_${matchType}" },
        name = name,
        format = format,
        rawMatchType = matchType,
        status = status.ifBlank { "Status unavailable" },
        venue = venue.ifBlank { "Venue TBD" },
        date = date,
        dateTimeGmt = dateTimeGMT,
        seriesName = series?.trim()?.takeIf { it.isNotEmpty() },
        teams = cleanTeams,
        teamShortCodes = shortCodeMap,
        teamLogoUrls = logoUrlMap,
        innings = mappedInnings,
        lifecycle = lifecycle,
        category = category,
        isWomen = isWomen,
        sourceTag = "currentMatches"
    )
}

enum class MatchCondition(val label: String) {
    FOLLOW_ON("F/O"),
    RAIN("Rain"),
    BAD_LIGHT("Bad Light"),
    TEA("Tea"),
    MEAL("Break"),
    DRINKS("Drinks"),
    STUMPS("Stumps"),
    CLOUDY("Cloudy")
}

/**
 * Detects cricket match-condition and break states from status text without false positives
 * on words like "Today" or "Friday".
 */
fun detectMatchConditions(status: String, format: MatchFormat): List<MatchCondition> {
    val s = status.trim().lowercase(Locale.US)
    if (s.isEmpty()) return emptyList()
    val result = mutableListOf<MatchCondition>()

    if (format == MatchFormat.TEST &&
        (s.contains("follow on") || s.contains("follow-on") || Regex("""\bf/o\b""").containsMatchIn(s))
    ) {
        result.add(MatchCondition.FOLLOW_ON)
    }
    if (s.contains("rain") || s.contains("wet outfield") || s.contains("wet ") || s.contains("drizzle")) {
        result.add(MatchCondition.RAIN)
    }
    if (s.contains("bad light") || s.contains("light stopped") || s.contains("poor light")) {
        result.add(MatchCondition.BAD_LIGHT)
    }
    if (Regex("""\btea\b""").containsMatchIn(s)) {
        result.add(MatchCondition.TEA)
    }
    if (Regex("""\b(lunch|dinner)\b""").containsMatchIn(s)) {
        result.add(MatchCondition.MEAL)
    }
    if (Regex("""\bdrinks\b""").containsMatchIn(s)) {
        result.add(MatchCondition.DRINKS)
    }
    if (Regex("""\b(stumps|end of day|close of play|day ended)\b""").containsMatchIn(s) ||
        (format == MatchFormat.TEST && Regex("""\bclose\b""").containsMatchIn(s))
    ) {
        result.add(MatchCondition.STUMPS)
    }
    if (s.contains("cloudy") || s.contains("overcast")) {
        result.add(MatchCondition.CLOUDY)
    }

    return result.distinct()
}

/**
 * Detects the current day (1..5) of a Test match from status/name text first, falling back
 * to elapsed days since `startMillis` for actively live Test matches.
 * Returns null for non-Test formats or when day cannot be inferred.
 */
fun detectTestMatchDay(
    format: MatchFormat,
    lifecycle: MatchLifecycle,
    status: String,
    name: String,
    startMillis: Long,
    nowMillis: Long = System.currentTimeMillis()
): Int? {
    if (format != MatchFormat.TEST) return null

    val combined = "$status $name"
    val dayMatch = Regex("""\bday\s*([1-5])\b""", RegexOption.IGNORE_CASE).find(combined)
    if (dayMatch != null) {
        return dayMatch.groupValues[1].toIntOrNull()
    }

    val ordinalMatch = Regex("""\b([1-5])(?:st|nd|rd|th)\s+day\b""", RegexOption.IGNORE_CASE).find(combined)
    if (ordinalMatch != null) {
        return ordinalMatch.groupValues[1].toIntOrNull()
    }

    if (lifecycle == MatchLifecycle.LIVE && startMillis > 0L && nowMillis >= startMillis) {
        val elapsedHours = (nowMillis - startMillis) / MILLIS_PER_HOUR
        if (elapsedHours < 6L * 24L) {
            return ((elapsedHours / 24L).toInt() + 1).coerceIn(1, 5)
        }
    }

    return null
}

fun CricScoreDto.toDomain(nowMillis: Long = System.currentTimeMillis()): CricketMatch {
    val format = MatchFormat.fromApiType(matchType)
    val (team1Name, team1Code) = parseCricScoreTeamAndCode(t1)
    val (team2Name, team2Code) = parseCricScoreTeamAndCode(t2)
    val cleanTeams = listOf(team1Name, team2Name).filter { it.isNotBlank() }
    val shortCodeMap = buildMap {
        if (team1Name.isNotBlank() && team1Code != null) put(team1Name.lowercase(Locale.US), team1Code)
        if (team2Name.isNotBlank() && team2Code != null) put(team2Name.lowercase(Locale.US), team2Code)
    }

    val innings = buildList {
        if (team1Name.isNotBlank()) addAll(parseCricScoreInnings(team1Name, t1s))
        if (team2Name.isNotBlank()) addAll(parseCricScoreInnings(team2Name, t2s))
    }

    val msLower = ms?.trim()?.lowercase(Locale.US).orEmpty()
    val started = when (msLower) {
        "live", "result" -> true
        "fixture" -> false
        else -> null
    }
    val ended = when (msLower) {
        "result" -> true
        "live", "fixture" -> false
        else -> null
    }

    val dateOnly = dateTimeGMT?.take(10).orEmpty()
    val rawLifecycle = inferLifecycle(
        matchStarted = started,
        matchEnded = ended,
        status = status,
        hasScores = innings.isNotEmpty()
    )
    val ts = parseMatchTimestampMillis(dateTimeGMT, dateOnly)
    val lifecycle = tightenStaleLifecycle(rawLifecycle, status, ts, format, nowMillis)
    val displayName = if (cleanTeams.size >= 2) "${cleanTeams[0]} vs ${cleanTeams[1]}" else cleanTeams.firstOrNull().orEmpty()
    val cleanSeries = series?.trim()?.takeIf { it.isNotEmpty() }

    return CricketMatch(
        id = id.ifBlank { "${displayName}_${dateOnly}_${matchType}" },
        name = displayName,
        format = format,
        rawMatchType = matchType,
        status = status.ifBlank { "Status unavailable" },
        venue = venue?.trim()?.takeIf { it.isNotEmpty() } ?: "Venue TBD",
        date = dateOnly,
        dateTimeGmt = dateTimeGMT,
        seriesName = cleanSeries,
        teams = cleanTeams,
        teamShortCodes = shortCodeMap,
        innings = innings,
        lifecycle = lifecycle,
        category = classifyMatchCategory(displayName, cleanSeries.orEmpty(), matchType, cleanTeams),
        isWomen = detectWomenMatch(displayName, cleanSeries.orEmpty(), matchType, cleanTeams),
        sourceTag = "cricScore"
    )
}

/** Parses CricAPI cricScore team format like `"Adelaide Strikers [ADS]"`. */
fun parseCricScoreTeamAndCode(raw: String): Pair<String, String?> {
    val trimmed = raw.trim()
    val match = Regex("""^(.*?)\s*\[([^\]]+)]\s*$""").find(trimmed)
    return if (match != null) {
        match.groupValues[1].trim() to match.groupValues[2].trim().uppercase(Locale.US)
    } else {
        trimmed to null
    }
}

/**
 * Parses compact cricScore strings like `"167-5 (20)"`, `"156/4 (18.2)"`, or `"320/10 & 166-4 (44.3)"`.
 */
fun parseCricScoreInnings(teamName: String, rawScore: String?): List<InningScore> {
    if (rawScore.isNullOrBlank()) return emptyList()
    val parts = rawScore.split("&").map { it.trim() }.filter { it.isNotEmpty() }
    val pattern = Regex("""^(\d+)(?:\s*[-/]\s*(\d+))?(?:\s*\(([\d.]+)\))?""")
    return parts.mapIndexedNotNull { idx, part ->
        val m = pattern.find(part) ?: return@mapIndexedNotNull null
        val runs = m.groupValues[1].toIntOrNull() ?: return@mapIndexedNotNull null
        val wickets = m.groupValues[2].toIntOrNull() ?: 10
        val overs = m.groupValues[3].toDoubleOrNull() ?: 0.0
        InningScore(
            runs = runs,
            wickets = wickets,
            overs = overs,
            inning = "$teamName Inning ${idx + 1}"
        )
    }
}

private fun tightenStaleLifecycle(
    lifecycle: MatchLifecycle,
    status: String,
    timestampMillis: Long,
    format: MatchFormat,
    nowMillis: Long
): MatchLifecycle {
    if (hasTerminalResultStatus(status)) return MatchLifecycle.RESULT
    if (lifecycle == MatchLifecycle.LIVE && timestampMillis > 0L) {
        val ageMillis = nowMillis - timestampMillis
        if (ageMillis > 48L * MILLIS_PER_HOUR && !hasActiveInProgressStatus(status)) {
            return MatchLifecycle.RESULT
        }
        val maxHours = if (format == MatchFormat.TEST) 6L * 24L else 72L
        if (ageMillis > maxHours * MILLIS_PER_HOUR) {
            return MatchLifecycle.RESULT
        }
    }
    return lifecycle
}

/**
 * Merges matches from primary (`currentMatches`) and backup (`cricScore`), deduplicating by id
 * while preserving richer primary venue/score data and enriching missing `seriesName` from backup.
 */
fun mergeMatchSources(
    primary: List<CricketMatch>,
    backup: List<CricketMatch>
): List<CricketMatch> {
    val byId = LinkedHashMap<String, CricketMatch>()
    primary.forEach { byId[it.id] = it }
    backup.forEach { b ->
        val existing = byId[b.id]
        if (existing == null) {
            byId[b.id] = b
        } else if (existing.seriesName.isNullOrBlank() && !b.seriesName.isNullOrBlank()) {
            byId[b.id] = existing.copy(
                seriesName = b.seriesName,
                category = classifyMatchCategory(existing.name, b.seriesName, existing.rawMatchType, existing.teams),
                isWomen = existing.isWomen || b.isWomen
            )
        }
    }
    return byId.values.toList()
}

/**
 * Sorts matches cleanly: active LIVE first, then UPCOMING (soonest first), then RESULT (most recent first).
 */
fun sortMatchesSmartly(
    matches: List<CricketMatch>,
    nowMillis: Long = System.currentTimeMillis()
): List<CricketMatch> {
    return matches.sortedWith(
        Comparator { a, b ->
            val aActiveLive = a.isActivelyLive(nowMillis)
            val bActiveLive = b.isActivelyLive(nowMillis)
            when {
                aActiveLive && !bActiveLive -> -1
                !aActiveLive && bActiveLive -> 1
                a.lifecycle.sortOrder != b.lifecycle.sortOrder ->
                    a.lifecycle.sortOrder.compareTo(b.lifecycle.sortOrder)
                a.lifecycle == MatchLifecycle.RESULT ->
                    b.sortTimestampMillis.compareTo(a.sortTimestampMillis)
                else ->
                    a.sortTimestampMillis.compareTo(b.sortTimestampMillis)
            }
        }
    )
}

/**
 * Filters and sorts matches for a specific [MatchesTab] and [MatchCategoryFilter].
 */
fun filterAndSortMatchesForTab(
    matches: List<CricketMatch>,
    tab: MatchesTab,
    categoryFilter: MatchCategoryFilter,
    nowMillis: Long = System.currentTimeMillis()
): List<CricketMatch> {
    val tabMatches = when (tab) {
        MatchesTab.LIVE -> matches
            .filter { it.isActivelyLive(nowMillis) }
            .sortedByDescending { it.sortTimestampMillis }

        MatchesTab.RECENT -> matches
            .filter {
                it.lifecycle == MatchLifecycle.RESULT ||
                    (it.lifecycle == MatchLifecycle.LIVE && !it.isActivelyLive(nowMillis))
            }
            .sortedByDescending { it.sortTimestampMillis }

        MatchesTab.SCHEDULED -> matches
            .filter { it.lifecycle == MatchLifecycle.UPCOMING }
            .sortedBy { if (it.sortTimestampMillis > 0L) it.sortTimestampMillis else Long.MAX_VALUE }
    }

    return tabMatches.filter { categoryFilter.matches(it) }
}

private val TERMINAL_STATUS_KEYWORDS = listOf(
    "won", "drawn", "match drawn", "draw", "tied", "match tied",
    "abandoned", "no result", "complete", "completed", "finished",
    "ended", "concluded", "cancelled", "canceled"
)

private val ACTIVE_IN_PROGRESS_KEYWORDS = listOf(
    "in progress", "live", "need ", "needs ", "trail ", "trails ",
    "lead ", "leads ", "stumps", "lunch", "tea", "drinks", "innings break",
    "opt to ", "elected to ", "choose to ", "chose to ", "rain delay", "bad light",
    "interrupted", "reduced to", "day 1", "day 2", "day 3", "day 4", "day 5"
)

fun hasTerminalResultStatus(status: String): Boolean {
    val s = " ${status.trim().lowercase(Locale.US)} "
    return TERMINAL_STATUS_KEYWORDS.any { keyword ->
        if (keyword == "won" || keyword == "draw" || keyword == "tied") {
            Regex("""\b${Regex.escape(keyword)}\b""").containsMatchIn(s)
        } else {
            s.contains(keyword)
        }
    }
}

fun hasActiveInProgressStatus(status: String): Boolean {
    val s = status.trim().lowercase(Locale.US)
    return ACTIVE_IN_PROGRESS_KEYWORDS.any { s.contains(it) }
}

fun detectDayNightTest(
    name: String,
    series: String,
    venue: String,
    status: String
): Boolean {
    val combined = listOf(name, series, venue, status)
        .joinToString(" ")
        .lowercase(Locale.US)

    return combined.contains("day/night") ||
        combined.contains("day-night") ||
        combined.contains("day night") ||
        combined.contains("pink ball") ||
        combined.contains("pink-ball") ||
        Regex("""\bd/n\b""").containsMatchIn(combined)
}

private val INTERNATIONAL_TEAMS = setOf(
    "india", "australia", "england", "new zealand", "south africa", "pakistan",
    "sri lanka", "west indies", "bangladesh", "afghanistan", "ireland", "zimbabwe",
    "netherlands", "scotland", "nepal", "oman", "namibia", "united arab emirates",
    "uae", "united states of america", "united states", "usa", "canada",
    "papua new guinea", "hong kong", "kenya", "uganda", "jersey", "bermuda",
    "italy", "germany", "malaysia", "singapore", "kuwait", "qatar", "bahrain",
    "saudi arabia", "thailand", "tanzania", "rwanda", "nigeria", "japan"
)

private val LEAGUE_KEYWORDS = listOf(
    "big bash", "bbl", "wbbl", "ipl", "indian premier league", "psl",
    "pakistan super league", "cpl", "caribbean premier league", "sa20",
    "ilt20", "wpl", "women's premier league", "the hundred", "hundred",
    "mlc", "major league cricket", "bpl", "bangladesh premier league",
    "lpl", "lanka premier league", "t20 blast", "vitality blast",
    "super smash", "t10", "abu dhabi t10", "legends league", "global t20",
    "npl", "nepal premier league", "premier league", "league"
)

private val LEAGUE_TEAM_KEYWORDS = listOf(
    "strikers", "stars", "hurricanes", "scorchers", "sixers", "thunder",
    "renegades", "heat", "super kings", "knight riders", "capitals", "royals",
    "royal challengers", "mumbai indians", "sunrisers", "super giants",
    "titans", "punjab kings", "zalmi", "qalandars", "gladiators", "sultans",
    "patriots", "zouks", "tallawahs", "amazon warriors", "invincibles",
    "london spirit", "trent rockets", "birmingham phoenix", "southern brave",
    "welsh fire", "manchester originals", "northern superchargers",
    "desert vipers", "gulf giants", "mi emirates", "mi cape town",
    "mi new york", "joburg", "durban", "paarl", "pretoria", "washington freedom",
    "san francisco unicorns", "seattle orcas"
)

private val DOMESTIC_KEYWORDS = listOf(
    "ranji", "sheffield shield", "county", "vijay hazare", "syed mushtaq",
    "duleep", "irani", "deodhar", "plunket shield", "ford trophy",
    "marsh cup", "one-day cup", "one day cup", "list a", "first class",
    "first-class", "a team", "india a", "australia a", "england lions",
    "u19", "under-19", "under 19", "emerging", "tour match", "warm-up",
    "warm up", "practice match", "trophy", "shield", "cup", "domestic",
    "championship", "challenge", "plate", "elite", "academy", "xi"
)

private val INTERNATIONAL_SERIES_KEYWORDS = listOf(
    "icc", "world cup", "champions trophy", "ashes", "border-gavaskar",
    "world test championship", "wtc", "asia cup", "tri-series", "t20i", "odi"
)

fun detectWomenMatch(
    name: String,
    series: String,
    matchType: String,
    teams: List<String>
): Boolean {
    val combined = listOf(name, series, matchType, teams.joinToString(" "))
        .joinToString(" ")
        .lowercase(Locale.US)

    if (combined.contains("women") || combined.contains("woman") ||
        combined.contains("ladies") || combined.contains("female") ||
        combined.contains("wbbl") || combined.contains("wpl") ||
        combined.contains("wcpl") || combined.contains("w-t20") ||
        combined.contains("wt20") || combined.contains("wodi")
    ) {
        return true
    }

    return teams.any { team ->
        val t = team.trim().lowercase(Locale.US)
        t.endsWith(" w") || t.endsWith("-w") || t.endsWith(" (w)")
    }
}

private fun normalizeTeamForCountryMatch(teamName: String): String {
    return teamName.trim()
        .lowercase(Locale.US)
        .removeSuffix(" (w)")
        .removeSuffix(" - w")
        .removeSuffix("-w")
        .removeSuffix(" women")
        .removeSuffix(" w")
        .trim()
}

fun classifyMatchCategory(
    name: String,
    series: String,
    matchType: String,
    teams: List<String>
): MatchCategory {
    val combined = listOf(name, series, matchType)
        .joinToString(" ")
        .lowercase(Locale.US)
    val teamsText = teams.joinToString(" ").lowercase(Locale.US)

    val hasLeagueKeyword = LEAGUE_KEYWORDS.any { combined.contains(it) }
    val hasLeagueTeam = LEAGUE_TEAM_KEYWORDS.any { teamsText.contains(it) }
    if (hasLeagueKeyword || hasLeagueTeam) {
        val bothNational = teams.size >= 2 && teams.all {
            normalizeTeamForCountryMatch(it) in INTERNATIONAL_TEAMS
        }
        if (!bothNational) return MatchCategory.LEAGUE
    }

    val hasDomesticKeyword = DOMESTIC_KEYWORDS.any { combined.contains(it) || teamsText.contains(it) }
    val allTeamsInternational = teams.size >= 2 && teams.all {
        normalizeTeamForCountryMatch(it) in INTERNATIONAL_TEAMS
    }
    if (hasDomesticKeyword && !allTeamsInternational) {
        return MatchCategory.DOMESTIC
    }

    val hasIntlSeries = INTERNATIONAL_SERIES_KEYWORDS.any { combined.contains(it) }
    if (allTeamsInternational || (hasIntlSeries && !hasDomesticKeyword)) {
        return MatchCategory.INTERNATIONAL
    }

    return MatchCategory.DOMESTIC
}

fun inferLifecycle(
    matchStarted: Boolean?,
    matchEnded: Boolean?,
    status: String,
    hasScores: Boolean
): MatchLifecycle {
    if (matchEnded == true || hasTerminalResultStatus(status)) return MatchLifecycle.RESULT
    if (matchStarted == true && matchEnded == false) return MatchLifecycle.LIVE
    if (hasActiveInProgressStatus(status)) return MatchLifecycle.LIVE
    if (matchStarted == false) return MatchLifecycle.UPCOMING
    return if (hasScores) MatchLifecycle.LIVE else MatchLifecycle.UPCOMING
}

/**
 * Computes cricket run rate accurately using cricket over notation (e.g. 16.2 = 16 overs, 2 balls = 98 balls).
 */
fun calculateRunRate(runs: Int, overs: Double): Double? {
    if (overs <= 0.0 || runs < 0) return null
    val wholeOvers = floor(overs).toInt()
    val fractionalBalls = ((overs - wholeOvers) * 10.0).roundToInt()
    val totalBalls = if (fractionalBalls in 0..5) {
        wholeOvers * 6 + fractionalBalls
    } else {
        (overs * 6.0).roundToInt()
    }
    if (totalBalls <= 0) return null
    return runs * 6.0 / totalBalls
}

fun formatOvers(overs: Double): String {
    if (overs <= 0.0) return "0"
    val whole = floor(overs).toInt()
    val decimal = ((overs - whole) * 10.0).roundToInt()
    return when (decimal) {
        0 -> whole.toString()
        6 -> (whole + 1).toString()
        else -> "$whole.$decimal"
    }
}

private val MONTH_NAMES = arrayOf(
    "Jan", "Feb", "Mar", "Apr", "May", "Jun",
    "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
)

fun formatDisplayDate(rawDate: String): String {
    val trimmed = rawDate.trim()
    val match = Regex("""^(\d{4})-(\d{2})-(\d{2})""").find(trimmed) ?: return trimmed.ifBlank { "Date TBD" }
    val year = match.groupValues[1]
    val monthIndex = match.groupValues[2].toIntOrNull()?.minus(1) ?: return trimmed
    val day = match.groupValues[3].toIntOrNull() ?: return trimmed
    if (monthIndex !in MONTH_NAMES.indices) return trimmed
    return "$day ${MONTH_NAMES[monthIndex]} $year"
}

fun parseMatchTimestampMillis(dateTimeGmt: String?, date: String): Long {
    val utc = TimeZone.getTimeZone("UTC")
    if (!dateTimeGmt.isNullOrBlank()) {
        val clean = dateTimeGmt.trim().replace("Z", "")
        val patterns = listOf("yyyy-MM-dd'T'HH:mm:ss", "yyyy-MM-dd'T'HH:mm", "yyyy-MM-dd HH:mm:ss")
        for (pattern in patterns) {
            val parsed = runCatching {
                SimpleDateFormat(pattern, Locale.US).apply { timeZone = utc }.parse(clean)?.time
            }.getOrNull()
            if (parsed != null) return parsed
        }
    }
    if (date.isNotBlank()) {
        val match = Regex("""^(\d{4}-\d{2}-\d{2})""").find(date.trim())
        if (match != null) {
            return runCatching {
                SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = utc }
                    .parse(match.groupValues[1])?.time ?: 0L
            }.getOrDefault(0L)
        }
    }
    return 0L
}

private val KNOWN_TEAM_CODES = mapOf(
    "india" to "IND",
    "australia" to "AUS",
    "england" to "ENG",
    "new zealand" to "NZ",
    "south africa" to "SA",
    "pakistan" to "PAK",
    "sri lanka" to "SL",
    "west indies" to "WI",
    "bangladesh" to "BAN",
    "afghanistan" to "AFG",
    "ireland" to "IRE",
    "zimbabwe" to "ZIM",
    "netherlands" to "NED",
    "scotland" to "SCO",
    "nepal" to "NEP",
    "oman" to "OMA",
    "namibia" to "NAM",
    "united arab emirates" to "UAE",
    "united states of america" to "USA",
    "usa" to "USA",
    "canada" to "CAN",
    "papua new guinea" to "PNG",
    "hong kong" to "HK",
    "india women" to "INDW",
    "australia women" to "AUSW",
    "england women" to "ENGW",
    "south africa women" to "SAW",
    "new zealand women" to "NZW",
    "pakistan women" to "PAKW",
    "west indies women" to "WIW",
    "sri lanka women" to "SLW",
    "bangladesh women" to "BANW",
    "adelaide strikers" to "ADS",
    "melbourne stars" to "MLS",
    "melbourne renegades" to "MLR",
    "sydney sixers" to "SYS",
    "sydney thunder" to "SYT",
    "perth scorchers" to "PRS",
    "brisbane heat" to "BRH",
    "hobart hurricanes" to "HBH",
    "mumbai indians" to "MI",
    "chennai super kings" to "CSK",
    "royal challengers bengaluru" to "RCB",
    "royal challengers bangalore" to "RCB",
    "kolkata knight riders" to "KKR",
    "sunrisers hyderabad" to "SRH",
    "rajasthan royals" to "RR",
    "delhi capitals" to "DC",
    "punjab kings" to "PBKS",
    "gujarat titans" to "GT",
    "lucknow super giants" to "LSG"
)

fun teamInitials(teamName: String): String {
    val trimmed = teamName.trim()
    if (trimmed.isEmpty()) return "?"
    val normalized = trimmed.lowercase(Locale.US)
    KNOWN_TEAM_CODES[normalized]?.let { return it }

    val words = trimmed.split(Regex("""\s+""")).filter { it.isNotBlank() }
    return if (words.size >= 2) {
        words.take(3).joinToString("") { it.first().uppercaseChar().toString() }
    } else {
        trimmed.take(3).uppercase(Locale.US)
    }
}

fun isQuotaExceededMessage(message: String): Boolean {
    val lower = message.lowercase(Locale.US)
    return lower.contains("limit") ||
        lower.contains("quota") ||
        lower.contains("hits") ||
        lower.contains("blocked") ||
        lower.contains("exceeded") ||
        lower.contains("too many requests") ||
        lower.contains("rate")
}
