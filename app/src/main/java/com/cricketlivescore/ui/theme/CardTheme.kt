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
        subtitle = "Refined dark • #0A0F0D / #10B981",
        background = Color(0xFF0A0F0D),
        accent = Color(0xFF10B981),
        primaryText = Color(0xFFE6F0EC),
        secondaryText = Color(0xFF8FA89B),
        surfaceHigh = Color(0xFF121C18),
        footerBg = Color(0xFF070C0A),
        accentContainer = Color(0xFF0D281F),
        subtleBorder = Color(0xFF1B332A)
    ),
    WARM_ESPRESSO(
        id = "warm_espresso",
        label = "Warm Espresso",
        shortLabel = "Espresso",
        subtitle = "Brown & ivory • #120E0B / #C88A55",
        background = Color(0xFF120E0B),
        accent = Color(0xFFC88A55),
        primaryText = Color(0xFFF5EFE6),
        secondaryText = Color(0xFFB59E88),
        surfaceHigh = Color(0xFF1F1712),
        footerBg = Color(0xFF0D0A07),
        accentContainer = Color(0xFF2B1D13),
        subtleBorder = Color(0xFF3A281A)
    ),
    MIDNIGHT_AMBER(
        id = "midnight_amber",
        label = "Midnight Amber",
        shortLabel = "Amber",
        subtitle = "Gold & charcoal • #0D0D10 / #D97706",
        background = Color(0xFF0D0D10),
        accent = Color(0xFFD97706),
        primaryText = Color(0xFFFAF3E0),
        secondaryText = Color(0xFF9CA3AF),
        surfaceHigh = Color(0xFF17171D),
        footerBg = Color(0xFF09090C),
        accentContainer = Color(0xFF2C1E0B),
        subtleBorder = Color(0xFF3B2A14)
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
