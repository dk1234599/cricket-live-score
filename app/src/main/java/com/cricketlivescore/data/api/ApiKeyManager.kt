// Developed and designed by Dharam Karhana (Dk / dharamkarhana)
package com.cricketlivescore.data.api

import android.content.Context
import com.cricketlivescore.data.model.ActiveApiSource
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Manages Primary (`CRICKET_API_KEY`) and Backup (`CRICKET_API_KEY_BACKUP`) keys with
 * automatic daily failover persisted per UTC calendar day.
 */
interface ApiKeyManager {
    fun currentActiveSource(): ActiveApiSource
    fun currentActiveKey(): String?
    fun markExhausted(source: ActiveApiSource)
    fun hasAnyKey(): Boolean
    fun hasBackupKey(): Boolean
}

class InMemoryApiKeyManager(
    primaryKey: String,
    backupKey: String = "",
    private val dayProvider: () -> String = ::currentUtcDayKey
) : ApiKeyManager {
    private val cleanPrimary = primaryKey.trim()
    private val cleanBackup = backupKey.trim()
    private var primaryExhaustedDay: String? = null
    private var backupExhaustedDay: String? = null

    override fun hasAnyKey(): Boolean = cleanPrimary.isNotEmpty() || cleanBackup.isNotEmpty()
    override fun hasBackupKey(): Boolean = cleanBackup.isNotEmpty()

    override fun currentActiveSource(): ActiveApiSource {
        val today = dayProvider()
        if (cleanPrimary.isNotEmpty() && primaryExhaustedDay != today) {
            return ActiveApiSource.PRIMARY_KEY
        }
        if (cleanBackup.isNotEmpty() && backupExhaustedDay != today) {
            return ActiveApiSource.BACKUP_KEY
        }
        return ActiveApiSource.RSS_FALLBACK
    }

    override fun currentActiveKey(): String? = when (currentActiveSource()) {
        ActiveApiSource.PRIMARY_KEY -> cleanPrimary
        ActiveApiSource.BACKUP_KEY -> cleanBackup
        ActiveApiSource.RSS_FALLBACK -> null
    }

    override fun markExhausted(source: ActiveApiSource) {
        val today = dayProvider()
        when (source) {
            ActiveApiSource.PRIMARY_KEY -> primaryExhaustedDay = today
            ActiveApiSource.BACKUP_KEY -> backupExhaustedDay = today
            ActiveApiSource.RSS_FALLBACK -> Unit
        }
    }
}

class SharedPrefsApiKeyManager(
    context: Context,
    primaryKey: String,
    backupKey: String = "",
    private val dayProvider: () -> String = ::currentUtcDayKey
) : ApiKeyManager {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val cleanPrimary = primaryKey.trim()
    private val cleanBackup = backupKey.trim()

    override fun hasAnyKey(): Boolean = cleanPrimary.isNotEmpty() || cleanBackup.isNotEmpty()
    override fun hasBackupKey(): Boolean = cleanBackup.isNotEmpty()

    override fun currentActiveSource(): ActiveApiSource {
        val today = dayProvider()
        val pDay = prefs.getString(KEY_PRIMARY_EXHAUSTED_DAY, null)
        val bDay = prefs.getString(KEY_BACKUP_EXHAUSTED_DAY, null)
        if (cleanPrimary.isNotEmpty() && pDay != today) {
            return ActiveApiSource.PRIMARY_KEY
        }
        if (cleanBackup.isNotEmpty() && bDay != today) {
            return ActiveApiSource.BACKUP_KEY
        }
        return ActiveApiSource.RSS_FALLBACK
    }

    override fun currentActiveKey(): String? = when (currentActiveSource()) {
        ActiveApiSource.PRIMARY_KEY -> cleanPrimary
        ActiveApiSource.BACKUP_KEY -> cleanBackup
        ActiveApiSource.RSS_FALLBACK -> null
    }

    override fun markExhausted(source: ActiveApiSource) {
        val today = dayProvider()
        when (source) {
            ActiveApiSource.PRIMARY_KEY ->
                prefs.edit().putString(KEY_PRIMARY_EXHAUSTED_DAY, today).apply()
            ActiveApiSource.BACKUP_KEY ->
                prefs.edit().putString(KEY_BACKUP_EXHAUSTED_DAY, today).apply()
            ActiveApiSource.RSS_FALLBACK -> Unit
        }
    }

    companion object {
        private const val PREFS_NAME = "cricket_api_key_state"
        private const val KEY_PRIMARY_EXHAUSTED_DAY = "primary_exhausted_utc_day"
        private const val KEY_BACKUP_EXHAUSTED_DAY = "backup_exhausted_utc_day"
    }
}

fun currentUtcDayKey(nowMillis: Long = System.currentTimeMillis()): String {
    val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    fmt.timeZone = TimeZone.getTimeZone("UTC")
    return fmt.format(Date(nowMillis))
}
