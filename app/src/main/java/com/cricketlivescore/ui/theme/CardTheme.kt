// Developed and designed by Dharam Karhana (Dk / dharamkarhana)
package com.cricketlivescore.ui.theme

import android.content.Context
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

/**
 * Independent background/card color choices for the dual-panel OLED custom theme selector.
 */
enum class CardBackgroundOption(
    val id: String,
    val label: String,
    val background: Color,
    val surfaceHigh: Color,
    val footerBg: Color,
    val subtleBorder: Color
) {
    PURE_BLACK(
        id = "pure_black",
        label = "Pure Black",
        background = Color(0xFF0B0D10),
        surfaceHigh = Color(0xFF15181F),
        footerBg = Color(0xFF07080A),
        subtleBorder = Color(0xFF262B35)
    ),
    DARK_GREY(
        id = "dark_grey",
        label = "Dark Grey",
        background = Color(0xFF1E222A),
        surfaceHigh = Color(0xFF282D38),
        footerBg = Color(0xFF15181F),
        subtleBorder = Color(0xFF3A4150)
    ),
    ESPRESSO_BROWN(
        id = "espresso_brown",
        label = "Espresso",
        background = Color(0xFF261A14),
        surfaceHigh = Color(0xFF34241C),
        footerBg = Color(0xFF1B120E),
        subtleBorder = Color(0xFF4F372B)
    ),
    MIDNIGHT_NAVY(
        id = "midnight_navy",
        label = "Navy",
        background = Color(0xFF0F172A),
        surfaceHigh = Color(0xFF17233D),
        footerBg = Color(0xFF0A101D),
        subtleBorder = Color(0xFF263554)
    ),
    DEEP_FOREST(
        id = "deep_forest",
        label = "Forest",
        background = Color(0xFF0F1A16),
        surfaceHigh = Color(0xFF162620),
        footerBg = Color(0xFF0B1310),
        subtleBorder = Color(0xFF214235)
    );

    companion object {
        fun fromId(id: String?): CardBackgroundOption =
            entries.firstOrNull { it.id.equals(id?.trim(), ignoreCase = true) } ?: DEEP_FOREST
    }
}

/**
 * Independent text/accent color choices for the dual-panel OLED custom theme selector.
 */
enum class CardAccentTextOption(
    val id: String,
    val label: String,
    val accent: Color,
    val primaryText: Color,
    val secondaryText: Color
) {
    WHITE(
        id = "white",
        label = "White",
        accent = Color(0xFFFFFFFF),
        primaryText = Color(0xFFFFFFFF),
        secondaryText = Color(0xFFB4BCCB)
    ),
    SOFT_YELLOW(
        id = "soft_yellow",
        label = "Yellow",
        accent = Color(0xFFFDE047),
        primaryText = Color(0xFFFDE047),
        secondaryText = Color(0xFFD6C78A)
    ),
    EMERALD_GREEN(
        id = "emerald_green",
        label = "Emerald",
        accent = Color(0xFF10B981),
        primaryText = Color(0xFFE6F0EC),
        secondaryText = Color(0xFF8FA89B)
    ),
    SKY_BLUE(
        id = "sky_blue",
        label = "Sky Blue",
        accent = Color(0xFF38BDF8),
        primaryText = Color(0xFFE6F4FE),
        secondaryText = Color(0xFF93B8CF)
    ),
    AMBER(
        id = "amber",
        label = "Amber",
        accent = Color(0xFFF59E0B),
        primaryText = Color(0xFFFAF3E0),
        secondaryText = Color(0xFFC4B18D)
    );

    companion object {
        fun fromId(id: String?): CardAccentTextOption =
            entries.firstOrNull { it.id.equals(id?.trim(), ignoreCase = true) } ?: EMERALD_GREEN
    }
}

/**
 * Resolved OLED theme applied across match cards, scorecards, and elevated surfaces.
 * Supports both curated presets and independent dual-panel custom combinations.
 */
