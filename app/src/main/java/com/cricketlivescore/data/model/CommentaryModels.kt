// Developed and designed by Dharam Karhana (Dk / dharamkarhana)
package com.cricketlivescore.data.model

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.util.Locale

enum class BallEventType {
    DOT,
    SINGLE,
    DOUBLE,
    TRIPLE,
    FOUR,
    SIX,
    WICKET,
    WIDE,
    NO_BALL,
    BYE,
    OTHER
}

data class CommentaryBall(
    val id: String,
    val overLabel: String,
    val inning: String,
    val batsman: String,
    val bowler: String,
    val runs: Int,
    val text: String,
    val eventType: BallEventType,
    val dismissalDetail: String? = null
) {
    val badgeText: String
        get() = when (eventType) {
            BallEventType.WICKET -> "W"
            BallEventType.FOUR -> "4"
            BallEventType.SIX -> "6"
            BallEventType.WIDE -> if (runs > 1) "${runs}Wd" else "Wd"
            BallEventType.NO_BALL -> if (runs > 1) "${runs}Nb" else "Nb"
            BallEventType.BYE -> if (runs > 0) "${runs}B" else "B"
            BallEventType.DOT -> "•"
            BallEventType.SINGLE -> "1"
            BallEventType.DOUBLE -> "2"
            BallEventType.TRIPLE -> "3"
            BallEventType.OTHER -> if (runs > 0) runs.toString() else "•"
        }
}

data class MatchCommentary(
    val matchId: String,
    val balls: List<CommentaryBall>,
    val statusMessage: String? = null,
    val quota: QuotaInfo? = null,
    val fromCache: Boolean = false
) {
    val hasBalls: Boolean get() = balls.isNotEmpty()
}

data class ParsedCommentaryPayload(
    val status: String,
    val reason: String?,
    val quota: QuotaInfo?,
    val commentary: MatchCommentary?
)

/**
 * Defensively parses CricketData.org `/v1/match_bbb` JSON responses (handles varying field names
 * across free/paid plans and empty `bbb` arrays without throwing serialization exceptions).
 */
fun parseMatchCommentaryResponse(json: Json, body: String, fallbackMatchId: String): ParsedCommentaryPayload {
    val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull()
        ?: return ParsedCommentaryPayload(
            status = "error",
            reason = "Invalid commentary JSON response.",
            quota = null,
            commentary = null
        )

    val status = root["status"].strOrEmpty()
    val reason = root["reason"].strOrNull()
    val infoObj = root["info"] as? JsonObject
    val quota = infoObj?.let { info ->
        val today = info["hitsToday"].intOrNullSafe()
        val limit = info["hitsLimit"].intOrNullSafe()
        if (today != null && limit != null) QuotaInfo(today, limit) else null
    }

    if (!status.equals("success", ignoreCase = true)) {
        return ParsedCommentaryPayload(
            status = status,
            reason = reason,
            quota = quota,
            commentary = null
        )
    }

    val dataObj = root["data"] as? JsonObject
        ?: return ParsedCommentaryPayload(
            status = status,
            reason = reason,
            quota = quota,
            commentary = MatchCommentary(matchId = fallbackMatchId, balls = emptyList(), quota = quota)
        )

    val matchId = dataObj["id"].strOrEmpty().ifBlank { fallbackMatchId }
    val matchStatus = dataObj["status"].strOrNull()
    val bbbArray = (dataObj["bbb"] as? JsonArray)
        ?: (dataObj["commentary"] as? JsonArray)
        ?: (dataObj["balls"] as? JsonArray)

    val balls = bbbArray.orEmpty().mapIndexedNotNull { idx, elem ->
        val obj = elem as? JsonObject ?: return@mapIndexedNotNull null
        parseSingleBall(obj = obj, index = idx, matchId = matchId)
    }.asReversed() // Latest delivery first

    return ParsedCommentaryPayload(
        status = status,
        reason = reason,
        quota = quota,
        commentary = MatchCommentary(
            matchId = matchId,
            balls = balls,
            statusMessage = matchStatus,
            quota = quota
        )
    )
}

