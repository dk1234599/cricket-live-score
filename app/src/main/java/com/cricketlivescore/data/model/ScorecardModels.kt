package com.cricketlivescore.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// --- Full Match Scorecard DTOs (/v1/match_scorecard) ---

@Serializable
data class MatchScorecardResponse(
    val status: String = "",
    val data: MatchScorecardDataDto? = null,
    val reason: String? = null,
    val info: ApiInfoDto? = null
)

@Serializable
data class MatchScorecardDataDto(
    val id: String = "",
    val name: String = "",
    val matchType: String = "",
    val status: String = "",
    val venue: String = "",
    val date: String = "",
    val dateTimeGMT: String? = null,
    val tossWinner: String? = null,
    val tossChoice: String? = null,
    val matchWinner: String? = null,
    val playerOfTheMatch: String? = null,
    val playerOfTheSeries: String? = null,
    val playerOfSeries: String? = null,
    val manOfTheSeries: String? = null,
    val presentation: String? = null,
    val captainQuote: String? = null,
    val quote: String? = null,
    val quotes: List<String>? = null,
    val umpires: List<String>? = null,
    val referee: String? = null,
    val matchReferee: String? = null,
    val weather: String? = null,
    val series: String? = null,
    val teams: List<String> = emptyList(),
    val score: List<ScoreDto> = emptyList(),
    val scorecard: List<InningScorecardDto> = emptyList()
)

@Serializable
data class InningScorecardDto(
    val inning: String = "",
    val batting: List<BattingEntryDto> = emptyList(),
    val bowling: List<BowlingEntryDto> = emptyList(),
    val extras: ExtrasDto? = null,
    val totals: TotalsDto? = null,
    val didNotBat: List<PlayerRefDto>? = null,
    val yetToBat: List<PlayerRefDto>? = null
)

@Serializable
data class PlayerRefDto(
    val id: String = "",
    val name: String = ""
)

@Serializable
data class BattingEntryDto(
    val batsman: PlayerRefDto? = null,
    val dismissal: String? = null,
    @SerialName("dismissal-text")
    val dismissalText: String? = null,
    val r: Int = 0,
    val b: Int = 0,
    @SerialName("4s")
    val fours: Int = 0,
    @SerialName("6s")
    val sixes: Int = 0,
    val sr: Double = 0.0
)

@Serializable
data class BowlingEntryDto(
    val bowler: PlayerRefDto? = null,
    val o: Double = 0.0,
    val m: Int = 0,
    val r: Int = 0,
    val w: Int = 0,
    val eco: Double? = null,
    val econ: Double? = null
)

@Serializable
data class ExtrasDto(
    val r: Int? = null,
    val b: Int? = null,
    val lb: Int? = null,
    val w: Int? = null,
    val nb: Int? = null,
    val p: Int? = null
)

@Serializable
data class TotalsDto(
    @SerialName("R")
    val runs: Int? = null,
    @SerialName("O")
    val overs: Double? = null,
    @SerialName("W")
    val wickets: Int? = null,
    @SerialName("RR")
    val runRate: Double? = null
)

// --- Match Squad DTOs (/v1/match_squad) ---

@Serializable
data class MatchSquadResponse(
    val status: String = "",
    val data: List<TeamSquadDto>? = null,
    val reason: String? = null,
    val info: ApiInfoDto? = null
)

@Serializable
data class TeamSquadDto(
    val teamName: String = "",
    val shortname: String? = null,
    val players: List<SquadPlayerDto> = emptyList()
)

@Serializable
data class SquadPlayerDto(
    val id: String = "",
    val name: String = "",
    val role: String? = null,
    val battingStyle: String? = null,
    val bowlingStyle: String? = null,
    val playerImg: String? = null,
    val img: String? = null
)

data class SquadPlayer(
    val id: String,
    val name: String,
    val role: String = "",
    val battingStyle: String = "",
    val bowlingStyle: String = "",
    val imgUrl: String? = null
)

data class TeamSquad(
    val teamName: String,
    val shortName: String = "",
    val players: List<SquadPlayer> = emptyList()
)

data class MatchSquad(
    val matchId: String,
    val teams: List<TeamSquad> = emptyList()
)

// --- Player Search & Info DTOs (/v1/players, /v1/players_info) ---

@Serializable
data class PlayerSearchResponse(
    val status: String = "",
    val data: List<PlayerSearchItemDto>? = null,
    val reason: String? = null,
    val info: ApiInfoDto? = null
)

