package com.example.data

import com.example.data.local.PreferencesRepository
import com.example.data.local.SavedAccountDao
import com.example.data.local.SavedAccountEntity
import com.example.data.local.UserPreferences
import kotlinx.coroutines.flow.Flow

class AccountRepository(
    private val dao: SavedAccountDao,
    private val prefs: PreferencesRepository
) {
    val savedAccounts: Flow<List<SavedAccountEntity>> = dao.observeAll()
    val userPreferences: Flow<UserPreferences> = prefs.preferencesFlow

    suspend fun saveAccount(account: SavedAccountEntity) = dao.insert(account)
    suspend fun deleteAccount(id: Long) = dao.deleteById(id)
    suspend fun clearAllAccounts() = dao.clearAll()

    suspend fun setDarkTheme(isDark: Boolean) = prefs.setDarkTheme(isDark)
    suspend fun setSelectedCountry(country: String) = prefs.setSelectedCountry(country)
    suspend fun setMasterPassword(password: String) = prefs.setMasterPassword(password)
    suspend fun setTwoFaSecret(secret: String) = prefs.setTwoFaSecret(secret)
    suspend fun setProxyConfig(config: ProxyConfig, autoEnable: Boolean) =
        prefs.setProxyConfig(config, autoEnable)
    suspend fun setProxyOn(enabled: Boolean) = prefs.setProxyOn(enabled)
    suspend fun setSheetFormat(format: SheetFormat) = prefs.setSheetFormat(format)
    suspend fun setTempMailConfig(email: String, inboxKey: String) =
        prefs.setTempMailConfig(email, inboxKey)
    suspend fun setUserAgentProfile(profile: UserAgentProfile) =
        prefs.setUserAgentProfile(profile)
    suspend fun setAutoRotateUserAgent(enabled: Boolean) =
        prefs.setAutoRotateUserAgent(enabled)
    suspend fun setActiveScreenCount(count: Int) =
        prefs.setActiveScreenCount(count)
}