private fun parseSingleBall(obj: JsonObject, index: Int, matchId: String): CommentaryBall? {
    val text = obj["commentary"].strOrNull()
        ?: obj["text"].strOrNull()
        ?: obj["comm"].strOrNull()
        ?: obj["description"].strOrNull()
        ?: obj["penalty"].strOrNull()
        ?: ""

    val batsman = extractPersonName(obj["batsman"]) ?: extractPersonName(obj["batter"]) ?: ""
    val bowler = extractPersonName(obj["bowler"]) ?: ""
    val inning = obj["inning"].strOrNull().orEmpty()

    val overNum = obj["over"].strOrNull() ?: obj["over"].doubleOrNullSafe()?.let { formatOverNumber(it) }
    val ballNum = obj["ball"].strOrNull() ?: obj["n"].strOrNull()
    val overLabel = when {
        overNum != null && overNum.contains(".") -> overNum
        overNum != null && ballNum != null && !ballNum.contains(".") -> "$overNum.$ballNum"
        overNum != null -> overNum
        ballNum != null -> ballNum
        else -> ""
    }

    val runs = obj["r"].intOrNullSafe()
        ?: obj["runs"].intOrNullSafe()
        ?: obj["run"].intOrNullSafe()
        ?: inferRunsFromText(text)

    val extrasStr = obj["extras"].strOrNull()?.lowercase(Locale.US).orEmpty()
    val eventStr = obj["event"].strOrNull()?.lowercase(Locale.US).orEmpty()
    val dismissalStr = obj["dismissal"].strOrNull()?.takeIf { it.isNotBlank() }
        ?: obj["wicket"].strOrNull()?.takeIf { it.isNotBlank() && !it.equals("false", true) && !it.equals("0", true) }
    val isWicketFlag = obj["wicket"].boolOrNullSafe() == true ||
        obj["isWicket"].boolOrNullSafe() == true ||
        dismissalStr != null ||
        eventStr.contains("wicket") ||
        eventStr == "w" ||
        isWicketText(text)
    val isSixFlag = obj["isSix"].boolOrNullSafe() == true || eventStr == "6" || eventStr.contains("six")
    val isFourFlag = obj["isFour"].boolOrNullSafe() == true || eventStr == "4" || eventStr.contains("four")

    if (text.isBlank() && overLabel.isBlank() && batsman.isBlank() && bowler.isBlank() && !isWicketFlag) {
        return null
    }

    val eventType = when {
        isWicketFlag -> BallEventType.WICKET
        extrasStr.contains("wide") || extrasStr == "wd" || text.contains("wide ball", ignoreCase = true) -> BallEventType.WIDE
        extrasStr.contains("no ball") || extrasStr == "nb" || text.contains("no ball", ignoreCase = true) -> BallEventType.NO_BALL
        extrasStr.contains("bye") || extrasStr == "lb" || extrasStr == "b" -> BallEventType.BYE
        isSixFlag || runs == 6 -> BallEventType.SIX
        isFourFlag || runs == 4 -> BallEventType.FOUR
        runs == 0 -> BallEventType.DOT
        runs == 1 -> BallEventType.SINGLE
        runs == 2 -> BallEventType.DOUBLE
        runs == 3 -> BallEventType.TRIPLE
        else -> BallEventType.OTHER
    }

    val cleanText = text.ifBlank {
        buildString {
            if (bowler.isNotBlank() && batsman.isNotBlank()) append("$bowler to $batsman, ")
            append(
                when (eventType) {
                    BallEventType.WICKET -> dismissalStr ?: "WICKET!"
                    BallEventType.FOUR -> "FOUR runs"
                    BallEventType.SIX -> "SIX!"
                    BallEventType.WIDE -> "Wide"
                    BallEventType.NO_BALL -> "No ball"
                    BallEventType.DOT -> "no run"
                    else -> "$runs run${if (runs == 1) "" else "s"}"
                }
            )
        }
    }

    val ballId = "${matchId}_${inning}_${overLabel}_${index}"
    return CommentaryBall(
        id = ballId,
        overLabel = overLabel.ifBlank { "•" },
        inning = inning,
        batsman = batsman,
        bowler = bowler,
        runs = runs,
        text = cleanText,
        eventType = eventType,
        dismissalDetail = dismissalStr
    )
}

private fun isWicketText(text: String): Boolean {
    val l = text.lowercase(Locale.US)
    return l.contains("out!") || l.contains("wicket!") ||
        Regex("""\b(bowled|caught|lbw|run out|stumped)\b""").containsMatchIn(l) &&
        (l.contains("out") || l.contains("gone") || l.contains("departs") || l.contains("dismissed"))
}

private fun inferRunsFromText(text: String): Int {
    val l = text.lowercase(Locale.US)
    return when {
        Regex("""\bsix\b|\b6 runs\b""").containsMatchIn(l) -> 6
        Regex("""\bfour\b|\b4 runs\b""").containsMatchIn(l) -> 4
        Regex("""\bno run\b|\bdot ball\b""").containsMatchIn(l) -> 0
        Regex("""\b1 run\b|\bsingle\b""").containsMatchIn(l) -> 1
        Regex("""\b2 runs\b""").containsMatchIn(l) -> 2
        Regex("""\b3 runs\b""").containsMatchIn(l) -> 3
        else -> 0
    }
}

private fun formatOverNumber(v: Double): String {
    val whole = v.toInt()
    return if (v == whole.toDouble()) whole.toString() else v.toString()
}

