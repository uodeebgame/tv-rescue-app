package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ads.AdConstants
import com.example.domain.model.AppLocaleOption
import com.example.domain.model.CapabilityMode
import com.example.domain.model.RescueOutcomeType
import com.example.domain.model.RescueRunRecord
import com.example.domain.model.UserSymptom
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Context.tvRescueDataStore by preferencesDataStore(name = "tv_rescue_prefs")

data class StoredPreferences(
    val locale: AppLocaleOption = AppLocaleOption.SYSTEM,
    val reduceMotion: Boolean = false,
    val largeTextMode: Boolean = false,
    val soundMuted: Boolean = false,
    val history: List<RescueRunRecord> = emptyList(),
    val isAdFreeUser: Boolean = false,
    val completedDiagnosesCount: Int = 0,
    val lastInterstitialTimestamp: Long = 0L,
    val aiScansUsedToday: Int = 0,
    val aiBonusScansToday: Int = 0,
)

class LocalPreferencesRepository(private val context: Context) {

    private object Keys {
        val LOCALE = stringPreferencesKey("locale_option")
        val REDUCE_MOTION = booleanPreferencesKey("reduce_motion")
        val LARGE_TEXT_MODE = booleanPreferencesKey("large_text_mode")
        val SOUND_MUTED = booleanPreferencesKey("sound_muted")
        val HISTORY_BLOB = stringPreferencesKey("rescue_history_records")
        val IS_AD_FREE_USER = booleanPreferencesKey("is_ad_free_user")
        val COMPLETED_DIAGNOSES_COUNT = intPreferencesKey("completed_diagnoses_count")
        val LAST_INTERSTITIAL_TIMESTAMP = longPreferencesKey("last_interstitial_timestamp")
        val AI_SCAN_QUOTA_DATE = stringPreferencesKey("ai_scan_quota_date")
        val AI_SCANS_USED_TODAY = intPreferencesKey("ai_scans_used_today")
        val AI_BONUS_SCANS_TODAY = intPreferencesKey("ai_bonus_scans_today")
    }

    val preferencesFlow: Flow<StoredPreferences> = context.tvRescueDataStore.data.map { prefs ->
        val locale = prefs[Keys.LOCALE]?.let { runCatching { AppLocaleOption.valueOf(it) }.getOrNull() }
            ?: AppLocaleOption.SYSTEM
        val reduceMotion = prefs[Keys.REDUCE_MOTION] ?: false
        val largeTextMode = prefs[Keys.LARGE_TEXT_MODE] ?: false
        val soundMuted = prefs[Keys.SOUND_MUTED] ?: false
        val history = decodeHistory(prefs[Keys.HISTORY_BLOB].orEmpty())
        val isAdFreeUser = prefs[Keys.IS_AD_FREE_USER] ?: false
        val completedDiagnosesCount = prefs[Keys.COMPLETED_DIAGNOSES_COUNT] ?: 0
        val lastInterstitialTimestamp = prefs[Keys.LAST_INTERSTITIAL_TIMESTAMP] ?: 0L
        val today = currentDayKey()
        val storedDay = prefs[Keys.AI_SCAN_QUOTA_DATE]
        val scansUsedToday = if (storedDay == today) (prefs[Keys.AI_SCANS_USED_TODAY] ?: 0) else 0
        val bonusScansToday = if (storedDay == today) (prefs[Keys.AI_BONUS_SCANS_TODAY] ?: 0) else 0
        StoredPreferences(
            locale = locale,
            reduceMotion = reduceMotion,
            largeTextMode = largeTextMode,
            soundMuted = soundMuted,
            history = history,
            isAdFreeUser = isAdFreeUser,
            completedDiagnosesCount = completedDiagnosesCount,
            lastInterstitialTimestamp = lastInterstitialTimestamp,
            aiScansUsedToday = scansUsedToday,
            aiBonusScansToday = bonusScansToday,
        )
    }

    suspend fun setLocale(locale: AppLocaleOption) {
        context.tvRescueDataStore.edit { prefs ->
            prefs[Keys.LOCALE] = locale.name
        }
    }

    suspend fun setReduceMotion(enabled: Boolean) {
        context.tvRescueDataStore.edit { prefs ->
            prefs[Keys.REDUCE_MOTION] = enabled
        }
    }

    suspend fun setLargeTextMode(enabled: Boolean) {
        context.tvRescueDataStore.edit { prefs ->
            prefs[Keys.LARGE_TEXT_MODE] = enabled
        }
    }

    suspend fun setSoundMuted(muted: Boolean) {
        context.tvRescueDataStore.edit { prefs ->
            prefs[Keys.SOUND_MUTED] = muted
        }
    }

    suspend fun setAdFreeUser(enabled: Boolean) {
        context.tvRescueDataStore.edit { prefs ->
            prefs[Keys.IS_AD_FREE_USER] = enabled
        }
    }

