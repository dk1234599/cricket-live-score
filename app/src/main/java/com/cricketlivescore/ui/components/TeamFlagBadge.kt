// Developed and designed by Dharam Karhana (Dk / dharamkarhana)
package com.cricketlivescore.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import com.cricketlivescore.ui.theme.BorderStrong
import com.cricketlivescore.ui.theme.SurfaceElevatedHigh
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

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

enum class CrestEmblem {
    STAR,
    BOLT,
    CROWN,
    FLAME,
    SHIELD,
    DIAMOND,
    STRIPES
}

data class FranchiseCrest(
    val primary: Color,
    val secondary: Color,
    val emblem: CrestEmblem
)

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
 * or null for domestic/franchise league teams.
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
 * Authentic primary/secondary team colors + geometric emblem for major franchise & domestic teams
 * (BBL, IPL, WPL, PSL, CPL, SA20, The Hundred, Ranji/County/Sheffield Shield).
 */
fun franchiseCrestForTeam(teamName: String): FranchiseCrest {
    val n = teamName.trim().lowercase(Locale.US)
    return when {
        // BBL / WBBL
        n.contains("adelaide strikers") -> FranchiseCrest(Color(0xFF0078D4), Color(0xFF7DD3FC), CrestEmblem.BOLT)
        n.contains("melbourne stars") -> FranchiseCrest(Color(0xFF15803D), Color(0xFF4ADE80), CrestEmblem.STAR)
        n.contains("melbourne renegades") -> FranchiseCrest(Color(0xFFDC2626), Color(0xFF1E293B), CrestEmblem.SHIELD)
        n.contains("sydney sixers") -> FranchiseCrest(Color(0xFFDB2777), Color(0xFFF9A8D4), CrestEmblem.DIAMOND)
        n.contains("sydney thunder") -> FranchiseCrest(Color(0xFF65A30D), Color(0xFF1E293B), CrestEmblem.BOLT)
        n.contains("perth scorchers") -> FranchiseCrest(Color(0xFFEA580C), Color(0xFFFBBF24), CrestEmblem.FLAME)
        n.contains("brisbane heat") -> FranchiseCrest(Color(0xFF0284C7), Color(0xFF38BDF8), CrestEmblem.FLAME)
        n.contains("hobart hurricanes") -> FranchiseCrest(Color(0xFF6D28D9), Color(0xFFC4B5FD), CrestEmblem.SHIELD)
        // IPL / WPL
        n.contains("mumbai indians") || n.contains("mi ") -> FranchiseCrest(Color(0xFF004BA0), Color(0xFFD1AB3E), CrestEmblem.CROWN)
        n.contains("chennai super kings") || n.contains("joburg") -> FranchiseCrest(Color(0xFFEAB308), Color(0xFF1D4ED8), CrestEmblem.CROWN)
        n.contains("royal challengers") -> FranchiseCrest(Color(0xFFB91C1C), Color(0xFFD97706), CrestEmblem.CROWN)
        n.contains("kolkata knight riders") || n.contains("knight riders") -> FranchiseCrest(Color(0xFF4C1D95), Color(0xFFFACC15), CrestEmblem.SHIELD)
        n.contains("sunrisers") -> FranchiseCrest(Color(0xFFF97316), Color(0xFF18181B), CrestEmblem.FLAME)
        n.contains("rajasthan royals") || n.contains("paarl royals") -> FranchiseCrest(Color(0xFFEC4899), Color(0xFF1E3A8A), CrestEmblem.CROWN)
        n.contains("delhi capitals") || n.contains("pretoria capitals") -> FranchiseCrest(Color(0xFF1D4ED8), Color(0xFFEF4444), CrestEmblem.SHIELD)
        n.contains("punjab kings") -> FranchiseCrest(Color(0xFFDC2626), Color(0xFFE2E8F0), CrestEmblem.SHIELD)
        n.contains("gujarat titans") || n.contains("gujarat giants") -> FranchiseCrest(Color(0xFF0F172A), Color(0xFF38BDF8), CrestEmblem.BOLT)
        n.contains("lucknow super giants") || n.contains("durban") -> FranchiseCrest(Color(0xFF0284C7), Color(0xFFFB923C), CrestEmblem.STAR)
        // PSL
        n.contains("peshawar zalmi") -> FranchiseCrest(Color(0xFFEAB308), Color(0xFF18181B), CrestEmblem.BOLT)
        n.contains("lahore qalandars") -> FranchiseCrest(Color(0xFF16A34A), Color(0xFFEF4444), CrestEmblem.SHIELD)
        n.contains("quetta gladiators") -> FranchiseCrest(Color(0xFF6B21A8), Color(0xFFFACC15), CrestEmblem.CROWN)
        n.contains("multan sultans") -> FranchiseCrest(Color(0xFF0D9488), Color(0xFF5EEAD4), CrestEmblem.STAR)
        n.contains("karachi kings") -> FranchiseCrest(Color(0xFF1E40AF), Color(0xFFEF4444), CrestEmblem.CROWN)
        n.contains("islamabad united") -> FranchiseCrest(Color(0xFFDC2626), Color(0xFFF97316), CrestEmblem.SHIELD)
        // CPL / The Hundred / Domestic
        n.contains("invincibles") -> FranchiseCrest(Color(0xFF0D9488), Color(0xFFFDE047), CrestEmblem.DIAMOND)
        n.contains("superchargers") -> FranchiseCrest(Color(0xFF7E22CE), Color(0xFFE9D5FF), CrestEmblem.BOLT)
        n.contains("phoenix") -> FranchiseCrest(Color(0xFFEA580C), Color(0xFFFDE047), CrestEmblem.FLAME)
        n.contains("rockets") -> FranchiseCrest(Color(0xFFCA8A04), Color(0xFF1E293B), CrestEmblem.DIAMOND)
        n.contains("mumbai") || n.contains("karnataka") || n.contains("delhi") || n.contains("tamil nadu") ->
            FranchiseCrest(Color(0xFF0369A1), Color(0xFFF59E0B), CrestEmblem.STRIPES)
        n.contains("yorkshire") || n.contains("surrey") || n.contains("lancashire") || n.contains("nsw") || n.contains("victoria") ->
            FranchiseCrest(Color(0xFF1E3A8A), Color(0xFF93C5FD), CrestEmblem.SHIELD)
        else -> {
            // Deterministic authentic club palette fallback
            val palette = listOf(
                FranchiseCrest(Color(0xFF0F766E), Color(0xFF5EEAD4), CrestEmblem.SHIELD),
                FranchiseCrest(Color(0xFF1D4ED8), Color(0xFF93C5FD), CrestEmblem.STAR),
                FranchiseCrest(Color(0xFF9333EA), Color(0xFFD8B4FE), CrestEmblem.DIAMOND),
                FranchiseCrest(Color(0xFFC2410C), Color(0xFFFDBA74), CrestEmblem.FLAME),
                FranchiseCrest(Color(0xFFBE123C), Color(0xFFFDA4AF), CrestEmblem.STRIPES)
            )
            val idx = kotlin.math.abs(n.hashCode()) % palette.size
            palette[idx]
        }
    }
}

