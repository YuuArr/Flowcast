package io.github.yuuarr.flowcast.ui.settings

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settings by preferencesDataStore("settings")

/** Small app preferences (not secrets: API keys go to the Keystore-backed store in a later task). */
class SettingsStore(private val context: Context) {
    private val lockKey = booleanPreferencesKey("app_lock_enabled")

    val lockEnabled: Flow<Boolean> = context.settings.data.map { it[lockKey] ?: false }

    suspend fun setLockEnabled(enabled: Boolean) {
        context.settings.edit { it[lockKey] = enabled }
    }
}