@Serializable
data class PlayerSearchItemDto(
    val id: String = "",
    val name: String = "",
    val country: String? = null
)

@Serializable
data class PlayerInfoResponse(
    val status: String = "",
    val data: PlayerInfoDto? = null,
    val reason: String? = null,
    val info: ApiInfoDto? = null
)

@Serializable
data class PlayerInfoDto(
    val id: String = "",
    val name: String = "",
    val dateOfBirth: String? = null,
    val role: String? = null,
    val battingStyle: String? = null,
    val bowlingStyle: String? = null,
    val placeOfBirth: String? = null,
    val country: String? = null,
    val stats: List<PlayerStatItemDto> = emptyList()
)

@Serializable
data class PlayerStatItemDto(
    val fn: String = "",
    val matchtype: String = "",
    val stat: String = "",
    val value: String = ""
)

// --- Domain Models ---

data class BattingRow(
    val playerId: String,
    val name: String,
    val dismissalText: String,
    val runs: Int,
    val balls: Int,
    val fours: Int,
    val sixes: Int,
    val strikeRate: Double
) {
    val isNotOut: Boolean
        get() = dismissalText.contains("not out", ignoreCase = true) ||
            dismissalText.contains("batting", ignoreCase = true)
}

data class BowlingRow(
    val playerId: String,
    val name: String,
    val overs: Double,
    val maidens: Int,
    val runs: Int,
    val wickets: Int,
    val economy: Double
)

data class InningExtras(
    val total: Int,
    val byes: Int,
    val legByes: Int,
    val wides: Int,
    val noBalls: Int,
    val penalty: Int
) {
    val breakdownText: String
        get() {
            val parts = buildList {
                if (byes > 0) add("b $byes")
                if (legByes > 0) add("lb $legByes")
                if (wides > 0) add("w $wides")
                if (noBalls > 0) add("nb $noBalls")
                if (penalty > 0) add("p $penalty")
            }
            return if (parts.isEmpty()) "$total" else "$total (${parts.joinToString(", ")})"
        }
}

enum class SquadPlayerSkill(val label: String) {
    BATTER("Batter"),
    BOWLER("Bowler"),
    ALL_ROUNDER("All-Rounder"),
    WICKETKEEPER("Wicketkeeper")
}

data class YetToBatPlayer(
    val playerId: String,
    val name: String,
    val skill: SquadPlayerSkill = SquadPlayerSkill.BATTER,
    val average: String = "—",
    val strikeRate: String = "—"
)

data class MatchStaticInfo(
    val matchId: String,
    val seriesName: String? = null,
    val venue: String? = null,
    val weather: String? = null,
    val umpires: List<String> = emptyList(),
    val matchReferee: String? = null,
    val tossSummary: String? = null
)

data class InningCard(
    val inning: String,
    val batting: List<BattingRow>,
    val bowling: List<BowlingRow>,
    val extras: InningExtras?,
    val totalRuns: Int?,
    val totalWickets: Int?,
    val totalOvers: Double?,
    val runRate: Double?,
    val yetToBat: List<YetToBatPlayer> = emptyList()
)

data class MatchScorecard(
    val matchId: String,
    val status: String,
    val venue: String?,
    val tossSummary: String?,
    val matchWinner: String?,
    val playerOfTheMatch: String?,
    val umpires: List<String>,
    val innings: List<InningCard>,
    val quota: QuotaInfo? = null,
    val fromCache: Boolean = false,
    val matchReferee: String? = null,
    val weather: String? = null,
    val seriesName: String? = null,
    val playerOfTheSeries: String? = null,
    val postMatchQuotes: List<String> = emptyList(),
    val fromArchive: Boolean = false
) {
    val hasDetailedTables: Boolean
        get() = innings.any { it.batting.isNotEmpty() || it.bowling.isNotEmpty() }

    fun toStaticInfo(fallbackSeries: String? = null, fallbackVenue: String? = null): MatchStaticInfo =
        MatchStaticInfo(
            matchId = matchId,
            seriesName = seriesName ?: fallbackSeries,
            venue = venue ?: fallbackVenue,
            weather = weather,
            umpires = umpires,
            matchReferee = matchReferee,
            tossSummary = tossSummary
        )
}

/**
 * Builds the continuous circular marquee ticker line shown on Featured Live cards:
 * Series/Trophy • Venue • Weather • Umpires & Match Referee • Toss Details.
 */