private fun extractPersonName(element: JsonElement?): String? = when (element) {
    is JsonPrimitive -> element.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
    is JsonObject -> element["name"].strOrNull()
    else -> null
}

private fun JsonElement?.strOrNull(): String? =
    (this as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }

private fun JsonElement?.strOrEmpty(): String = strOrNull().orEmpty()

private fun JsonElement?.intOrNullSafe(): Int? =
    (this as? JsonPrimitive)?.let { it.intOrNull ?: it.contentOrNull?.trim()?.toIntOrNull() }

private fun JsonElement?.doubleOrNullSafe(): Double? =
    (this as? JsonPrimitive)?.let { it.doubleOrNull ?: it.contentOrNull?.trim()?.toDoubleOrNull() }

private fun JsonElement?.boolOrNullSafe(): Boolean? =
    (this as? JsonPrimitive)?.let { it.booleanOrNull ?: it.contentOrNull?.trim()?.lowercase(Locale.US)?.toBooleanStrictOrNull() }

// --- Milestone & Wicket Pop-Up Events ---

enum class MatchMomentKind(val defaultTitle: String) {
    HALF_CENTURY("50! Half-Century"),
    CENTURY("100! Century"),
    BOUNDARY_FOUR("FOUR! Boundary"),
    BOUNDARY_SIX("SIX! Maximum"),
    WICKET_CAUGHT("OUT — Caught!"),
    WICKET_BOWLED("OUT — Bowled!"),
    WICKET_LBW("OUT — LBW!"),
    WICKET_RUN_OUT("OUT — Run Out!"),
    WICKET_STUMPED("OUT — Stumped!"),
    WICKET_GENERIC("OUT — Wicket!")
}

data class MatchMomentEvent(
    val eventId: String,
    val kind: MatchMomentKind,
    val title: String,
    val subtitle: String
)

fun classifyWicketKind(text: String): MatchMomentKind {
    val s = text.trim().lowercase(Locale.US)
    return when {
        s.contains("lbw") -> MatchMomentKind.WICKET_LBW
        s.contains("run out") || s.contains("run-out") || s.contains("runout") -> MatchMomentKind.WICKET_RUN_OUT
        s.contains("stumped") || Regex("""^st\s+\S""").containsMatchIn(s) -> MatchMomentKind.WICKET_STUMPED
        s.contains("c & b") || s.contains("c&b") || s.contains("caught") ||
            Regex("""^c\s+[^/]+b\s+""").containsMatchIn(s) || Regex("""^c\s+""").containsMatchIn(s) ->
            MatchMomentKind.WICKET_CAUGHT
        s.contains("bowled") || Regex("""^b\s+\S""").containsMatchIn(s) -> MatchMomentKind.WICKET_BOWLED
        else -> MatchMomentKind.WICKET_GENERIC
    }
}

/**
 * Extracts milestone (50/100) and wicket dismissal pop-up events from a live scorecard snapshot.
 */
fun detectMomentEventsFromScorecard(
    matchId: String,
    scorecard: MatchScorecard?
): List<MatchMomentEvent> {
    if (scorecard == null) return emptyList()
    val latestInning = scorecard.innings.lastOrNull() ?: return emptyList()
    val events = mutableListOf<MatchMomentEvent>()

    // 1. Check batting rows for 100 / 50 milestones (prioritize 100 over 50 for same batter)
    latestInning.batting.forEach { row ->
        val safeName = row.name.trim().lowercase(Locale.US).replace(" ", "_")
        if (row.runs >= 100) {
            events.add(
                MatchMomentEvent(
                    eventId = "${matchId}_100_${safeName}_${latestInning.inning}",
                    kind = MatchMomentKind.CENTURY,
                    title = MatchMomentKind.CENTURY.defaultTitle,
                    subtitle = "${row.name} (${row.runs}${if (row.isNotOut) "*" else ""})"
                )
            )
        } else if (row.runs >= 50) {
            events.add(
                MatchMomentEvent(
                    eventId = "${matchId}_50_${safeName}_${latestInning.inning}",
                    kind = MatchMomentKind.HALF_CENTURY,
                    title = MatchMomentKind.HALF_CENTURY.defaultTitle,
                    subtitle = "${row.name} (${row.runs}${if (row.isNotOut) "*" else ""})"
                )
            )
        }
    }

    // 2. Check the most recent dismissed batter (last non-not-out row)
    val latestDismissed = latestInning.batting.lastOrNull { row ->
        !row.isNotOut &&
            row.dismissalText.isNotBlank() &&
            !row.dismissalText.contains("did not bat", ignoreCase = true) &&
            !row.dismissalText.contains("absent", ignoreCase = true)
    }
    if (latestDismissed != null) {
        val kind = classifyWicketKind(latestDismissed.dismissalText)
        val safeName = latestDismissed.name.trim().lowercase(Locale.US).replace(" ", "_")
        events.add(
            MatchMomentEvent(
                eventId = "${matchId}_wkt_${safeName}_${latestDismissed.runs}_${latestInning.inning}",
                kind = kind,
                title = kind.defaultTitle,
                subtitle = "${latestDismissed.name} ${latestDismissed.runs} (${latestDismissed.balls})"
            )
        )
    }

    return events
}

