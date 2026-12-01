package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.AppConstants
import com.example.data.ProxyConfig
import com.example.data.SheetFormat
import com.example.data.UserAgentProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "raj_insta_prefs")

data class UserPreferences(
    val isDarkTheme: Boolean = true,
    val selectedCountry: String? = null,
    val masterPassword: String = "",
    val twoFaSecret: String = "",
    val proxyConfig: ProxyConfig = ProxyConfig(),
    val proxyOn: Boolean = false,
    val sheetFormat: SheetFormat = SheetFormat.NUMBER_PASSWORD_COOKIES,
    val tempMailUser: String = AppConstants.DEFAULT_TEMPMAIL_USER,
    val tempMailInboxKey: String = AppConstants.DEFAULT_TEMPMAIL_INBOX_KEY,
    val userAgentProfile: UserAgentProfile = UserAgentProfile.CHROME_PIXEL_8,
    val autoRotateUserAgent: Boolean = true,
    val activeScreenCount: Int = 4
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val IS_DARK_THEME = booleanPreferencesKey("is_dark_theme")
        val SELECTED_COUNTRY = stringPreferencesKey("selected_country")
        val MASTER_PASSWORD = stringPreferencesKey("master_password")
        val TWO_FA_SECRET = stringPreferencesKey("two_fa_secret")
        val PROXY_HOST = stringPreferencesKey("proxy_host")
        val PROXY_PORT = stringPreferencesKey("proxy_port")
        val PROXY_USER = stringPreferencesKey("proxy_user")
        val PROXY_PASS = stringPreferencesKey("proxy_pass")
        val PROXY_ON = booleanPreferencesKey("proxy_on")
        val SHEET_FORMAT = stringPreferencesKey("sheet_format")
        val TEMPMAIL_USER = stringPreferencesKey("tempmail_user")
        val TEMPMAIL_INBOX_KEY = stringPreferencesKey("tempmail_inbox_key")
        val USER_AGENT_PROFILE = stringPreferencesKey("user_agent_profile")
        val AUTO_ROTATE_UA = booleanPreferencesKey("auto_rotate_ua")
        val ACTIVE_SCREEN_COUNT = intPreferencesKey("active_screen_count")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        UserPreferences(
            isDarkTheme = prefs[Keys.IS_DARK_THEME] ?: true,
            selectedCountry = prefs[Keys.SELECTED_COUNTRY]?.takeIf { it.isNotBlank() },
            masterPassword = prefs[Keys.MASTER_PASSWORD] ?: "",
            twoFaSecret = prefs[Keys.TWO_FA_SECRET] ?: "",
            proxyConfig = ProxyConfig(
                host = prefs[Keys.PROXY_HOST] ?: "",
                port = prefs[Keys.PROXY_PORT] ?: "",
                username = prefs[Keys.PROXY_USER] ?: "",
                password = prefs[Keys.PROXY_PASS] ?: ""
            ),
            proxyOn = prefs[Keys.PROXY_ON] ?: false,
            sheetFormat = SheetFormat.fromKey(prefs[Keys.SHEET_FORMAT]),
            tempMailUser = prefs[Keys.TEMPMAIL_USER]?.takeIf { it.isNotBlank() }
                ?: AppConstants.DEFAULT_TEMPMAIL_USER,
            tempMailInboxKey = prefs[Keys.TEMPMAIL_INBOX_KEY]?.takeIf { it.isNotBlank() }
                ?: AppConstants.DEFAULT_TEMPMAIL_INBOX_KEY,
            userAgentProfile = UserAgentProfile.fromKey(prefs[Keys.USER_AGENT_PROFILE]),
            autoRotateUserAgent = prefs[Keys.AUTO_ROTATE_UA] ?: true,
            activeScreenCount = (prefs[Keys.ACTIVE_SCREEN_COUNT] ?: 4).coerceIn(1, 4)
        )
    }

    suspend fun setDarkTheme(isDark: Boolean) {
        context.dataStore.edit { it[Keys.IS_DARK_THEME] = isDark }
    }

    suspend fun setSelectedCountry(country: String) {
        context.dataStore.edit { it[Keys.SELECTED_COUNTRY] = country }
    }

    suspend fun setMasterPassword(password: String) {
        context.dataStore.edit { it[Keys.MASTER_PASSWORD] = password }
    }

    suspend fun setTwoFaSecret(secret: String) {
        context.dataStore.edit { it[Keys.TWO_FA_SECRET] = secret }
    }

    suspend fun setProxyConfig(config: ProxyConfig, autoEnable: Boolean) {
        context.dataStore.edit {
            it[Keys.PROXY_HOST] = config.host
            it[Keys.PROXY_PORT] = config.port
            it[Keys.PROXY_USER] = config.username
            it[Keys.PROXY_PASS] = config.password
            if (autoEnable) {
                it[Keys.PROXY_ON] = true
            }
        }
    }

    suspend fun setProxyOn(enabled: Boolean) {
        context.dataStore.edit { it[Keys.PROXY_ON] = enabled }
    }

    suspend fun setSheetFormat(format: SheetFormat) {
        context.dataStore.edit { it[Keys.SHEET_FORMAT] = format.storageKey }
    }

    suspend fun setTempMailConfig(email: String, inboxKey: String) {
        context.dataStore.edit {
            it[Keys.TEMPMAIL_USER] = email
            it[Keys.TEMPMAIL_INBOX_KEY] = inboxKey
        }
    }

    suspend fun setUserAgentProfile(profile: UserAgentProfile) {
        context.dataStore.edit { it[Keys.USER_AGENT_PROFILE] = profile.storageKey }
    }

    suspend fun setAutoRotateUserAgent(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_ROTATE_UA] = enabled }
    }

    suspend fun setActiveScreenCount(count: Int) {
        context.dataStore.edit { it[Keys.ACTIVE_SCREEN_COUNT] = count.coerceIn(1, 4) }
    }
}
