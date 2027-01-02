// Developed and designed by Dharam Karhana (Dk / dharamkarhana)
package com.cricketlivescore.data.repository

import android.content.Context
import com.cricketlivescore.data.model.ActiveApiSource
import com.cricketlivescore.data.model.BallEventType
import com.cricketlivescore.data.model.BattingRow
import com.cricketlivescore.data.model.BowlingRow
import com.cricketlivescore.data.model.CommentaryBall
import com.cricketlivescore.data.model.CricketMatch
import com.cricketlivescore.data.model.InningCard
import com.cricketlivescore.data.model.InningExtras
import com.cricketlivescore.data.model.InningScore
import com.cricketlivescore.data.model.MatchCategory
import com.cricketlivescore.data.model.MatchCommentary
import com.cricketlivescore.data.model.MatchFormat
import com.cricketlivescore.data.model.MatchLifecycle
import com.cricketlivescore.data.model.MatchScorecard
import com.cricketlivescore.data.model.MatchesResult
import com.cricketlivescore.data.model.QuotaInfo
import org.json.JSONArray
import org.json.JSONObject

data class PersistedEntry<T>(
    val value: T,
    val storedAtMillis: Long
)

interface LocalCricketCache {
    fun saveMatches(key: String, result: MatchesResult, storedAtMillis: Long)
    fun loadMatches(key: String): PersistedEntry<MatchesResult>?
    fun saveScorecard(matchId: String, scorecard: MatchScorecard, storedAtMillis: Long)
    fun loadScorecard(matchId: String): PersistedEntry<MatchScorecard>?
    fun saveCommentary(matchId: String, commentary: MatchCommentary, storedAtMillis: Long)
    fun loadCommentary(matchId: String): PersistedEntry<MatchCommentary>?
    fun saveStaticMatchInfo(info: com.cricketlivescore.data.model.MatchStaticInfo) = Unit
    fun loadStaticMatchInfo(matchId: String): com.cricketlivescore.data.model.MatchStaticInfo? = null
    fun loadAllStaticMatchInfo(): Map<String, com.cricketlivescore.data.model.MatchStaticInfo> = emptyMap()
    fun saveMatchSquad(squad: com.cricketlivescore.data.model.MatchSquad) = Unit
    fun loadMatchSquad(matchId: String): com.cricketlivescore.data.model.MatchSquad? = null
}

object NoOpLocalCricketCache : LocalCricketCache {
    override fun saveMatches(key: String, result: MatchesResult, storedAtMillis: Long) = Unit
    override fun loadMatches(key: String): PersistedEntry<MatchesResult>? = null
    override fun saveScorecard(matchId: String, scorecard: MatchScorecard, storedAtMillis: Long) = Unit
    override fun loadScorecard(matchId: String): PersistedEntry<MatchScorecard>? = null
    override fun saveCommentary(matchId: String, commentary: MatchCommentary, storedAtMillis: Long) = Unit
    override fun loadCommentary(matchId: String): PersistedEntry<MatchCommentary>? = null
}

/**
 * SharedPreferences-backed local cache persisting match lists, scorecards, and commentary with
 * timestamps so tab switches, reopening matches, and cold launches within 3 minutes use 0 API hits.
 */