fun buildMarqueeTickerText(
    match: CricketMatch,
    staticInfo: MatchStaticInfo?
): String {
    val parts = mutableListOf<String>()
    val series = staticInfo?.seriesName?.takeIf { it.isNotBlank() }
        ?: match.seriesName?.takeIf { it.isNotBlank() }
    if (series != null) parts.add(series)

    val venue = staticInfo?.venue?.takeIf { it.isNotBlank() }
        ?: match.venue.takeIf { it.isNotBlank() && !it.equals("Venue TBA", ignoreCase = true) }
    if (venue != null) parts.add(venue)

    val weather = staticInfo?.weather?.takeIf { it.isNotBlank() }
        ?: inferWeatherFromConditions(match.conditions)
    if (weather != null) parts.add(weather)

    val officials = buildList {
        val umps = staticInfo?.umpires.orEmpty().filter { it.isNotBlank() }
        if (umps.isNotEmpty()) add("Umpires: ${umps.joinToString(", ")}")
        val ref = staticInfo?.matchReferee?.takeIf { it.isNotBlank() }
        if (ref != null) add("Referee: $ref")
    }
    if (officials.isNotEmpty()) parts.add(officials.joinToString(" • "))

    val toss = staticInfo?.tossSummary?.takeIf { it.isNotBlank() }
        ?: extractTossFromStatus(match.status)
    if (toss != null) parts.add("Toss: $toss")

    if (parts.isEmpty()) {
        parts.add(match.displayFormatLabel)
        parts.add(match.displayTitle)
    }
    return parts.joinToString("  •  ")
}

private fun inferWeatherFromConditions(conditions: List<MatchCondition>): String? {
    val labels = conditions.mapNotNull { cond ->
        when (cond) {
            MatchCondition.RAIN -> "Rain / Wet outfield"
            MatchCondition.CLOUDY -> "Overcast / Cloudy"
            MatchCondition.BAD_LIGHT -> "Bad light"
            else -> null
        }
    }
    return labels.takeIf { it.isNotEmpty() }?.joinToString(", ")
}

private fun extractTossFromStatus(status: String): String? {
    val l = status.lowercase()
    return if (l.contains("won the toss") || l.contains("opt to") || l.contains("opted to") || l.contains("elected to")) {
        status.trim()
    } else null
}

data class PlayerSearchItem(
    val id: String,
    val name: String,
    val country: String
)

data class PlayerFormatStats(
    val formatLabel: String,
    val matches: String = "-",
    val runs: String = "-",
    val average: String = "-",
    val strikeRate: String = "-",
    val wickets: String = "-",
    val economy: String = "-"
)

data class PlayerProfile(
    val id: String,
    val name: String,
    val country: String,
    val role: String,
    val battingStyle: String,
    val bowlingStyle: String,
    val dateOfBirth: String,
    val placeOfBirth: String,
    val formatStats: List<PlayerFormatStats>
)