data class OledCardTheme(
    val id: String,
    val label: String,
    val shortLabel: String,
    val subtitle: String,
    val background: Color,
    val accent: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val surfaceHigh: Color,
    val footerBg: Color,
    val accentContainer: Color,
    val subtleBorder: Color,
    val bgOptionId: String? = null,
    val accentOptionId: String? = null
) {
    fun next(): OledCardTheme {
        val list = entries
        val idx = list.indexOfFirst { it.id == id }
        return if (idx >= 0) list[(idx + 1) % list.size] else list.first()
    }

    companion object {
        val OLED_BLACK_WHITE = OledCardTheme(
            id = "oled_black_white",
            label = "OLED Black + White",
            shortLabel = "Black",
            subtitle = "Pure OLED • #0B0D10 / #FFFFFF",
            background = Color(0xFF0B0D10),
            accent = Color(0xFFFFFFFF),
            primaryText = Color(0xFFFFFFFF),
            secondaryText = Color(0xFFB4BCCB),
            surfaceHigh = Color(0xFF15181F),
            footerBg = Color(0xFF07080A),
            accentContainer = Color(0xFF1F242E),
            subtleBorder = Color(0xFF2D3340),
            bgOptionId = CardBackgroundOption.PURE_BLACK.id,
            accentOptionId = CardAccentTextOption.WHITE.id
        )

        val ESPRESSO_YELLOW = OledCardTheme(
            id = "espresso_yellow",
            label = "Espresso + Yellow",
            shortLabel = "Espresso Y",
            subtitle = "Brown & yellow • #261A14 / #FDE047",
            background = Color(0xFF261A14),
            accent = Color(0xFFFDE047),
            primaryText = Color(0xFFFDE047),
            secondaryText = Color(0xFFD6C2A3),
            surfaceHigh = Color(0xFF34241C),
            footerBg = Color(0xFF1B120E),
            accentContainer = Color(0xFF3D2E14),
            subtleBorder = Color(0xFF543C2E),
            bgOptionId = CardBackgroundOption.ESPRESSO_BROWN.id,
            accentOptionId = CardAccentTextOption.SOFT_YELLOW.id
        )

        val OBSIDIAN_EMERALD = OledCardTheme(
            id = "obsidian_emerald",
            label = "Obsidian Emerald",
            shortLabel = "Emerald",
            subtitle = "Tinted dark green • #0F1A16 / #10B981",
            background = Color(0xFF0F1A16),
            accent = Color(0xFF10B981),
            primaryText = Color(0xFFE6F0EC),
            secondaryText = Color(0xFF8FA89B),
            surfaceHigh = Color(0xFF162620),
            footerBg = Color(0xFF0B1310),
            accentContainer = Color(0xFF0E2E22),
            subtleBorder = Color(0xFF214235),
            bgOptionId = CardBackgroundOption.DEEP_FOREST.id,
            accentOptionId = CardAccentTextOption.EMERALD_GREEN.id
        )

        val WARM_ESPRESSO = OledCardTheme(
            id = "warm_espresso",
            label = "Warm Espresso",
            shortLabel = "Espresso",
            subtitle = "Brown & ivory • #211610 / #C88A55",
            background = Color(0xFF211610),
            accent = Color(0xFFC88A55),
            primaryText = Color(0xFFF5EFE6),
            secondaryText = Color(0xFFC4AD95),
            surfaceHigh = Color(0xFF2E1F17),
            footerBg = Color(0xFF170F0A),
            accentContainer = Color(0xFF3A2517),
            subtleBorder = Color(0xFF4D3423),
            bgOptionId = CardBackgroundOption.ESPRESSO_BROWN.id,
            accentOptionId = CardAccentTextOption.AMBER.id
        )

        val MIDNIGHT_AMBER = OledCardTheme(
            id = "midnight_amber",
            label = "Midnight Amber",
            shortLabel = "Amber",
            subtitle = "Gold & charcoal • #1B160E / #D97706",
            background = Color(0xFF1B160E),
            accent = Color(0xFFD97706),
            primaryText = Color(0xFFFAF3E0),
            secondaryText = Color(0xFFB5A894),
            surfaceHigh = Color(0xFF282014),
            footerBg = Color(0xFF130F09),
            accentContainer = Color(0xFF36240B),
            subtleBorder = Color(0xFF4A3617),
            bgOptionId = CardBackgroundOption.DARK_GREY.id,
            accentOptionId = CardAccentTextOption.AMBER.id
        )

        val entries: List<OledCardTheme> = listOf(
            OLED_BLACK_WHITE,
            ESPRESSO_YELLOW,
            OBSIDIAN_EMERALD,
            WARM_ESPRESSO,
            MIDNIGHT_AMBER
        )

        fun custom(bg: CardBackgroundOption, fg: CardAccentTextOption): OledCardTheme {
            val container = lerp(bg.background, fg.accent, 0.16f)
            return OledCardTheme(
                id = "custom_${bg.id}_${fg.id}",
                label = "${bg.label} + ${fg.label}",
                shortLabel = "${bg.label}",
                subtitle = "Custom dual-panel palette",
                background = bg.background,
                accent = fg.accent,
                primaryText = fg.primaryText,
                secondaryText = fg.secondaryText,
                surfaceHigh = bg.surfaceHigh,
                footerBg = bg.footerBg,
                accentContainer = container,
                subtleBorder = lerp(bg.subtleBorder, fg.accent, 0.18f),
                bgOptionId = bg.id,
                accentOptionId = fg.id
            )
        }

        fun fromId(id: String?): OledCardTheme {
            val clean = id?.trim().orEmpty()
            if (clean.startsWith("custom_")) {
                val rest = clean.removePrefix("custom_")
                val matchedBg = CardBackgroundOption.entries.firstOrNull { rest.startsWith("${it.id}_") }
                if (matchedBg != null) {
                    val fgId = rest.removePrefix("${matchedBg.id}_")
                    val matchedFg = CardAccentTextOption.fromId(fgId)
                    return custom(matchedBg, matchedFg)
                }
            }
            return entries.firstOrNull { it.id.equals(clean, ignoreCase = true) }
                ?: OBSIDIAN_EMERALD
        }
    }
}

val LocalCardTheme = compositionLocalOf { OledCardTheme.OBSIDIAN_EMERALD }

interface CardThemePreferences {
    fun loadTheme(): OledCardTheme
    fun saveTheme(theme: OledCardTheme)
}

class InMemoryCardThemePreferences(
    initialTheme: OledCardTheme = OledCardTheme.OBSIDIAN_EMERALD
) : CardThemePreferences {
    private var current: OledCardTheme = initialTheme
    override fun loadTheme(): OledCardTheme = current
    override fun saveTheme(theme: OledCardTheme) {
        current = theme
    }
}

class SharedPrefsCardThemePreferences(context: Context) : CardThemePreferences {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun loadTheme(): OledCardTheme =
        OledCardTheme.fromId(prefs.getString(KEY_CARD_THEME, null))

    override fun saveTheme(theme: OledCardTheme) {
        prefs.edit().putString(KEY_CARD_THEME, theme.id).apply()
    }

    companion object {
        private const val PREFS_NAME = "crickey_live_prefs_v1"
        private const val KEY_CARD_THEME = "selected_oled_card_theme"
    }
}
