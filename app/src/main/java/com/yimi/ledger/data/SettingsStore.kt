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

data class CloudLlmConfig(
    val baseUrl: String = "",
    val apiKey: String = "",
    val model: String = "",
) {
    val isConfigured: Boolean
        get() = baseUrl.isNotBlank() && apiKey.isNotBlank() && model.isNotBlank()
}

data class AppSettings(
    val webDav: WebDavConfig = WebDavConfig(),
    val paymentListenerEnabled: Boolean = false,
    val currentLedgerId: Long = 1L,
    val selectedLlmModelId: String = "minicpm5-2b-q4km",
    val parserMode: String = "local",
    val cloudLlm: CloudLlmConfig = CloudLlmConfig(),
    val appLockEnabled: Boolean = true,
    val themeStyle: String = SettingsStore.THEME_WARM,
) {
    val isCloudMode: Boolean get() = parserMode == SettingsStore.PARSER_CLOUD
    val isCloudReady: Boolean get() = isCloudMode && cloudLlm.isConfigured
}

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
            parserMode = prefs[KEY_PARSER_MODE] ?: PARSER_LOCAL,
            cloudLlm = CloudLlmConfig(
                baseUrl = prefs[KEY_CLOUD_URL] ?: "",
                apiKey = prefs[KEY_CLOUD_KEY] ?: "",
                model = prefs[KEY_CLOUD_MODEL] ?: "",
            ),
            appLockEnabled = prefs[KEY_APP_LOCK] ?: true,
            themeStyle = prefs[KEY_THEME_STYLE] ?: THEME_WARM,
        )
    }

    fun isAppLockEnabledSync(): Boolean =
        context.getSharedPreferences(LOCK_PREFS, Context.MODE_PRIVATE)
            .getBoolean(LOCK_KEY, true)

    fun getThemeStyleSync(): String =
        context.getSharedPreferences(THEME_PREFS, Context.MODE_PRIVATE)
            .getString(THEME_KEY, THEME_WARM) ?: THEME_WARM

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

    suspend fun setAppLockEnabled(enabled: Boolean) {
        context.getSharedPreferences(LOCK_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(LOCK_KEY, enabled)
            .apply()
        context.dataStore.edit { it[KEY_APP_LOCK] = enabled }
    }

    suspend fun setThemeStyle(styleId: String) {
        context.getSharedPreferences(THEME_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(THEME_KEY, styleId)
            .apply()
        context.dataStore.edit { it[KEY_THEME_STYLE] = styleId }
    }

    suspend fun setCurrentLedger(id: Long) {
        context.dataStore.edit { it[KEY_LEDGER] = id }
    }

    suspend fun setSelectedLlmModel(id: String) {
        context.dataStore.edit { it[KEY_LLM] = id }
        context.getSharedPreferences(MODEL_PREFS, Context.MODE_PRIVATE).edit().putString(MODEL_KEY, id).apply()
    }

    suspend fun setParserMode(mode: String) {
        context.dataStore.edit { it[KEY_PARSER_MODE] = mode }
    }

    suspend fun updateCloudLlm(config: CloudLlmConfig) {
        context.dataStore.edit {
            it[KEY_CLOUD_URL] = config.baseUrl
            it[KEY_CLOUD_KEY] = config.apiKey
            it[KEY_CLOUD_MODEL] = config.model
        }
    }

    companion object {
        private val KEY_URL = stringPreferencesKey("webdav_url")
        private val KEY_USER = stringPreferencesKey("webdav_user")
        private val KEY_PASS = stringPreferencesKey("webdav_pass")
        private val KEY_AUTO = booleanPreferencesKey("webdav_auto")
        private val KEY_PAY = booleanPreferencesKey("payment_listener")
        private val KEY_LEDGER = longPreferencesKey("current_ledger")
        private val KEY_LLM = stringPreferencesKey("selected_llm_model")
        private val KEY_PARSER_MODE = stringPreferencesKey("parser_mode")
        private val KEY_CLOUD_URL = stringPreferencesKey("cloud_llm_url")
        private val KEY_CLOUD_KEY = stringPreferencesKey("cloud_llm_key")
        private val KEY_CLOUD_MODEL = stringPreferencesKey("cloud_llm_model")
        private val KEY_APP_LOCK = booleanPreferencesKey("app_lock_enabled")
        private val KEY_THEME_STYLE = stringPreferencesKey("theme_style")
        const val DEFAULT_LLM = "minicpm5-2b-q4km"
        const val PARSER_LOCAL = "local"
        const val PARSER_CLOUD = "cloud"
        const val THEME_PROFESSIONAL = "professional"
        const val THEME_LIGHTWEIGHT = "lightweight"
        const val THEME_WARM = "warm"
        const val MODEL_PREFS = "selected_model"
        const val MODEL_KEY = "llm_id"
        const val LOCK_PREFS = "app_lock"
        const val LOCK_KEY = "app_lock_enabled"
        const val THEME_PREFS = "app_theme"
        const val THEME_KEY = "theme_style"
    }
}