class SharedPrefsLocalCricketCache(
    context: Context
) : LocalCricketCache {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun saveMatches(key: String, result: MatchesResult, storedAtMillis: Long) {
        runCatching {
            val obj = JSONObject().apply {
                put("ts", storedAtMillis)
                put("sourceLabel", result.activeSourceLabel)
                put("keySource", result.activeKeySource.name)
                put("hasMore", result.hasMore)
                put("nextOffset", result.nextOffset)
                putOpt("fallbackNotice", result.fallbackNotice)
                result.quota?.let { q ->
                    put("hitsToday", q.hitsToday)
                    put("hitsLimit", q.hitsLimit)
                }
                val arr = JSONArray()
                result.matches.forEach { arr.put(it.toJson()) }
                put("matches", arr)
            }
            prefs.edit().putString("matches_$key", obj.toString()).apply()
        }
    }

    override fun loadMatches(key: String): PersistedEntry<MatchesResult>? {
        return runCatching {
            val raw = prefs.getString("matches_$key", null) ?: return null
            val obj = JSONObject(raw)
            val ts = obj.optLong("ts", 0L)
            val matchesArr = obj.optJSONArray("matches") ?: JSONArray()
            val matches = buildList {
                for (i in 0 until matchesArr.length()) {
                    matchesArr.optJSONObject(i)?.let { add(it.toCricketMatch()) }
                }
            }
            if (matches.isEmpty()) return null
            val quota = if (obj.has("hitsToday") && obj.has("hitsLimit")) {
                QuotaInfo(obj.optInt("hitsToday"), obj.optInt("hitsLimit"))
            } else null
            val keySource = runCatching {
                ActiveApiSource.valueOf(obj.optString("keySource", ActiveApiSource.PRIMARY_KEY.name))
            }.getOrDefault(ActiveApiSource.PRIMARY_KEY)
            PersistedEntry(
                value = MatchesResult(
                    matches = matches,
                    quota = quota,
                    activeSourceLabel = obj.optString("sourceLabel", "Cached"),
                    fromCache = true,
                    activeKeySource = keySource,
                    hasMore = obj.optBoolean("hasMore", false),
                    nextOffset = obj.optInt("nextOffset", matches.size),
                    fallbackNotice = obj.optString("fallbackNotice").takeIf { it.isNotBlank() && it != "null" }
                ),
                storedAtMillis = ts
            )
        }.getOrNull()
    }

    override fun saveScorecard(matchId: String, scorecard: MatchScorecard, storedAtMillis: Long) {
        runCatching {
            val obj = JSONObject().apply {
                put("ts", storedAtMillis)
                put("matchId", scorecard.matchId)
                put("status", scorecard.status)
                putOpt("venue", scorecard.venue)
                putOpt("toss", scorecard.tossSummary)
                putOpt("winner", scorecard.matchWinner)
                putOpt("potm", scorecard.playerOfTheMatch)
                putOpt("pots", scorecard.playerOfTheSeries)
                put("quotes", JSONArray(scorecard.postMatchQuotes))
                put("umpires", JSONArray(scorecard.umpires))
                putOpt("referee", scorecard.matchReferee)
                putOpt("weather", scorecard.weather)
                putOpt("seriesName", scorecard.seriesName)
                scorecard.quota?.let { q ->
                    put("hitsToday", q.hitsToday)
                    put("hitsLimit", q.hitsLimit)
                }
                val innArr = JSONArray()
                scorecard.innings.forEach { inn -> innArr.put(inn.toJson()) }
                put("innings", innArr)
            }
            prefs.edit().putString("sc_$matchId", obj.toString()).apply()
            saveStaticMatchInfo(scorecard.toStaticInfo())
        }
    }

    override fun loadScorecard(matchId: String): PersistedEntry<MatchScorecard>? {
        return runCatching {
            val raw = prefs.getString("sc_$matchId", null) ?: return null
            val obj = JSONObject(raw)
            val ts = obj.optLong("ts", 0L)
            val umpires = buildList {
                val uArr = obj.optJSONArray("umpires") ?: JSONArray()
                for (i in 0 until uArr.length()) add(uArr.optString(i))
            }
            val quotes = buildList {
                val qArr = obj.optJSONArray("quotes") ?: JSONArray()
                for (i in 0 until qArr.length()) {
                    val q = qArr.optString(i)
                    if (q.isNotBlank()) add(q)
                }
            }
            val innings = buildList {
                val iArr = obj.optJSONArray("innings") ?: JSONArray()
                for (i in 0 until iArr.length()) {
                    iArr.optJSONObject(i)?.let { add(it.toInningCard()) }
                }
            }
            val quota = if (obj.has("hitsToday") && obj.has("hitsLimit")) {
                QuotaInfo(obj.optInt("hitsToday"), obj.optInt("hitsLimit"))
            } else null
            PersistedEntry(
                value = MatchScorecard(
                    matchId = obj.optString("matchId", matchId),
                    status = obj.optString("status"),
                    venue = obj.optString("venue").takeIf { it.isNotBlank() && it != "null" },
                    tossSummary = obj.optString("toss").takeIf { it.isNotBlank() && it != "null" },
                    matchWinner = obj.optString("winner").takeIf { it.isNotBlank() && it != "null" },
                    playerOfTheMatch = obj.optString("potm").takeIf { it.isNotBlank() && it != "null" },
                    umpires = umpires,
                    innings = innings,
                    quota = quota,
                    fromCache = true,
                    matchReferee = obj.optString("referee").takeIf { it.isNotBlank() && it != "null" },
                    weather = obj.optString("weather").takeIf { it.isNotBlank() && it != "null" },
                    seriesName = obj.optString("seriesName").takeIf { it.isNotBlank() && it != "null" },
                    playerOfTheSeries = obj.optString("pots").takeIf { it.isNotBlank() && it != "null" },
                    postMatchQuotes = quotes
                ),
                storedAtMillis = ts
            )
        }.getOrNull()
    }

    override fun saveStaticMatchInfo(info: com.cricketlivescore.data.model.MatchStaticInfo) {
        runCatching {
            val obj = JSONObject().apply {
                put("matchId", info.matchId)
                putOpt("seriesName", info.seriesName)
                putOpt("venue", info.venue)
                putOpt("weather", info.weather)
                put("umpires", JSONArray(info.umpires))
                putOpt("matchReferee", info.matchReferee)
                putOpt("tossSummary", info.tossSummary)
            }
            prefs.edit().putString("static_${info.matchId}", obj.toString()).apply()
        }
    }

    override fun loadStaticMatchInfo(matchId: String): com.cricketlivescore.data.model.MatchStaticInfo? {
        return runCatching {
            val raw = prefs.getString("static_$matchId", null) ?: return null
            JSONObject(raw).toMatchStaticInfo(matchId)
        }.getOrNull()
    }

    override fun loadAllStaticMatchInfo(): Map<String, com.cricketlivescore.data.model.MatchStaticInfo> {
        return runCatching {
            buildMap {
                prefs.all.forEach { (key, value) ->
                    if (key.startsWith("static_") && value is String) {
                        val id = key.removePrefix("static_")
                        runCatching { JSONObject(value).toMatchStaticInfo(id) }.getOrNull()?.let {
                            put(it.matchId, it)
                        }
                    }
                }
            }
        }.getOrDefault(emptyMap())
    }

    private fun JSONObject.toMatchStaticInfo(fallbackId: String): com.cricketlivescore.data.model.MatchStaticInfo {
        val umpires = buildList {
            val uArr = optJSONArray("umpires") ?: JSONArray()
            for (i in 0 until uArr.length()) {
                val u = uArr.optString(i)
                if (u.isNotBlank()) add(u)
            }
        }
        return com.cricketlivescore.data.model.MatchStaticInfo(
            matchId = optString("matchId", fallbackId),
            seriesName = optString("seriesName").takeIf { it.isNotBlank() && it != "null" },
            venue = optString("venue").takeIf { it.isNotBlank() && it != "null" },
            weather = optString("weather").takeIf { it.isNotBlank() && it != "null" },
            umpires = umpires,
            matchReferee = optString("matchReferee").takeIf { it.isNotBlank() && it != "null" },
            tossSummary = optString("tossSummary").takeIf { it.isNotBlank() && it != "null" }
        )
    }

    override fun saveMatchSquad(squad: com.cricketlivescore.data.model.MatchSquad) {
        runCatching {
            val teamsArr = JSONArray()
            squad.teams.forEach { team ->
                val playersArr = JSONArray()
                team.players.forEach { p ->
                    playersArr.put(JSONObject().apply {
                        put("id", p.id)
                        put("name", p.name)
                        put("role", p.role)
                        put("bat", p.battingStyle)
                        put("bowl", p.bowlingStyle)
                        putOpt("img", p.imgUrl)
                    })
                }
                teamsArr.put(JSONObject().apply {
                    put("teamName", team.teamName)
                    put("shortName", team.shortName)
                    put("players", playersArr)
                })
            }
            val obj = JSONObject().apply {
                put("matchId", squad.matchId)
                put("teams", teamsArr)
            }
            prefs.edit().putString("squad_${squad.matchId}", obj.toString()).apply()
        }
    }

    override fun loadMatchSquad(matchId: String): com.cricketlivescore.data.model.MatchSquad? {
        return runCatching {
            val raw = prefs.getString("squad_$matchId", null) ?: return null
            val obj = JSONObject(raw)
            val tArr = obj.optJSONArray("teams") ?: JSONArray()
            val teams = buildList {
                for (i in 0 until tArr.length()) {
                    val tObj = tArr.optJSONObject(i) ?: continue
                    val pArr = tObj.optJSONArray("players") ?: JSONArray()
                    val players = buildList {
                        for (j in 0 until pArr.length()) {
                            val pObj = pArr.optJSONObject(j) ?: continue
                            add(
                                com.cricketlivescore.data.model.SquadPlayer(
                                    id = pObj.optString("id"),
                                    name = pObj.optString("name"),
                                    role = pObj.optString("role"),
                                    battingStyle = pObj.optString("bat"),
                                    bowlingStyle = pObj.optString("bowl"),
                                    imgUrl = pObj.optString("img").takeIf { it.isNotBlank() && it != "null" }
                                )
                            )
                        }
                    }
                    add(
                        com.cricketlivescore.data.model.TeamSquad(
                            teamName = tObj.optString("teamName"),
                            shortName = tObj.optString("shortName"),
                            players = players
                        )
                    )
                }
            }
            com.cricketlivescore.data.model.MatchSquad(
                matchId = obj.optString("matchId", matchId),
                teams = teams
            )
        }.getOrNull()
    }

    override fun saveCommentary(matchId: String, commentary: MatchCommentary, storedAtMillis: Long) {
        runCatching {
            val obj = JSONObject().apply {
                put("ts", storedAtMillis)
                put("matchId", commentary.matchId)
                putOpt("statusMessage", commentary.statusMessage)
                commentary.quota?.let { q ->
                    put("hitsToday", q.hitsToday)
                    put("hitsLimit", q.hitsLimit)
                }
                val bArr = JSONArray()
                commentary.balls.take(40).forEach { b ->
                    bArr.put(JSONObject().apply {
                        put("id", b.id)
                        put("over", b.overLabel)
                        put("inning", b.inning)
                        put("batsman", b.batsman)
                        put("bowler", b.bowler)
                        put("runs", b.runs)
                        put("text", b.text)
                        put("event", b.eventType.name)
                        putOpt("dismissal", b.dismissalDetail)
                    })
                }
                put("balls", bArr)
            }
            prefs.edit().putString("comm_$matchId", obj.toString()).apply()
        }
    }

    override fun loadCommentary(matchId: String): PersistedEntry<MatchCommentary>? {
        return runCatching {
            val raw = prefs.getString("comm_$matchId", null) ?: return null
            val obj = JSONObject(raw)
            val ts = obj.optLong("ts", 0L)
            val bArr = obj.optJSONArray("balls") ?: JSONArray()
            val balls = buildList {
                for (i in 0 until bArr.length()) {
                    val b = bArr.optJSONObject(i) ?: continue
                    add(
                        CommentaryBall(
                            id = b.optString("id"),
                            overLabel = b.optString("over"),
                            inning = b.optString("inning"),
                            batsman = b.optString("batsman"),
                            bowler = b.optString("bowler"),
                            runs = b.optInt("runs"),
                            text = b.optString("text"),
                            eventType = runCatching { BallEventType.valueOf(b.optString("event")) }
                                .getOrDefault(BallEventType.OTHER),
                            dismissalDetail = b.optString("dismissal").takeIf { it.isNotBlank() && it != "null" }
                        )
                    )
                }
            }
            val quota = if (obj.has("hitsToday") && obj.has("hitsLimit")) {
                QuotaInfo(obj.optInt("hitsToday"), obj.optInt("hitsLimit"))
            } else null
            PersistedEntry(
                value = MatchCommentary(
                    matchId = obj.optString("matchId", matchId),
                    balls = balls,
                    statusMessage = obj.optString("statusMessage").takeIf { it.isNotBlank() && it != "null" },
                    quota = quota,
                    fromCache = true
                ),
                storedAtMillis = ts
            )
        }.getOrNull()
    }

    private fun CricketMatch.toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("format", format.name)
        put("rawMatchType", rawMatchType)
        put("status", status)
        put("venue", venue)
        put("date", date)
        putOpt("dateTimeGmt", dateTimeGmt)
        putOpt("seriesName", seriesName)
        put("teams", JSONArray(teams))
        put("shortCodes", JSONObject(teamShortCodes))
        put("logoUrls", JSONObject(teamLogoUrls))
        val innArr = JSONArray()
        innings.forEach { inn ->
            innArr.put(JSONObject().apply {
                put("r", inn.runs)
                put("w", inn.wickets)
                put("o", inn.overs)
                put("inning", inn.inning)
            })
        }
        put("innings", innArr)
        put("lifecycle", lifecycle.name)
        put("category", category.name)
        put("isWomen", isWomen)
        put("sourceTag", sourceTag)
    }

    private fun JSONObject.toCricketMatch(): CricketMatch {
        val teamsList = buildList {
            val t = optJSONArray("teams") ?: JSONArray()
            for (i in 0 until t.length()) add(t.optString(i))
        }
        val shortMap = optJSONObject("shortCodes")?.let { jo ->
            buildMap { jo.keys().forEach { k -> put(k, jo.optString(k)) } }
        }.orEmpty()
        val logoMap = optJSONObject("logoUrls")?.let { jo ->
            buildMap { jo.keys().forEach { k -> put(k, jo.optString(k)) } }
        }.orEmpty()
        val inningsList = buildList {
            val arr = optJSONArray("innings") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val jo = arr.optJSONObject(i) ?: continue
                add(InningScore(jo.optInt("r"), jo.optInt("w"), jo.optDouble("o"), jo.optString("inning")))
            }
        }
        return CricketMatch(
            id = optString("id"),
            name = optString("name"),
            format = runCatching { MatchFormat.valueOf(optString("format")) }.getOrDefault(MatchFormat.OTHER),
            rawMatchType = optString("rawMatchType"),
            status = optString("status"),
            venue = optString("venue"),
            date = optString("date"),
            dateTimeGmt = optString("dateTimeGmt").takeIf { it.isNotBlank() && it != "null" },
            seriesName = optString("seriesName").takeIf { it.isNotBlank() && it != "null" },
            teams = teamsList,
            teamShortCodes = shortMap,
            teamLogoUrls = logoMap,
            innings = inningsList,
            lifecycle = runCatching { MatchLifecycle.valueOf(optString("lifecycle")) }.getOrDefault(MatchLifecycle.UPCOMING),
            category = runCatching { MatchCategory.valueOf(optString("category")) }.getOrDefault(MatchCategory.INTERNATIONAL),
            isWomen = optBoolean("isWomen", false),
            sourceTag = optString("sourceTag", "currentMatches")
        )
    }

    private fun InningCard.toJson(): JSONObject = JSONObject().apply {
        put("inning", inning)
        totalRuns?.let { put("totalRuns", it) }
        totalWickets?.let { put("totalWickets", it) }
        totalOvers?.let { put("totalOvers", it) }
        runRate?.let { put("runRate", it) }
        extras?.let { e ->
            put("extras", JSONObject().apply {
                put("total", e.total)
                put("b", e.byes)
                put("lb", e.legByes)
                put("w", e.wides)
                put("nb", e.noBalls)
                put("p", e.penalty)
            })
        }
        val batArr = JSONArray()
        batting.forEach { b ->
            batArr.put(JSONObject().apply {
                put("id", b.playerId)
                put("name", b.name)
                put("d", b.dismissalText)
                put("r", b.runs)
                put("b", b.balls)
                put("f", b.fours)
                put("s", b.sixes)
                put("sr", b.strikeRate)
            })
        }
        put("batting", batArr)
        val bowlArr = JSONArray()
        bowling.forEach { bw ->
            bowlArr.put(JSONObject().apply {
                put("id", bw.playerId)
                put("name", bw.name)
                put("o", bw.overs)
                put("m", bw.maidens)
                put("r", bw.runs)
                put("w", bw.wickets)
                put("ec", bw.economy)
            })
        }
        put("bowling", bowlArr)
        val ytbArr = JSONArray()
        yetToBat.forEach { p ->
            ytbArr.put(JSONObject().apply {
                put("id", p.playerId)
                put("name", p.name)
                put("skill", p.skill.name)
                put("avg", p.average)
                put("sr", p.strikeRate)
            })
        }
        put("yetToBat", ytbArr)
    }

    private fun JSONObject.toInningCard(): InningCard {
        val batList = buildList {
            val arr = optJSONArray("batting") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val b = arr.optJSONObject(i) ?: continue
                add(
                    BattingRow(
                        b.optString("id"), b.optString("name"), b.optString("d"),
                        b.optInt("r"), b.optInt("b"), b.optInt("f"), b.optInt("s"), b.optDouble("sr")
                    )
                )
            }
        }
        val bowlList = buildList {
            val arr = optJSONArray("bowling") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val bw = arr.optJSONObject(i) ?: continue
                add(
                    BowlingRow(
                        bw.optString("id"), bw.optString("name"), bw.optDouble("o"),
                        bw.optInt("m"), bw.optInt("r"), bw.optInt("w"), bw.optDouble("ec")
                    )
                )
            }
        }
        val ytbList = buildList {
            val arr = optJSONArray("yetToBat") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val p = arr.optJSONObject(i) ?: continue
                val skill = runCatching {
                    com.cricketlivescore.data.model.SquadPlayerSkill.valueOf(p.optString("skill"))
                }.getOrDefault(com.cricketlivescore.data.model.SquadPlayerSkill.BATTER)
                add(
                    com.cricketlivescore.data.model.YetToBatPlayer(
                        playerId = p.optString("id"),
                        name = p.optString("name"),
                        skill = skill,
                        average = p.optString("avg", "—"),
                        strikeRate = p.optString("sr", "—")
                    )
                )
            }
        }
        val ex = optJSONObject("extras")?.let { e ->
            InningExtras(e.optInt("total"), e.optInt("b"), e.optInt("lb"), e.optInt("w"), e.optInt("nb"), e.optInt("p"))
        }
        return InningCard(
            inning = optString("inning"),
            batting = batList,
            bowling = bowlList,
            extras = ex,
            totalRuns = if (has("totalRuns")) optInt("totalRuns") else null,
            totalWickets = if (has("totalWickets")) optInt("totalWickets") else null,
            totalOvers = if (has("totalOvers")) optDouble("totalOvers") else null,
            runRate = if (has("runRate")) optDouble("runRate") else null,
            yetToBat = ytbList
        )
    }

    companion object {
        private const val PREFS_NAME = "cricket_local_cache_v1"
    }
}
