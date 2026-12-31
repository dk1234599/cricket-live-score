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
data class ApiInfoDto(
    val hitsToday: Int? = null,
    val hitsLimit: Int? = null,
    val totalRows: Int? = null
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
    NEWS("News"),
    MORE("More")
}

enum class DetailTab(val label: String) {
    SCORECARD("Scorecard"),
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
    val innings: List<InningScore>,
    val lifecycle: MatchLifecycle,
    val category: MatchCategory,
    val isWomen: Boolean
) {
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
     * True when a match is actively live and not a stale completed/abandoned fixture.
     */
    fun isActivelyLive(nowMillis: Long): Boolean {
        if (lifecycle != MatchLifecycle.LIVE) return false
        val ts = sortTimestampMillis
        if (ts <= 0L) return true
        val maxAgeDays = if (format == MatchFormat.TEST) 10L else 5L
        val maxAgeMillis = maxAgeDays * MILLIS_PER_DAY
        return (nowMillis - ts) <= maxAgeMillis
    }
}

private const val MILLIS_PER_DAY = 24L * 60L * 60L * 1000L

data class MatchesResult(
    val matches: List<CricketMatch>,
    val quota: QuotaInfo?
)

fun MatchDto.toDomain(): CricketMatch {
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
    val lifecycle = inferLifecycle(
        matchStarted = matchStarted,
        matchEnded = matchEnded,
        status = status,
        hasScores = mappedInnings.isNotEmpty()
    )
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
        innings = mappedInnings,
        lifecycle = lifecycle,
        category = category,
        isWomen = isWomen
    )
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
            .filter { it.lifecycle == MatchLifecycle.RESULT || (it.lifecycle == MatchLifecycle.LIVE && !it.isActivelyLive(nowMillis)) }
            .sortedByDescending { it.sortTimestampMillis }

        MatchesTab.SCHEDULED -> matches
            .filter { it.lifecycle == MatchLifecycle.UPCOMING }
            .sortedBy { if (it.sortTimestampMillis > 0L) it.sortTimestampMillis else Long.MAX_VALUE }
    }

    return tabMatches.filter { categoryFilter.matches(it) }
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
    "ipl", "indian premier league", "bbl", "big bash", "wbbl", "wpl",
    "women's premier league", "psl", "pakistan super league", "cpl",
    "caribbean premier league", "sa20", "ilt20", "mlc", "major league cricket",
    "the hundred", "hundred", "lpl", "lanka premier league", "bpl",
    "bangladesh premier league", "super smash", "vitality blast", "t20 blast",
    "t10", "abu dhabi t10", "legends league", "global t20", "npl",
    "nepal premier league", "league", "premier"
)

private val LEAGUE_TEAM_KEYWORDS = listOf(
    "strikers", "stars", "hurricanes", "scorchers", "sixers", "thunder",
    "renegades", "heat", "super kings", "knight riders", "capitals", "royals",
    "royal challengers", "mumbai indians", "sunrisers", "super giants",
    "titans", "kings", "zalmi", "qalandars", "gladiators", "sultans",
    "patriots", "knight", "zouks", "tallawahs", "warrior", "amazon",
    "invincibles", "spirit", "rockets", "phoenix", "brave", "fire", "originals",
    "superchargers", "vipers", "gulf giants", "mi emirates", "mi cape town",
    "mi new york", "joburg", "durban", "paarl", "pretoria", "sunrisers eastern",
    "freedom", "unicorns", "orc", "knight riders"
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

    // Franchise leagues take priority when unmistakable league cues appear
    val hasLeagueKeyword = LEAGUE_KEYWORDS.any { combined.contains(it) }
    val hasLeagueTeam = LEAGUE_TEAM_KEYWORDS.any { teamsText.contains(it) }
    if (hasLeagueKeyword || hasLeagueTeam) {
        // Guard against "Premier" in domestic/country cups only if both teams are national sides
        val bothNational = teams.size >= 2 && teams.all {
            normalizeTeamForCountryMatch(it) in INTERNATIONAL_TEAMS
        }
        if (!bothNational) return MatchCategory.LEAGUE
    }

    // Domestic / youth / A-team / tour fixtures
    val hasDomesticKeyword = DOMESTIC_KEYWORDS.any { combined.contains(it) || teamsText.contains(it) }
    val allTeamsInternational = teams.size >= 2 && teams.all {
        normalizeTeamForCountryMatch(it) in INTERNATIONAL_TEAMS
    }
    if (hasDomesticKeyword && !allTeamsInternational) {
        return MatchCategory.DOMESTIC
    }

    // Clear international matches
    val hasIntlSeries = INTERNATIONAL_SERIES_KEYWORDS.any { combined.contains(it) }
    if (allTeamsInternational || (hasIntlSeries && !hasDomesticKeyword)) {
        return MatchCategory.INTERNATIONAL
    }

    // Fallback: Test/ODI between non-domestic teams defaults to Domestic if not recognized nations
    return MatchCategory.DOMESTIC
}

fun inferLifecycle(
    matchStarted: Boolean?,
    matchEnded: Boolean?,
    status: String,
    hasScores: Boolean
): MatchLifecycle {
    if (matchEnded == true) return MatchLifecycle.RESULT
    if (matchStarted == true && matchEnded == false) return MatchLifecycle.LIVE

    val s = status.trim().lowercase(Locale.US)
    val resultKeywords = listOf(
        " won ", "won by", "match tied", "tied", "draw", "drawn",
        "no result", "abandoned", "cancelled", "canceled", "ended", "concluded"
    )
    if (resultKeywords.any { s.contains(it) }) return MatchLifecycle.RESULT

    val liveKeywords = listOf(
        "in progress", "live", "need ", "needs ", "trail ", "trails ",
        "lead ", "leads ", "stumps", "lunch", "tea", "drinks", "innings break",
        "opt to ", "elected to ", "choose to ", "chose to ", "rain delay", "bad light",
        "delay", "interrupted", "day 1", "day 2", "day 3", "day 4", "day 5"
    )
    if (liveKeywords.any { s.contains(it) }) return MatchLifecycle.LIVE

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
    // International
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
    // Women International
    "india women" to "INDW",
    "australia women" to "AUSW",
    "england women" to "ENGW",
    "south africa women" to "SAW",
    "new zealand women" to "NZW",
    "pakistan women" to "PAKW",
    "west indies women" to "WIW",
    "sri lanka women" to "SLW",
    "bangladesh women" to "BANW",
    // Popular BBL / IPL / League teams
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
