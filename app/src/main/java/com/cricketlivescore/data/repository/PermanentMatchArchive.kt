// Developed and designed by Dharam Karhana (Dk / dharamkarhana)
package com.cricketlivescore.data.repository

import android.content.Context
import com.cricketlivescore.data.model.BattingRow
import com.cricketlivescore.data.model.BowlingRow
import com.cricketlivescore.data.model.CricketMatch
import com.cricketlivescore.data.model.InningCard
import com.cricketlivescore.data.model.InningExtras
import com.cricketlivescore.data.model.InningScore
import com.cricketlivescore.data.model.MatchCategory
import com.cricketlivescore.data.model.MatchFormat
import com.cricketlivescore.data.model.MatchLifecycle
import com.cricketlivescore.data.model.MatchScorecard
import com.cricketlivescore.data.model.QuotaInfo
import com.cricketlivescore.data.model.SquadPlayerSkill
import com.cricketlivescore.data.model.YetToBatPlayer
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.security.MessageDigest

/**
 * Permanent, non-expiring local archive for finished/seen matches and full scorecards.
 * Never prunes or overwrites detailed archived scorecards with empty/partial payloads.
 */
interface PermanentMatchArchive {
    fun saveMatch(match: CricketMatch, nowMillis: Long = System.currentTimeMillis())
    fun saveMatches(matches: List<CricketMatch>, nowMillis: Long = System.currentTimeMillis()) {
        matches.forEach { saveMatch(it, nowMillis) }
    }
    fun loadMatch(matchId: String): CricketMatch?
    fun loadAllMatches(): List<CricketMatch>
    fun saveScorecard(matchId: String, scorecard: MatchScorecard, nowMillis: Long = System.currentTimeMillis())
    fun loadScorecard(matchId: String): MatchScorecard?
    fun archivedMatchCount(): Int
    fun archivedScorecardCount(): Int
}

object NoOpPermanentMatchArchive : PermanentMatchArchive {
    override fun saveMatch(match: CricketMatch, nowMillis: Long) = Unit
    override fun loadMatch(matchId: String): CricketMatch? = null
    override fun loadAllMatches(): List<CricketMatch> = emptyList()
    override fun saveScorecard(matchId: String, scorecard: MatchScorecard, nowMillis: Long) = Unit
    override fun loadScorecard(matchId: String): MatchScorecard? = null
    override fun archivedMatchCount(): Int = 0
    override fun archivedScorecardCount(): Int = 0
}

/**
 * In-memory implementation useful for unit tests.
 */
class InMemoryPermanentMatchArchive : PermanentMatchArchive {
    private val matches = LinkedHashMap<String, CricketMatch>()
    private val scorecards = LinkedHashMap<String, MatchScorecard>()

    override fun saveMatch(match: CricketMatch, nowMillis: Long) {
        if (match.id.isBlank()) return
        val existing = matches[match.id]
        matches[match.id] = mergeArchivedMatch(existing, match)
    }

    override fun loadMatch(matchId: String): CricketMatch? = matches[matchId]

    override fun loadAllMatches(): List<CricketMatch> = matches.values.toList()

    override fun saveScorecard(matchId: String, scorecard: MatchScorecard, nowMillis: Long) {
        if (matchId.isBlank()) return
        val existing = scorecards[matchId]
        // Never squash a detailed archived scorecard with an empty/partial response
        if (existing != null && existing.hasDetailedTables && !scorecard.hasDetailedTables) return
        scorecards[matchId] = scorecard.copy(fromArchive = true)
    }

    override fun loadScorecard(matchId: String): MatchScorecard? = scorecards[matchId]?.copy(fromArchive = true)

    override fun archivedMatchCount(): Int = matches.size

    override fun archivedScorecardCount(): Int = scorecards.size
}

/**
 * Disk-backed permanent JSON archive stored under `context.filesDir/cricket_archive/`.
 * Uses `kotlinx.serialization.json` with atomic temp-file writes and NO automatic expiration.
 */
