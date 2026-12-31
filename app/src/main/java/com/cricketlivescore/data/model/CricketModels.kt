package com.cricketlivescore.data.model

import kotlinx.serialization.Serializable
import java.util.Locale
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
data class MatchDto(
    val id: String = "",
    val name: String = "",
    val matchType: String = "",
    val status: String = "",
    val venue: String = "",
    val date: String = "",
    val dateTimeGMT: String? = null,
    val teams: List<String> = emptyList(),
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

enum class MatchFilter(val label: String) {
    ALL("All"),
    TEST("Test"),
    ODI("ODI"),
    T20I("T20I");

    fun matches(format: MatchFormat): Boolean = when (this) {
        ALL -> true
        TEST -> format == MatchFormat.TEST
        ODI -> format == MatchFormat.ODI
        T20I -> format == MatchFormat.T20I
    }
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

    val formattedOvers: String
        get() = formatOvers(overs)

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
    val teams: List<String>,
    val innings: List<InningScore>,
    val lifecycle: MatchLifecycle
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

    val displayDate: String
        get() = formatDisplayDate(date)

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
}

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
    val lifecycle = inferLifecycle(
        matchStarted = matchStarted,
        matchEnded = matchEnded,
        status = status,
        hasScores = mappedInnings.isNotEmpty()
    )
    return CricketMatch(
        id = id.ifBlank { "${name}_${date}_${matchType}" },
        name = name,
        format = format,
        rawMatchType = matchType,
        status = status.ifBlank { "Status unavailable" },
        venue = venue.ifBlank { "Venue TBD" },
        date = date,
        teams = teams.filter { it.isNotBlank() },
        innings = mappedInnings,
        lifecycle = lifecycle
    )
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
        // Fallback if API sends decimal overs rather than X.balls
        (overs * 6.0).roundToInt()
    }
    if (totalBalls <= 0) return null
    return runs * 6.0 / totalBalls
}

fun formatOvers(overs: Double): String {
    if (overs <= 0.0) return "0"
    val whole = floor(overs).toInt()
    val decimal = ((overs - whole) * 10.0).roundToInt()
    return if (decimal == 0) {
        whole.toString()
    } else if (decimal == 6) {
        (whole + 1).toString()
    } else {
        "$whole.$decimal"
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
    "india women" to "IND",
    "australia women" to "AUS",
    "england women" to "ENG",
    "south africa women" to "SA",
    "new zealand women" to "NZ",
    "pakistan women" to "PAK",
    "west indies women" to "WI",
    "sri lanka women" to "SL",
    "bangladesh women" to "BAN"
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