/**
 * Renders:
 * - Strict circular Country Flags for all international teams (Canvas for ENG/SCO/WI, emoji for ISO nations)
 * - CricAPI `teamInfo[].img` logo via Coil for franchise/domestic teams, with styled circular
 *   team-color crest emblem fallback (no plain text acronym boxes!).
 */
@Composable
fun TeamFlagBadge(
    teamName: String,
    teamCode: String,
    modifier: Modifier = Modifier,
    size: Dp = 30.dp,
    logoUrl: String? = null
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

        !logoUrl.isNullOrBlank() -> {
            val crest = franchiseCrestForTeam(teamName)
            Box(
                modifier = modifier
                    .size(size)
                    .clip(CircleShape)
                    .border(1.dp, crest.secondary.copy(alpha = 0.6f), CircleShape)
            ) {
                SubcomposeAsyncImage(
                    model = logoUrl,
                    contentDescription = "$teamName crest",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                    loading = { FranchiseCrestCanvas(crest = crest) },
                    error = { FranchiseCrestCanvas(crest = crest) }
                )
            }
        }

        else -> {
            val crest = franchiseCrestForTeam(teamName)
            Box(
                modifier = modifier
                    .size(size)
                    .clip(CircleShape)
                    .border(1.dp, crest.secondary.copy(alpha = 0.7f), CircleShape)
            ) {
                FranchiseCrestCanvas(crest = crest)
            }
        }
    }
}

