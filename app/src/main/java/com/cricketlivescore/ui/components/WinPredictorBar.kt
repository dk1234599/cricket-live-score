// Developed and designed by Dharam Karhana (Dk / dharamkarhana)
package com.cricketlivescore.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cricketlivescore.data.model.WinProbability
import com.cricketlivescore.ui.theme.LocalCardTheme
import java.util.Locale

/**
 * Returns authentic primary jersey/identity color for international and franchise cricket teams.
 */
fun teamPrimaryColor(teamName: String): Color {
    val n = teamName.trim().lowercase(Locale.US)
        .removeSuffix(" (w)")
        .removeSuffix(" women")
        .removeSuffix(" - w")
        .removeSuffix("-w")
        .trim()
    return when {
        n == "india" -> Color(0xFF2563EB)
        n == "australia" -> Color(0xFFEAB308)
        n == "england" -> Color(0xFFDC2626)
        n == "pakistan" -> Color(0xFF16A34A)
        n == "south africa" -> Color(0xFF15803D)
        n == "new zealand" -> Color(0xFF94A3B8)
        n == "sri lanka" -> Color(0xFF1D4ED8)
        n == "west indies" -> Color(0xFF9F1239)
        n == "bangladesh" -> Color(0xFF0D9488)
        n == "afghanistan" -> Color(0xFF3B82F6)
        n == "ireland" -> Color(0xFF22C55E)
        n == "zimbabwe" -> Color(0xFFEF4444)
        n == "netherlands" -> Color(0xFFF97316)
        n == "scotland" -> Color(0xFF0284C7)
        n == "nepal" -> Color(0xFFE11D48)
        n == "usa" || n.contains("united states") -> Color(0xFF1E40AF)
        n == "uae" || n.contains("united arab emirates") -> Color(0xFF64748B)
        else -> franchiseCrestForTeam(teamName).primary
    }
}

/**
 * Compact horizontal Win Predictor bar showing live win probabilities styled with each team's color.
 */
@Composable
fun WinPredictorBar(
    probability: WinProbability,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val cardTheme = LocalCardTheme.current
    val team1Color = teamPrimaryColor(probability.team1Name)
    val team2Color = teamPrimaryColor(probability.team2Name).let { c2 ->
        // Prevent both halves looking identical if two blue teams meet
        if (c2 == team1Color) Color(0xFF10B981) else c2
    }
    val fraction by animateFloatAsState(
        targetValue = (probability.team1Percent / 100f).coerceIn(0.05f, 0.95f),
        animationSpec = tween(durationMillis = 550),
        label = "win_predictor_fill"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(if (compact) 8.dp else 12.dp))
            .background(cardTheme.surfaceHigh.copy(alpha = if (compact) 0.55f else 0.85f))
            .border(
                width = 0.7.dp,
                color = cardTheme.subtleBorder.copy(alpha = 0.85f),
                shape = RoundedCornerShape(if (compact) 8.dp else 12.dp)
            )
            .padding(horizontal = if (compact) 8.dp else 12.dp, vertical = if (compact) 5.dp else 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(team1Color)
                )
                Text(
                    text = "${probability.team1Code} ${probability.team1Percent}%",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = if (compact) 9.5.sp else 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = cardTheme.primaryText,
                    maxLines = 1
                )
            }

            Text(
                text = if (compact) "WIN%" else "WIN PREDICTOR • ${probability.note}",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = if (compact) 8.5.sp else 9.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.4.sp
                ),
                color = cardTheme.secondaryText,
                maxLines = 1
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = "${probability.team2Percent}% ${probability.team2Code}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = if (compact) 9.5.sp else 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = cardTheme.primaryText,
                    maxLines = 1
                )
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(team2Color)
                )
            }
        }

        Spacer(modifier = Modifier.height(if (compact) 4.dp else 6.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (compact) 5.dp else 7.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(cardTheme.background)
        ) {
            Box(
                modifier = Modifier
                    .weight(fraction.coerceAtLeast(0.05f))
                    .fillMaxHeight()
                    .background(team1Color)
            )
            Box(
                modifier = Modifier
                    .size(width = 1.5.dp, height = if (compact) 5.dp else 7.dp)
                    .background(cardTheme.background)
            )
            Box(
                modifier = Modifier
                    .weight((1f - fraction).coerceAtLeast(0.05f))
                    .fillMaxHeight()
                    .background(team2Color)
            )
        }
    }
}
