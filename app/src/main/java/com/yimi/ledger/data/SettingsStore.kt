package com.yimi.ledger.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore("yimi_settings")

data class WebDavConfig(
    val url: String = "https://dav.jianguoyun.com/dav/",
    val username: String = "",
    val password: String = "",
    val autoBackup: Boolean = false,
)

data class AppSettings(
    val webDav: WebDavConfig = WebDavConfig(),
    val paymentListenerEnabled: Boolean = false,
    val currentLedgerId: Long = 1L,
    val selectedLlmModelId: String = "minicpm5-2b-q4km",
)

class SettingsStore(private val context: Context) {
    val settings: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        AppSettings(
            webDav = WebDavConfig(
                url = prefs[KEY_URL] ?: "https://dav.jianguoyun.com/dav/",
                username = prefs[KEY_USER] ?: "",
                password = prefs[KEY_PASS] ?: "",
                autoBackup = prefs[KEY_AUTO] ?: false,
            ),
            paymentListenerEnabled = prefs[KEY_PAY] ?: false,
            currentLedgerId = prefs[KEY_LEDGER] ?: 1L,
            selectedLlmModelId = prefs[KEY_LLM] ?: DEFAULT_LLM,
        )
    }

    suspend fun updateWebDav(config: WebDavConfig) {
        context.dataStore.edit { prefs ->
            prefs[KEY_URL] = config.url
            prefs[KEY_USER] = config.username
            prefs[KEY_PASS] = config.password
            prefs[KEY_AUTO] = config.autoBackup
        }
    }

    suspend fun setPaymentListener(enabled: Boolean) {
        context.dataStore.edit { it[KEY_PAY] = enabled }
    }

    suspend fun setCurrentLedger(id: Long) {
        context.dataStore.edit { it[KEY_LEDGER] = id }
    }

    suspend fun setSelectedLlmModel(id: String) {
        context.dataStore.edit { it[KEY_LLM] = id }
        context.getSharedPreferences(MODEL_PREFS, Context.MODE_PRIVATE).edit().putString(MODEL_KEY, id).apply()
    }

    companion object {
        private val KEY_URL = stringPreferencesKey("webdav_url")
        private val KEY_USER = stringPreferencesKey("webdav_user")
        private val KEY_PASS = stringPreferencesKey("webdav_pass")
        private val KEY_AUTO = booleanPreferencesKey("webdav_auto")
        private val KEY_PAY = booleanPreferencesKey("payment_listener")
        private val KEY_LEDGER = longPreferencesKey("current_ledger")
        private val KEY_LLM = stringPreferencesKey("selected_llm_model")
        const val DEFAULT_LLM = "minicpm5-2b-q4km"
        const val MODEL_PREFS = "selected_model"
        const val MODEL_KEY = "llm_id"
    }
}