fun MatchScorecardDataDto.toDomain(quota: QuotaInfo? = null): MatchScorecard {
    val tossText = when {
        !tossWinner.isNullOrBlank() && !tossChoice.isNullOrBlank() ->
            "$tossWinner opted to $tossChoice"
        !tossWinner.isNullOrBlank() -> "$tossWinner won the toss"
        else -> null
    }

    val cards = scorecard.map { dto ->
        val battingRows = dto.batting.mapNotNull { b ->
            val pName = b.batsman?.name?.trim().orEmpty()
            if (pName.isEmpty()) return@mapNotNull null
            val dismissal = b.dismissalText?.trim()?.takeIf { it.isNotEmpty() }
                ?: b.dismissal?.trim()?.takeIf { it.isNotEmpty() }
                ?: "batting"
            BattingRow(
                playerId = b.batsman?.id.orEmpty(),
                name = pName,
                dismissalText = dismissal,
                runs = b.r,
                balls = b.b,
                fours = b.fours,
                sixes = b.sixes,
                strikeRate = b.sr
            )
        }
        val bowlingRows = dto.bowling.mapNotNull { bw ->
            val pName = bw.bowler?.name?.trim().orEmpty()
            if (pName.isEmpty()) return@mapNotNull null
            BowlingRow(
                playerId = bw.bowler?.id.orEmpty(),
                name = pName,
                overs = bw.o,
                maidens = bw.m,
                runs = bw.r,
                wickets = bw.w,
                economy = bw.eco ?: bw.econ ?: calculateRunRate(bw.r, bw.o) ?: 0.0
            )
        }
        val extras = dto.extras?.let { e ->
            InningExtras(
                total = e.r ?: ((e.b ?: 0) + (e.lb ?: 0) + (e.w ?: 0) + (e.nb ?: 0) + (e.p ?: 0)),
                byes = e.b ?: 0,
                legByes = e.lb ?: 0,
                wides = e.w ?: 0,
                noBalls = e.nb ?: 0,
                penalty = e.p ?: 0
            )
        }
        val apiYetToBat = (dto.didNotBat.orEmpty() + dto.yetToBat.orEmpty())
            .filter { it.name.isNotBlank() }
            .distinctBy { it.name.trim().lowercase() }
            .map { ref ->
                YetToBatPlayer(
                    playerId = ref.id,
                    name = ref.name.trim(),
                    skill = SquadPlayerSkill.BATTER
                )
            }
        InningCard(
            inning = dto.inning.trim().ifBlank { "Innings" },
            batting = battingRows,
            bowling = bowlingRows,
            extras = extras,
            totalRuns = dto.totals?.runs,
            totalWickets = dto.totals?.wickets,
            totalOvers = dto.totals?.overs,
            runRate = dto.totals?.runRate,
            yetToBat = apiYetToBat
        )
    }

    val potSeries = (playerOfTheSeries ?: playerOfSeries ?: manOfTheSeries)
        ?.trim()?.takeIf { it.isNotEmpty() }
    val extractedQuotes = buildList {
        captainQuote?.trim()?.takeIf { it.isNotEmpty() }?.let { add(it) }
        quote?.trim()?.takeIf { it.isNotEmpty() }?.let { add(it) }
        presentation?.trim()?.takeIf { it.isNotEmpty() }?.let { add(it) }
        quotes.orEmpty().map { it.trim() }.filter { it.isNotEmpty() }.forEach { add(it) }
    }.distinct()

    return MatchScorecard(
        matchId = id,
        status = status,
        venue = venue.trim().takeIf { it.isNotEmpty() },
        tossSummary = tossText,
        matchWinner = matchWinner?.trim()?.takeIf { it.isNotEmpty() },
        playerOfTheMatch = playerOfTheMatch?.trim()?.takeIf { it.isNotEmpty() },
        umpires = umpires.orEmpty().filter { it.isNotBlank() },
        innings = cards,
        quota = quota,
        matchReferee = (matchReferee ?: referee)?.trim()?.takeIf { it.isNotEmpty() },
        weather = weather?.trim()?.takeIf { it.isNotEmpty() },
        seriesName = series?.trim()?.takeIf { it.isNotEmpty() },
        playerOfTheSeries = potSeries,
        postMatchQuotes = extractedQuotes
    )
}

fun PlayerInfoDto.toDomain(): PlayerProfile {
    val grouped = stats.groupBy { it.matchtype.trim().lowercase() }
    val formatOrder = listOf("test" to "TEST", "odi" to "ODI", "t20i" to "T20I", "t20" to "T20")
    val rows = formatOrder.mapNotNull { (key, label) ->
        val entries = grouped[key] ?: return@mapNotNull null
        fun find(fn: String, stat: String): String? =
            entries.firstOrNull {
                it.fn.equals(fn, ignoreCase = true) && it.stat.trim().equals(stat, ignoreCase = true)
            }?.value?.trim()?.takeIf { it.isNotEmpty() }

        PlayerFormatStats(
            formatLabel = label,
            matches = find("batting", "m") ?: find("bowling", "m") ?: "-",
            runs = find("batting", "runs") ?: "-",
            average = find("batting", "avg") ?: "-",
            strikeRate = find("batting", "sr") ?: "-",
            wickets = find("bowling", "wkts") ?: "-",
            economy = find("bowling", "econ") ?: "-"
        )
    }

    return PlayerProfile(
        id = id,
        name = name.ifBlank { "Unknown Player" },
        country = country?.trim().orEmpty(),
        role = role?.trim().orEmpty(),
        battingStyle = battingStyle?.trim().orEmpty(),
        bowlingStyle = bowlingStyle?.trim().orEmpty(),
        dateOfBirth = dateOfBirth?.trim().orEmpty(),
        placeOfBirth = placeOfBirth?.trim().orEmpty(),
        formatStats = rows
    )
}
