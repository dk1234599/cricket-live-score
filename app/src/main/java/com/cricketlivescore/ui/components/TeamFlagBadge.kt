package com.cricketlivescore.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cricketlivescore.ui.theme.BorderStrong
import com.cricketlivescore.ui.theme.SurfaceElevatedHigh
import com.cricketlivescore.ui.theme.teamBadgeAccent
import java.util.Locale

private val TEAM_FLAG_EMOJIS = mapOf(
    "india" to "🇮🇳",
    "australia" to "🇦🇺",
    "sri lanka" to "🇱🇰",
    "south africa" to "🇿🇦",
    "new zealand" to "🇳🇿",
    "pakistan" to "🇵🇰",
    "bangladesh" to "🇧🇩",
    "afghanistan" to "🇦🇫",
    "ireland" to "🇮🇪",
    "zimbabwe" to "🇿🇼",
    "netherlands" to "🇳🇱",
    "nepal" to "🇳🇵",
    "oman" to "🇴🇲",
    "namibia" to "🇳🇦",
    "united arab emirates" to "🇦🇪",
    "uae" to "🇦🇪",
    "united states of america" to "🇺🇸",
    "united states" to "🇺🇸",
    "usa" to "🇺🇸",
    "canada" to "🇨🇦",
    "papua new guinea" to "🇵🇬",
    "hong kong" to "🇭🇰",
    "kenya" to "🇰🇪",
    "uganda" to "🇺🇬",
    "italy" to "🇮🇹",
    "germany" to "🇩🇪",
    "malaysia" to "🇲🇾",
    "singapore" to "🇸🇬",
    "kuwait" to "🇰🇼",
    "qatar" to "🇶🇦",
    "bahrain" to "🇧🇭",
    "saudi arabia" to "🇸🇦",
    "thailand" to "🇹🇭",
    "tanzania" to "🇹🇿",
    "rwanda" to "🇷🇼",
    "nigeria" to "🇳🇬",
    "japan" to "🇯🇵",
    "bermuda" to "🇧🇲",
    "jersey" to "🇯🇪"
)

private enum class CustomDrawnFlag {
    ENGLAND,
    SCOTLAND,
    WEST_INDIES
}

private fun normalizeTeamForFlag(teamName: String): String {
    return teamName.trim()
        .lowercase(Locale.US)
        .removeSuffix(" (w)")
        .removeSuffix(" - w")
        .removeSuffix("-w")
        .removeSuffix(" women")
        .removeSuffix(" a")
        .removeSuffix(" lions")
        .removeSuffix(" u19")
        .removeSuffix(" under-19")
        .removeSuffix(" w")
        .trim()
}

private fun customFlagForTeam(teamName: String): CustomDrawnFlag? = when (normalizeTeamForFlag(teamName)) {
    "england" -> CustomDrawnFlag.ENGLAND
    "scotland" -> CustomDrawnFlag.SCOTLAND
    "west indies" -> CustomDrawnFlag.WEST_INDIES
    else -> null
}

/**
 * Returns a Unicode flag emoji for international teams (including Women's sides),
 * or null if the team is a domestic/franchise league team or needs a custom vector flag.
 */
fun countryFlagEmoji(teamName: String): String? {
    val normalized = normalizeTeamForFlag(teamName)
    TEAM_FLAG_EMOJIS[normalized]?.let { return it }
    return when (normalized) {
        "england" -> "🏴󠁧󠁢󠁥󠁮󠁧󠁿"
        "scotland" -> "🏴󠁧󠁢󠁳󠁣󠁴󠁿"
        "west indies" -> "🏏"
        else -> null
    }
}

/**
 * Crisp circular Country Flag badge for international teams (custom Canvas flags for
 * England, Scotland, West Indies + crisp emoji flags for all ISO nations), falling back
 * to a tinted circular monogram only for domestic/franchise teams.
 */