    suspend fun saveAdTelemetry(completedDiagnosesCount: Int, lastInterstitialTimestamp: Long) {
        context.tvRescueDataStore.edit { prefs ->
            prefs[Keys.COMPLETED_DIAGNOSES_COUNT] = completedDiagnosesCount
            prefs[Keys.LAST_INTERSTITIAL_TIMESTAMP] = lastInterstitialTimestamp
        }
    }

    suspend fun consumeAiDiagnosticScan(): Boolean {
        var consumed = false
        val today = currentDayKey()
        context.tvRescueDataStore.edit { prefs ->
            val storedDay = prefs[Keys.AI_SCAN_QUOTA_DATE]
            val used = if (storedDay == today) (prefs[Keys.AI_SCANS_USED_TODAY] ?: 0) else 0
            val bonus = if (storedDay == today) (prefs[Keys.AI_BONUS_SCANS_TODAY] ?: 0) else 0
            val remaining = (AdConstants.DAILY_FREE_AI_SCANS + bonus - used).coerceAtLeast(0)
            prefs[Keys.AI_SCAN_QUOTA_DATE] = today
            if (storedDay != today) {
                prefs[Keys.AI_BONUS_SCANS_TODAY] = 0
            }
            if (remaining > 0) {
                prefs[Keys.AI_SCANS_USED_TODAY] = used + 1
                consumed = true
            } else {
                prefs[Keys.AI_SCANS_USED_TODAY] = used
            }
        }
        return consumed
    }

    suspend fun addBonusAiScans(amount: Int) {
        if (amount <= 0) return
        val today = currentDayKey()
        context.tvRescueDataStore.edit { prefs ->
            val storedDay = prefs[Keys.AI_SCAN_QUOTA_DATE]
            val used = if (storedDay == today) (prefs[Keys.AI_SCANS_USED_TODAY] ?: 0) else 0
            val bonus = if (storedDay == today) (prefs[Keys.AI_BONUS_SCANS_TODAY] ?: 0) else 0
            prefs[Keys.AI_SCAN_QUOTA_DATE] = today
            prefs[Keys.AI_SCANS_USED_TODAY] = used
            prefs[Keys.AI_BONUS_SCANS_TODAY] = bonus + amount
        }
    }

    internal suspend fun resetForTesting() {
        context.tvRescueDataStore.edit { it.clear() }
    }

    private fun currentDayKey(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    suspend fun recordRescueRun(record: RescueRunRecord) {
        context.tvRescueDataStore.edit { prefs ->
            val current = decodeHistory(prefs[Keys.HISTORY_BLOB].orEmpty())
                .filterNot { it.id == record.id }
            val updated = (listOf(record) + current).take(20)
            prefs[Keys.HISTORY_BLOB] = encodeHistory(updated)
        }
    }

    suspend fun clearHistory() {
        context.tvRescueDataStore.edit { prefs ->
            prefs[Keys.HISTORY_BLOB] = ""
        }
    }

    private fun encodeHistory(records: List<RescueRunRecord>): String {
        return records.joinToString("\n") { r ->
            listOf(
                r.id,
                r.timestampMillis.toString(),
                r.symptom.name,
                r.outcomeType.name,
                r.cleanedBytes.toString(),
                r.memoryDeltaBytes?.toString() ?: "null",
                r.capabilityMode.name,
                r.appsClosedCount.toString(),
            ).joinToString("|")
        }
    }

    private fun decodeHistory(raw: String): List<RescueRunRecord> {
        if (raw.isBlank()) return emptyList()
        return raw.lines().mapNotNull { line ->
            val parts = line.split("|")
            if (parts.size < 7) return@mapNotNull null
            runCatching {
                // Handle both legacy 9-column records (where col 7 was isPreviewDemo) and 8-column real-only records
                if (parts.size >= 9) {
                    val wasDemo = parts[7].toBooleanStrictOrNull() == true
                    if (wasDemo) return@runCatching null
                    RescueRunRecord(
                        id = parts[0],
                        timestampMillis = parts[1].toLong(),
                        symptom = UserSymptom.valueOf(parts[2]),
                        outcomeType = RescueOutcomeType.valueOf(parts[3]),
                        cleanedBytes = parts[4].toLong(),
                        memoryDeltaBytes = parts[5].takeIf { it != "null" }?.toLong(),
                        capabilityMode = CapabilityMode.valueOf(parts[6]),
                        appsClosedCount = parts[8].toIntOrNull() ?: 0,
                    )
                } else {
                    RescueRunRecord(
                        id = parts[0],
                        timestampMillis = parts[1].toLong(),
                        symptom = UserSymptom.valueOf(parts[2]),
                        outcomeType = RescueOutcomeType.valueOf(parts[3]),
                        cleanedBytes = parts[4].toLong(),
                        memoryDeltaBytes = parts[5].takeIf { it != "null" }?.toLong(),
                        capabilityMode = CapabilityMode.valueOf(parts[6]),
                        appsClosedCount = parts.getOrNull(7)?.toIntOrNull() ?: 0,
                    )
                }
            }.getOrNull()
        }
    }
}
