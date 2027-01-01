// Developed and designed by Dharam Karhana (Dk / dharamkarhana)
package com.cricketlivescore.utils

import android.content.Context
import android.content.Intent
import com.cricketlivescore.AppAttribution
import com.cricketlivescore.data.model.CricketMatch

object MatchShareFormatter {

    fun formatMatchShareText(match: CricketMatch): String = buildString {
        appendLine("🏏 ${match.displayTitle} (${match.displayFormatLabel})")
        if (match.teams.size >= 2) {
            match.teams.take(2).forEach { team ->
                val code = match.shortCodeForTeam(team)
                val teamInnings = match.inningsForTeam(team)
                if (teamInnings.isNotEmpty()) {
                    val summary = teamInnings.joinToString(" & ") { inn ->
                        if (inn.overs > 0.0) {
                            "${inn.formattedScore} (${inn.formattedOvers} ov)"
                        } else {
                            inn.formattedScore
                        }
                    }
                    appendLine("$code: $summary")
                } else {
                    appendLine("$code: Yet to bat")
                }
            }
        } else if (match.innings.isNotEmpty()) {
            match.innings.forEach { inn ->
                val ov = if (inn.overs > 0.0) " (${inn.formattedOvers} ov)" else ""
                appendLine("${inn.cleanInningTitle}: ${inn.formattedScore}$ov")
            }
        }
        appendLine()
        appendLine("Status: ${match.status}")
        if (match.venue.isNotBlank() && match.venue != "Venue TBD") {
            appendLine("Venue: ${match.venue}")
        }
        appendLine()
        append(AppAttribution.SHARE_FOOTER)
    }

    fun formatAppShareText(): String = buildString {
        appendLine("Check out Cricket Live — a clean, fast, ad-free OLED live cricket score app across Test, ODI, T20I & leagues!")
        appendLine(AppAttribution.REPO_URL)
        appendLine()
        append(AppAttribution.SHARE_FOOTER)
    }

    fun shareText(context: Context, text: String, chooserTitle: String = "Share via") {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        val chooser = Intent.createChooser(sendIntent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(chooser) }
    }
}