class FilePermanentMatchArchive(
    private val archiveDir: File
) : PermanentMatchArchive {

    constructor(context: Context) : this(File(context.applicationContext.filesDir, ARCHIVE_DIR_NAME))

    private val scorecardsDir = File(archiveDir, "scorecards")
    private val matchesIndexFile = File(archiveDir, "matches_index.json")
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val lock = Any()
    private var matchesCache: LinkedHashMap<String, CricketMatch>? = null

    private fun ensureDirs() {
        if (!archiveDir.exists()) archiveDir.mkdirs()
        if (!scorecardsDir.exists()) scorecardsDir.mkdirs()
    }

    private fun loadIndexLocked(): LinkedHashMap<String, CricketMatch> {
        matchesCache?.let { return it }
        ensureDirs()
        val map = LinkedHashMap<String, CricketMatch>()
        if (matchesIndexFile.exists()) {
            runCatching {
                val raw = matchesIndexFile.readText(Charsets.UTF_8)
                if (raw.isNotBlank()) {
                    val list = json.decodeFromString<List<ArchivedMatchJson>>(raw)
                    list.forEach { dto ->
                        if (dto.id.isNotBlank()) {
                            map[dto.id] = dto.toDomain()
                        }
                    }
                }
            }
        }
        matchesCache = map
        return map
    }

    private fun persistIndexLocked(map: Map<String, CricketMatch>) {
        runCatching {
            ensureDirs()
            val payload = json.encodeToString(map.values.map { it.toArchiveJson() })
            writeAtomically(matchesIndexFile, payload)
        }
    }

    override fun saveMatch(match: CricketMatch, nowMillis: Long) {
        if (match.id.isBlank()) return
        synchronized(lock) {
            val map = loadIndexLocked()
            val merged = mergeArchivedMatch(map[match.id], match)
            if (map[match.id] != merged) {
                map[match.id] = merged
                persistIndexLocked(map)
            }
        }
    }

    override fun saveMatches(matches: List<CricketMatch>, nowMillis: Long) {
        if (matches.isEmpty()) return
        synchronized(lock) {
            val map = loadIndexLocked()
            var changed = false
            matches.forEach { incoming ->
                if (incoming.id.isNotBlank()) {
                    val merged = mergeArchivedMatch(map[incoming.id], incoming)
                    if (map[incoming.id] != merged) {
                        map[incoming.id] = merged
                        changed = true
                    }
                }
            }
            if (changed) {
                persistIndexLocked(map)
            }
        }
    }

    override fun loadMatch(matchId: String): CricketMatch? = synchronized(lock) {
        loadIndexLocked()[matchId]
    }

    override fun loadAllMatches(): List<CricketMatch> = synchronized(lock) {
        loadIndexLocked().values.toList()
    }

    override fun saveScorecard(matchId: String, scorecard: MatchScorecard, nowMillis: Long) {
        if (matchId.isBlank()) return
        synchronized(lock) {
            ensureDirs()
            val target = scorecardFile(matchId)
            if (target.exists()) {
                val existing = readScorecardFile(target)
                // Never overwrite a rich archived scorecard with an empty/partial payload
                if (existing != null && existing.hasDetailedTables && !scorecard.hasDetailedTables) {
                    return
                }
            }
            runCatching {
                val encoded = json.encodeToString(scorecard.toArchiveJson(nowMillis))
                writeAtomically(target, encoded)
            }
        }
    }

    override fun loadScorecard(matchId: String): MatchScorecard? {
        if (matchId.isBlank()) return null
        return synchronized(lock) {
            val target = scorecardFile(matchId)
            if (!target.exists()) return null
            readScorecardFile(target)?.copy(fromCache = true, fromArchive = true)
        }
    }

    override fun archivedMatchCount(): Int = synchronized(lock) {
        loadIndexLocked().size
    }

    override fun archivedScorecardCount(): Int = synchronized(lock) {
        if (!scorecardsDir.exists()) return 0
        scorecardsDir.listFiles { f -> f.isFile && f.name.endsWith(".json") }?.size ?: 0
    }

    private fun readScorecardFile(file: File): MatchScorecard? = runCatching {
        val raw = file.readText(Charsets.UTF_8)
        if (raw.isBlank()) return null
        json.decodeFromString<ArchivedScorecardJson>(raw).toDomain()
    }.getOrNull()

    private fun scorecardFile(matchId: String): File {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(matchId.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
            .take(32)
        return File(scorecardsDir, "sc_$digest.json")
    }

    private fun writeAtomically(target: File, content: String) {
        val tmp = File(target.parentFile, "${target.name}.tmp")
        tmp.writeText(content, Charsets.UTF_8)
        if (!tmp.renameTo(target)) {
            target.writeText(content, Charsets.UTF_8)
            tmp.delete()
        }
    }

    companion object {
        private const val ARCHIVE_DIR_NAME = "cricket_archive"
    }
}

/**
 * Merges an incoming feed match with any permanently archived version so richer completed data
 * (innings, logo URLs, series name, terminal RESULT lifecycle) is never squashed or downgraded.
 */
internal fun mergeArchivedMatch(existing: CricketMatch?, incoming: CricketMatch): CricketMatch {
    if (existing == null) return incoming
    val keepExistingLifecycle = existing.lifecycle == MatchLifecycle.RESULT &&
        incoming.lifecycle != MatchLifecycle.RESULT
    val keepExistingInnings = existing.innings.size > incoming.innings.size ||
        (existing.innings.size == incoming.innings.size &&
            existing.innings.sumOf { it.runs } > incoming.innings.sumOf { it.runs } &&
            incoming.lifecycle == MatchLifecycle.RESULT)
    return incoming.copy(
        venue = incoming.venue.takeIf { it.isNotBlank() && !it.equals("Venue TBD", ignoreCase = true) }
            ?: existing.venue,
        seriesName = incoming.seriesName ?: existing.seriesName,
        dateTimeGmt = incoming.dateTimeGmt ?: existing.dateTimeGmt,
        teamShortCodes = existing.teamShortCodes + incoming.teamShortCodes,
        teamLogoUrls = existing.teamLogoUrls + incoming.teamLogoUrls,
        innings = if (keepExistingInnings) existing.innings else incoming.innings,
        lifecycle = if (keepExistingLifecycle) existing.lifecycle else incoming.lifecycle,
        status = if (keepExistingLifecycle) existing.status else incoming.status
    )
}

@Serializable
private data class ArchivedInningScoreJson(
    val runs: Int = 0,
    val wickets: Int = 0,
    val overs: Double = 0.0,
    val inning: String = ""
)

@Serializable
private data class ArchivedMatchJson(
    val id: String = "",
    val name: String = "",
    val format: String = MatchFormat.OTHER.name,
    val rawMatchType: String = "",
    val status: String = "",
    val venue: String = "",
    val date: String = "",
    val dateTimeGmt: String? = null,
    val seriesName: String? = null,
    val teams: List<String> = emptyList(),
    val teamShortCodes: Map<String, String> = emptyMap(),
    val teamLogoUrls: Map<String, String> = emptyMap(),
    val innings: List<ArchivedInningScoreJson> = emptyList(),
    val lifecycle: String = MatchLifecycle.UPCOMING.name,
    val category: String = MatchCategory.INTERNATIONAL.name,
    val isWomen: Boolean = false,
    val sourceTag: String = "archive"
)

@Serializable
private data class ArchivedExtrasJson(
    val total: Int = 0,
    val byes: Int = 0,
    val legByes: Int = 0,
    val wides: Int = 0,
    val noBalls: Int = 0,
    val penalty: Int = 0
)

@Serializable
private data class ArchivedBattingJson(
    val playerId: String = "",
    val name: String = "",
    val dismissalText: String = "",
    val runs: Int = 0,
    val balls: Int = 0,
    val fours: Int = 0,
    val sixes: Int = 0,
    val strikeRate: Double = 0.0
)

@Serializable
private data class ArchivedBowlingJson(
    val playerId: String = "",
    val name: String = "",
    val overs: Double = 0.0,
    val maidens: Int = 0,
    val runs: Int = 0,
    val wickets: Int = 0,
    val economy: Double = 0.0
)

@Serializable
private data class ArchivedYetToBatJson(
    val playerId: String = "",
    val name: String = "",
    val skill: String = SquadPlayerSkill.BATTER.name,
    val average: String = "—",
    val strikeRate: String = "—"
)

@Serializable
private data class ArchivedInningCardJson(
    val inning: String = "",
    val batting: List<ArchivedBattingJson> = emptyList(),
    val bowling: List<ArchivedBowlingJson> = emptyList(),
    val extras: ArchivedExtrasJson? = null,
    val totalRuns: Int? = null,
    val totalWickets: Int? = null,
    val totalOvers: Double? = null,
    val runRate: Double? = null,
    val yetToBat: List<ArchivedYetToBatJson> = emptyList()
)

@Serializable
private data class ArchivedScorecardJson(
    val archivedAtMillis: Long = 0L,
    val matchId: String = "",
    val status: String = "",
    val venue: String? = null,
    val tossSummary: String? = null,
    val matchWinner: String? = null,
    val playerOfTheMatch: String? = null,
    val playerOfTheSeries: String? = null,
    val postMatchQuotes: List<String> = emptyList(),
    val umpires: List<String> = emptyList(),
    val matchReferee: String? = null,
    val weather: String? = null,
    val seriesName: String? = null,
    val hitsToday: Int? = null,
    val hitsLimit: Int? = null,
    val innings: List<ArchivedInningCardJson> = emptyList()
)

private fun CricketMatch.toArchiveJson(): ArchivedMatchJson = ArchivedMatchJson(
    id = id,
    name = name,
    format = format.name,
    rawMatchType = rawMatchType,
    status = status,
    venue = venue,
    date = date,
    dateTimeGmt = dateTimeGmt,
    seriesName = seriesName,
    teams = teams,
    teamShortCodes = teamShortCodes,
    teamLogoUrls = teamLogoUrls,
    innings = innings.map { ArchivedInningScoreJson(it.runs, it.wickets, it.overs, it.inning) },
    lifecycle = lifecycle.name,
    category = category.name,
    isWomen = isWomen,
    sourceTag = sourceTag
)

private fun ArchivedMatchJson.toDomain(): CricketMatch = CricketMatch(
    id = id,
    name = name,
    format = runCatching { MatchFormat.valueOf(format) }.getOrDefault(MatchFormat.OTHER),
    rawMatchType = rawMatchType,
    status = status,
    venue = venue,
    date = date,
    dateTimeGmt = dateTimeGmt,
    seriesName = seriesName,
    teams = teams,
    teamShortCodes = teamShortCodes,
    teamLogoUrls = teamLogoUrls,
    innings = innings.map { InningScore(it.runs, it.wickets, it.overs, it.inning) },
    lifecycle = runCatching { MatchLifecycle.valueOf(lifecycle) }.getOrDefault(MatchLifecycle.RESULT),
    category = runCatching { MatchCategory.valueOf(category) }.getOrDefault(MatchCategory.INTERNATIONAL),
    isWomen = isWomen,
    sourceTag = sourceTag
)

private fun MatchScorecard.toArchiveJson(archivedAtMillis: Long): ArchivedScorecardJson = ArchivedScorecardJson(
    archivedAtMillis = archivedAtMillis,
    matchId = matchId,
    status = status,
    venue = venue,
    tossSummary = tossSummary,
    matchWinner = matchWinner,
    playerOfTheMatch = playerOfTheMatch,
    playerOfTheSeries = playerOfTheSeries,
    postMatchQuotes = postMatchQuotes,
    umpires = umpires,
    matchReferee = matchReferee,
    weather = weather,
    seriesName = seriesName,
    hitsToday = quota?.hitsToday,
    hitsLimit = quota?.hitsLimit,
    innings = innings.map { inn ->
        ArchivedInningCardJson(
            inning = inn.inning,
            batting = inn.batting.map { b ->
                ArchivedBattingJson(b.playerId, b.name, b.dismissalText, b.runs, b.balls, b.fours, b.sixes, b.strikeRate)
            },
            bowling = inn.bowling.map { bw ->
                ArchivedBowlingJson(bw.playerId, bw.name, bw.overs, bw.maidens, bw.runs, bw.wickets, bw.economy)
            },
            extras = inn.extras?.let { e ->
                ArchivedExtrasJson(e.total, e.byes, e.legByes, e.wides, e.noBalls, e.penalty)
            },
            totalRuns = inn.totalRuns,
            totalWickets = inn.totalWickets,
            totalOvers = inn.totalOvers,
            runRate = inn.runRate,
            yetToBat = inn.yetToBat.map { y ->
                ArchivedYetToBatJson(y.playerId, y.name, y.skill.name, y.average, y.strikeRate)
            }
        )
    }
)

private fun ArchivedScorecardJson.toDomain(): MatchScorecard = MatchScorecard(
    matchId = matchId,
    status = status,
    venue = venue,
    tossSummary = tossSummary,
    matchWinner = matchWinner,
    playerOfTheMatch = playerOfTheMatch,
    umpires = umpires,
    innings = innings.map { inn ->
        InningCard(
            inning = inn.inning,
            batting = inn.batting.map { b ->
                BattingRow(b.playerId, b.name, b.dismissalText, b.runs, b.balls, b.fours, b.sixes, b.strikeRate)
            },
            bowling = inn.bowling.map { bw ->
                BowlingRow(bw.playerId, bw.name, bw.overs, bw.maidens, bw.runs, bw.wickets, bw.economy)
            },
            extras = inn.extras?.let { e ->
                InningExtras(e.total, e.byes, e.legByes, e.wides, e.noBalls, e.penalty)
            },
            totalRuns = inn.totalRuns,
            totalWickets = inn.totalWickets,
            totalOvers = inn.totalOvers,
            runRate = inn.runRate,
            yetToBat = inn.yetToBat.map { y ->
                YetToBatPlayer(
                    playerId = y.playerId,
                    name = y.name,
                    skill = runCatching { SquadPlayerSkill.valueOf(y.skill) }.getOrDefault(SquadPlayerSkill.BATTER),
                    average = y.average,
                    strikeRate = y.strikeRate
                )
            }
        )
    },
    quota = if (hitsToday != null && hitsLimit != null) QuotaInfo(hitsToday, hitsLimit) else null,
    fromCache = true,
    matchReferee = matchReferee,
    weather = weather,
    seriesName = seriesName,
    playerOfTheSeries = playerOfTheSeries,
    postMatchQuotes = postMatchQuotes,
    fromArchive = true
)