@Composable
fun TeamFlagBadge(
    teamName: String,
    teamCode: String,
    modifier: Modifier = Modifier,
    size: Dp = 30.dp
) {
    val customFlag = customFlagForTeam(teamName)
    val emojiFlag = if (customFlag == null) TEAM_FLAG_EMOJIS[normalizeTeamForFlag(teamName)] else null

    when {
        customFlag != null -> {
            Box(
                modifier = modifier
                    .size(size)
                    .clip(CircleShape)
                    .border(1.dp, BorderStrong.copy(alpha = 0.8f), CircleShape)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    when (customFlag) {
                        CustomDrawnFlag.ENGLAND -> drawEnglandFlag()
                        CustomDrawnFlag.SCOTLAND -> drawScotlandFlag()
                        CustomDrawnFlag.WEST_INDIES -> drawWestIndiesFlag()
                    }
                }
            }
        }

        emojiFlag != null -> {
            Box(
                modifier = modifier
                    .size(size)
                    .clip(CircleShape)
                    .background(SurfaceElevatedHigh)
                    .border(1.dp, BorderStrong.copy(alpha = 0.7f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = emojiFlag,
                    fontSize = (size.value * 0.62f).sp,
                    maxLines = 1
                )
            }
        }

        else -> {
            val accent = teamBadgeAccent(teamCode)
            Box(
                modifier = modifier
                    .size(size)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.16f))
                    .border(1.dp, accent.copy(alpha = 0.48f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = teamCode.take(4),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = if (teamCode.length >= 4) 7.sp else 8.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.2).sp
                    ),
                    color = accent.copy(alpha = 0.95f),
                    maxLines = 1
                )
            }
        }
    }
}

private fun DrawScope.drawEnglandFlag() {
    val w = size.width
    val h = size.height
    drawRect(color = Color(0xFFF7F9FC))
    val barThickness = minOf(w, h) * 0.24f
    drawLine(
        color = Color(0xFFCF142B),
        start = Offset(w / 2f, 0f),
        end = Offset(w / 2f, h),
        strokeWidth = barThickness
    )
    drawLine(
        color = Color(0xFFCF142B),
        start = Offset(0f, h / 2f),
        end = Offset(w, h / 2f),
        strokeWidth = barThickness
    )
}

private fun DrawScope.drawScotlandFlag() {
    val w = size.width
    val h = size.height
    drawRect(color = Color(0xFF005EB8))
    val barThickness = minOf(w, h) * 0.20f
    drawLine(
        color = Color(0xFFF7F9FC),
        start = Offset(0f, 0f),
        end = Offset(w, h),
        strokeWidth = barThickness
    )
    drawLine(
        color = Color(0xFFF7F9FC),
        start = Offset(w, 0f),
        end = Offset(0f, h),
        strokeWidth = barThickness
    )
}

private fun DrawScope.drawWestIndiesFlag() {
    val w = size.width
    val h = size.height
    // Iconic maroon base with gold wicket stumps & sun circle
    drawRect(color = Color(0xFF7B0D2B))
    drawCircle(
        color = Color(0xFFF2C94C).copy(alpha = 0.9f),
        radius = minOf(w, h) * 0.20f,
        center = Offset(w * 0.5f, h * 0.34f)
    )
    val stumpColor = Color(0xFFFFE082)
    val stroke = minOf(w, h) * 0.065f
    listOf(0.39f, 0.50f, 0.61f).forEach { xRatio ->
        drawLine(
            color = stumpColor,
            start = Offset(w * xRatio, h * 0.44f),
            end = Offset(w * xRatio, h * 0.80f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
    }
    // Slight wave curve along bottom
    val wave = Path().apply {
        moveTo(0f, h * 0.82f)
        quadraticTo(w * 0.5f, h * 0.72f, w, h * 0.82f)
        lineTo(w, h)
        lineTo(0f, h)
        close()
    }
    drawPath(wave, color = Color(0xFF51071B))
}