/**
 * Extracts milestone (50/100) and wicket events from recent ball-by-ball commentary entries.
 */
fun detectMomentEventsFromCommentary(
    matchId: String,
    commentary: MatchCommentary?
): List<MatchMomentEvent> {
    if (commentary == null || commentary.balls.isEmpty()) return emptyList()
    val events = mutableListOf<MatchMomentEvent>()
    commentary.balls.take(3).forEach { ball ->
        val l = "${ball.dismissalDetail.orEmpty()} ${ball.text}".lowercase(Locale.US)
        when {
            ball.eventType == BallEventType.WICKET -> {
                val kind = classifyWicketKind(ball.dismissalDetail ?: ball.text)
                events.add(
                    MatchMomentEvent(
                        eventId = "${matchId}_bbb_wkt_${ball.id}",
                        kind = kind,
                        title = kind.defaultTitle,
                        subtitle = ball.batsman.ifBlank { ball.overLabel }
                    )
                )
            }
            Regex("""\b(century|hundred|brings up 100|reaches 100)\b""").containsMatchIn(l) -> {
                events.add(
                    MatchMomentEvent(
                        eventId = "${matchId}_bbb_100_${ball.id}",
                        kind = MatchMomentKind.CENTURY,
                        title = MatchMomentKind.CENTURY.defaultTitle,
                        subtitle = ball.batsman.ifBlank { ball.overLabel }
                    )
                )
            }
            Regex("""\b(half[- ]century|fifty|brings up 50|reaches 50)\b""").containsMatchIn(l) -> {
                events.add(
                    MatchMomentEvent(
                        eventId = "${matchId}_bbb_50_${ball.id}",
                        kind = MatchMomentKind.HALF_CENTURY,
                        title = MatchMomentKind.HALF_CENTURY.defaultTitle,
                        subtitle = ball.batsman.ifBlank { ball.overLabel }
                    )
                )
            }
            ball.eventType == BallEventType.SIX -> {
                events.add(
                    MatchMomentEvent(
                        eventId = "${matchId}_bbb_6_${ball.id}",
                        kind = MatchMomentKind.BOUNDARY_SIX,
                        title = "6! SIX!",
                        subtitle = ball.batsman.ifBlank { ball.overLabel }
                    )
                )
            }
            ball.eventType == BallEventType.FOUR -> {
                events.add(
                    MatchMomentEvent(
                        eventId = "${matchId}_bbb_4_${ball.id}",
                        kind = MatchMomentKind.BOUNDARY_FOUR,
                        title = "4! FOUR!",
                        subtitle = ball.batsman.ifBlank { ball.overLabel }
                    )
                )
            }
        }
    }
    return events
}

/**
 * Extracts milestone/wicket cues from a live match's status summary text (for card-level pop-ups).
 */
fun detectMomentEventFromStatus(match: CricketMatch): MatchMomentEvent? {
    if (match.lifecycle != MatchLifecycle.LIVE) return null
    val s = match.status.trim()
    val l = s.lowercase(Locale.US)
    val kind = when {
        Regex("""\b(century|hundred|100\*?)\b""").containsMatchIn(l) &&
            (l.contains("reaches") || l.contains("scores") || l.contains("brings up") || l.contains("century")) ->
            MatchMomentKind.CENTURY
        Regex("""\b(half[- ]century|fifty|50\*?)\b""").containsMatchIn(l) &&
            (l.contains("reaches") || l.contains("scores") || l.contains("brings up") || l.contains("fifty") || l.contains("half")) ->
            MatchMomentKind.HALF_CENTURY
        Regex("""\blbw\b""").containsMatchIn(l) && l.contains("out") -> MatchMomentKind.WICKET_LBW
        l.contains("bowled") && (l.contains("out") || l.contains("wicket")) -> MatchMomentKind.WICKET_BOWLED
        l.contains("caught") && (l.contains("out") || l.contains("wicket")) -> MatchMomentKind.WICKET_CAUGHT
        l.contains("run out") -> MatchMomentKind.WICKET_RUN_OUT
        l.contains("stumped") -> MatchMomentKind.WICKET_STUMPED
        else -> null
    } ?: return null

    return MatchMomentEvent(
        eventId = "${match.id}_status_${kind.name}_${l.hashCode()}",
        kind = kind,
        title = kind.defaultTitle,
        subtitle = s.take(48)
    )
}
