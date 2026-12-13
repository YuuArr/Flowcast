package io.github.yuuarr.flowcast.ui.settings

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import io.github.yuuarr.flowcast.ai.CLAUDE_DEFAULT_MODEL
import io.github.yuuarr.flowcast.core.ai.GEMINI_DEFAULT_MODEL
import io.github.yuuarr.flowcast.security.AiProviderId
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settings by preferencesDataStore("settings")

/** Small app preferences (not secrets: API keys go to the Keystore-backed store in a later task). */
class SettingsStore(private val context: Context) {
    private val lockKey = booleanPreferencesKey("app_lock_enabled")
    private val providerKey = stringPreferencesKey("ai_provider")
    private val geminiModelKey = stringPreferencesKey("gemini_model")
    private val claudeModelKey = stringPreferencesKey("claude_model")
    private val noticeKey = booleanPreferencesKey("ai_notice_ack")
    private val onboardingKey = booleanPreferencesKey("onboarding_done")
    private val nameKey = stringPreferencesKey("user_name")
    private val hideBalanceKey = booleanPreferencesKey("hide_balance")
    private val paydayKey = androidx.datastore.preferences.core.intPreferencesKey("payday")

    val lockEnabled: Flow<Boolean> = context.settings.data.map { it[lockKey] ?: false }

    val aiProvider: Flow<AiProviderId> =
        context.settings.data.map { p -> p[providerKey]?.let { runCatching { AiProviderId.valueOf(it) }.getOrNull() } ?: AiProviderId.GEMINI }
    val geminiModel: Flow<String> = context.settings.data.map { it[geminiModelKey] ?: GEMINI_DEFAULT_MODEL }
    val claudeModel: Flow<String> = context.settings.data.map { it[claudeModelKey] ?: CLAUDE_DEFAULT_MODEL }
    /** The user has read the privacy notice shown before the first AI use. */
    val aiNoticeAck: Flow<Boolean> = context.settings.data.map { it[noticeKey] ?: false }

    suspend fun setAiProvider(id: AiProviderId) { context.settings.edit { it[providerKey] = id.name } }
    suspend fun setGeminiModel(model: String) { context.settings.edit { it[geminiModelKey] = model } }
    suspend fun setClaudeModel(model: String) { context.settings.edit { it[claudeModelKey] = model } }
    suspend fun setAiNoticeAck() { context.settings.edit { it[noticeKey] = true } }

    val onboardingDone: Flow<Boolean> = context.settings.data.map { it[onboardingKey] ?: false }
    suspend fun setOnboardingDone() { context.settings.edit { it[onboardingKey] = true } }

    /** The nickname shown on Home; stays on the phone. Empty when the user skipped it. */
    /** Home shows "Rp•••" instead of amounts (for using the phone in public). */
    val hideBalance: Flow<Boolean> = context.settings.data.map { it[hideBalanceKey] ?: false }
    suspend fun setHideBalance(hide: Boolean) { context.settings.edit { it[hideBalanceKey] = hide } }

    /** Day of the month pocket money or salary arrives (1–31); null means "count to month end". */
    private val reminderKey = booleanPreferencesKey("reminder_enabled")
    private val reminderHourKey = androidx.datastore.preferences.core.intPreferencesKey("reminder_hour")

    /** Daily reminder, off until the user turns it on. */
    val reminderEnabled: Flow<Boolean> = context.settings.data.map { it[reminderKey] ?: false }
    val reminderHour: Flow<Int> = context.settings.data.map { it[reminderHourKey] ?: 20 }
    suspend fun setReminder(enabled: Boolean, hour: Int) {
        context.settings.edit { it[reminderKey] = enabled; it[reminderHourKey] = hour.coerceIn(0, 23) }
    }

    private val notifKey = booleanPreferencesKey("notif_reader")
    private val notifAppsKey = androidx.datastore.preferences.core.stringSetPreferencesKey("notif_apps")
    private val notifSeenKey = androidx.datastore.preferences.core.stringSetPreferencesKey("notif_seen")

    /** Read payment notifications (off until the user turns it on and grants access). */
    val notifReader: Flow<Boolean> = context.settings.data.map { it[notifKey] ?: false }
    suspend fun setNotifReader(on: Boolean) { context.settings.edit { it[notifKey] = on } }

    /** Apps whose notifications are read; the known e-wallets and banks until the user changes it. */
    val notifApps: Flow<Set<String>> = context.settings.data.map {
        it[notifAppsKey] ?: io.github.yuuarr.flowcast.core.ai.NotificationParser.KNOWN_APPS.keys
    }
    suspend fun setNotifApp(pkg: String, on: Boolean) {
        context.settings.edit {
            val now = it[notifAppsKey] ?: io.github.yuuarr.flowcast.core.ai.NotificationParser.KNOWN_APPS.keys
            it[notifAppsKey] = if (on) now + pkg else now - pkg
        }
    }

    /** Other apps that posted something with a Rupiah amount, offered in Settings (package names only). */
    val notifSeen: Flow<Set<String>> = context.settings.data.map { it[notifSeenKey] ?: emptySet() }
    suspend fun addNotifSeen(pkg: String) {
        context.settings.edit { val now = it[notifSeenKey] ?: emptySet(); if (pkg !in now) it[notifSeenKey] = now + pkg }
    }

    private val sharePlanKey = booleanPreferencesKey("share_plan_ai")

    /** Send the plan summary (budgets, goals, debts without names) along with Ask AI and the monthly insight. */
    val sharePlanAi: Flow<Boolean> = context.settings.data.map { it[sharePlanKey] ?: true }
    suspend fun setSharePlanAi(on: Boolean) { context.settings.edit { it[sharePlanKey] = on } }

    val payday: Flow<Int?> = context.settings.data.map { it[paydayKey] }
    suspend fun setPayday(day: Int?) {
        context.settings.edit { if (day == null) it.remove(paydayKey) else it[paydayKey] = day.coerceIn(1, 31) }
    }

    val userName: Flow<String> = context.settings.data.map { it[nameKey].orEmpty() }
    suspend fun setUserName(name: String) {
        context.settings.edit { it[nameKey] = io.github.yuuarr.flowcast.ui.home.cleanName(name) }
    }

    suspend fun setLockEnabled(enabled: Boolean) {
        context.settings.edit { it[lockKey] = enabled }
    }
}
