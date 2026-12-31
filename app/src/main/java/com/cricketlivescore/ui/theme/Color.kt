package com.cricketlivescore.ui.theme

import androidx.compose.ui.graphics.Color

// Core OLED Dark Palette
val OledBackground = Color(0xFF0B0D10)
val SurfaceBottomBar = Color(0xFF0E1117)
val SurfaceElevated = Color(0xFF161A22)
val SurfaceElevatedHigh = Color(0xFF1D222D)
val SurfaceSheet = Color(0xFF11141B)
val BorderSubtle = Color(0xFF232936)
val BorderStrong = Color(0xFF303848)

// Text Hierarchy
val TextPrimary = Color(0xFFF4F7FC)
val TextSecondary = Color(0xFF98A3B5)
val TextMuted = Color(0xFF6B7689)
val TextWicketMuted = Color(0xFF8C97AB)

// Semantic Accents (Cricbuzz-inspired teal/emerald adapted for OLED)
val LiveEmerald = Color(0xFF2EE59D)
val LiveEmeraldContainer = Color(0xFF122B22)
val LiveEmeraldBorder = Color(0xFF235C46)

val ResultTeal = Color(0xFF4FD1C5)
val ResultTealContainer = Color(0xFF12262A)

val FormatBlue = Color(0xFF7CB2FF)
val FormatBlueContainer = Color(0xFF142136)

val FormatTestAmber = Color(0xFFF2BE6B)
val FormatTestContainer = Color(0xFF2A2112)

val FormatOdiViolet = Color(0xFFB79CFF)
val FormatOdiContainer = Color(0xFF211A36)

// High-contrast gender badges (WCAG >= 6:1 on OLED dark cards)
val WomenPink = Color(0xFFFF79B0)
val WomenPinkContainer = Color(0xFF3A1024)
val WomenPinkBorder = Color(0xFFE91E63)

val MenBlue = Color(0xFF38BDF8)
val MenBlueContainer = Color(0xFF0C2D48)
val MenBlueBorder = Color(0xFF1D5A8A)

val StatusUpcomingText = Color(0xFF9FB0C9)
val StatusUpcomingContainer = Color(0xFF1B212D)

val ErrorCoral = Color(0xFFFF6B6B)
val ErrorCoralContainer = Color(0xFF2D1619)
val ErrorCoralBorder = Color(0xFF5A272D)

val QuotaAmber = Color(0xFFF5B74B)
val QuotaAmberContainer = Color(0xFF2C2211)
val QuotaAmberBorder = Color(0xFF5D451C)

/** Subtle, tasteful team badge tint colors derived deterministically from short code. */
fun teamBadgeAccent(shortCode: String): Color = when (shortCode.uppercase()) {
    "IND", "INDW", "MI", "DC", "ADS", "USA", "SL", "SLW" -> Color(0xFF3B82F6)
    "AUS", "AUSW", "CSK", "MLS" -> Color(0xFFEAB308)
    "ENG", "ENGW", "RCB", "MLR", "BRH", "SYS" -> Color(0xFFEF4444)
    "PAK", "PAKW", "SA", "SAW", "BAN", "BANW", "IRE", "SYT" -> Color(0xFF22C55E)
    "NZ", "NZW", "KKR", "HBH", "WI", "WIW", "LSG" -> Color(0xFF8B5CF6)
    "SRH", "PRS", "NED", "OMA" -> Color(0xFFF97316)
    "AFG", "GT", "SCO", "ZIM" -> Color(0xFF14B8A6)
    "RR", "PBKS" -> Color(0xFFEC4899)
    else -> Color(0xFF64748B)
}
