// Developed and designed by Dharam Karhana (Dk / dharamkarhana)
package com.cricketlivescore.ui.theme

import android.content.Context
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Battery-saving, night-friendly OLED palettes for Featured Live and Match list cards.
 */
enum class OledCardTheme(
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
    val subtleBorder: Color
) {
    OBSIDIAN_EMERALD(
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
        subtleBorder = Color(0xFF214235)
    ),
    WARM_ESPRESSO(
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
        subtleBorder = Color(0xFF4D3423)
    ),
    MIDNIGHT_AMBER(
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
        subtleBorder = Color(0xFF4A3617)
    );

    fun next(): OledCardTheme {
        val list = entries
        return list[(ordinal + 1) % list.size]
    }

    companion object {
        fun fromId(id: String?): OledCardTheme {
            return entries.firstOrNull { it.id.equals(id?.trim(), ignoreCase = true) }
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