@Composable
private fun FranchiseCrestCanvas(crest: FranchiseCrest) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f
        val r = minOf(w, h) / 2f

        // Team primary radial gradient background
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(crest.primary.copy(alpha = 0.95f), Color(0xFF0F131A)),
                center = Offset(cx - r * 0.25f, cy - r * 0.25f),
                radius = r * 1.4f
            ),
            radius = r,
            center = Offset(cx, cy)
        )

        // Subtle crisp emblem in secondary team color
        val sc = crest.secondary
        when (crest.emblem) {
            CrestEmblem.STAR -> {
                val path = Path().apply {
                    for (i in 0 until 10) {
                        val angle = -PI / 2 + i * PI / 5
                        val rad = if (i % 2 == 0) r * 0.56f else r * 0.24f
                        val px = cx + (cos(angle) * rad).toFloat()
                        val py = cy + (sin(angle) * rad).toFloat()
                        if (i == 0) moveTo(px, py) else lineTo(px, py)
                    }
                    close()
                }
                drawPath(path, color = sc)
            }
            CrestEmblem.BOLT -> {
                val path = Path().apply {
                    moveTo(cx + r * 0.14f, cy - r * 0.56f)
                    lineTo(cx - r * 0.26f, cy + r * 0.04f)
                    lineTo(cx + r * 0.04f, cy + r * 0.04f)
                    lineTo(cx - r * 0.16f, cy + r * 0.56f)
                    lineTo(cx + r * 0.28f, cy - r * 0.06f)
                    lineTo(cx - r * 0.02f, cy - r * 0.06f)
                    close()
                }
                drawPath(path, color = sc)
            }
            CrestEmblem.CROWN -> {
                val path = Path().apply {
                    moveTo(cx - r * 0.44f, cy + r * 0.30f)
                    lineTo(cx - r * 0.50f, cy - r * 0.24f)
                    lineTo(cx - r * 0.18f, cy + r * 0.02f)
                    lineTo(cx, cy - r * 0.38f)
                    lineTo(cx + r * 0.18f, cy + r * 0.02f)
                    lineTo(cx + r * 0.50f, cy - r * 0.24f)
                    lineTo(cx + r * 0.44f, cy + r * 0.30f)
                    close()
                }
                drawPath(path, color = sc)
            }
            CrestEmblem.FLAME -> {
                val path = Path().apply {
                    moveTo(cx, cy - r * 0.56f)
                    cubicTo(cx + r * 0.48f, cy - r * 0.10f, cx + r * 0.36f, cy + r * 0.54f, cx, cy + r * 0.50f)
                    cubicTo(cx - r * 0.36f, cy + r * 0.54f, cx - r * 0.48f, cy - r * 0.10f, cx, cy - r * 0.56f)
                    close()
                }
                drawPath(path, color = sc)
            }
            CrestEmblem.DIAMOND -> {
                val path = Path().apply {
                    moveTo(cx, cy - r * 0.50f)
                    lineTo(cx + r * 0.44f, cy)
                    lineTo(cx, cy + r * 0.50f)
                    lineTo(cx - r * 0.44f, cy)
                    close()
                }
                drawPath(path, color = sc)
            }
            CrestEmblem.SHIELD -> {
                val path = Path().apply {
                    moveTo(cx, cy - r * 0.50f)
                    lineTo(cx + r * 0.40f, cy - r * 0.30f)
                    lineTo(cx + r * 0.34f, cy + r * 0.14f)
                    lineTo(cx, cy + r * 0.52f)
                    lineTo(cx - r * 0.34f, cy + r * 0.14f)
                    lineTo(cx - r * 0.40f, cy - r * 0.30f)
                    close()
                }
                drawPath(path, color = sc, style = Stroke(width = (r * 0.16f).coerceAtLeast(1.8f)))
                drawCircle(color = sc, radius = r * 0.14f, center = Offset(cx, cy - r * 0.02f))
            }
            CrestEmblem.STRIPES -> {
                drawRect(
                    color = sc.copy(alpha = 0.9f),
                    topLeft = Offset(0f, cy - r * 0.16f),
                    size = Size(w, r * 0.32f)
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
    drawLine(Color(0xFFCF142B), Offset(w / 2f, 0f), Offset(w / 2f, h), strokeWidth = barThickness)
    drawLine(Color(0xFFCF142B), Offset(0f, h / 2f), Offset(w, h / 2f), strokeWidth = barThickness)
}

private fun DrawScope.drawScotlandFlag() {
    val w = size.width
    val h = size.height
    drawRect(color = Color(0xFF005EB8))
    val barThickness = minOf(w, h) * 0.20f
    drawLine(Color(0xFFF7F9FC), Offset(0f, 0f), Offset(w, h), strokeWidth = barThickness)
    drawLine(Color(0xFFF7F9FC), Offset(w, 0f), Offset(0f, h), strokeWidth = barThickness)
}

private fun DrawScope.drawWestIndiesFlag() {
    val w = size.width
    val h = size.height
    drawRect(color = Color(0xFF7B0D2B))
    drawCircle(color = Color(0xFFF2C94C).copy(alpha = 0.9f), radius = minOf(w, h) * 0.20f, center = Offset(w * 0.5f, h * 0.34f))
    val stumpColor = Color(0xFFFFE082)
    val stroke = minOf(w, h) * 0.065f
    listOf(0.39f, 0.50f, 0.61f).forEach { xRatio ->
        drawLine(stumpColor, Offset(w * xRatio, h * 0.44f), Offset(w * xRatio, h * 0.80f), strokeWidth = stroke, cap = StrokeCap.Round)
    }
    val wave = Path().apply {
        moveTo(0f, h * 0.82f)
        quadraticTo(w * 0.5f, h * 0.72f, w, h * 0.82f)
        lineTo(w, h)
        lineTo(0f, h)
        close()
    }
    drawPath(wave, color = Color(0xFF51071B))
}
