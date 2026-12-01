package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.AccountRepository
import com.example.data.AppConstants
import com.example.data.CountryItem
import com.example.data.ProxyConfig
import com.example.data.SheetFormat
import com.example.data.UserAgentProfile
import com.example.data.local.SavedAccountEntity
import com.example.data.remote.TempMailService
import com.example.util.XlsxExporter
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.random.Random

enum class ActiveModal {
    NONE,
    COUNTRY,
    PASSWORD,
    PROXY,
    SHEET_FORMAT,
    VIEW_ACCOUNTS,
    TEMP_MAIL,
    BROWSER_SETTINGS
}

enum class LogLevel {
    INFO,
    SUCCESS,
    OTP,
    WARN,
    ERROR
}

data class LogEntry(
    val id: Long,
    val timestamp: String,
    val source: String,
    val message: String,
    val level: LogLevel = LogLevel.INFO,
    val highlightValue: String? = null
)

data class ScreenRuntimeState(
    val url: String = AppConstants.ABOUT_BLANK,
    val isRunning: Boolean = false,
    val isAutomationActive: Boolean = false,
    val phase: Int = 1,
    val generatedNumber: String = "",
    val tempMailAddress: String = "",
    val firstOtp: String = "",
    val p2PasswordDone: Boolean = false,
    val waitingForOtp: Boolean = false,
    val otpPollAttempts: Int = 0,
    val birthDay: Int = 14,
    val birthMonth: Int = 5,
    val birthYear: Int = 2002,
    val capturedTwoFa: String = "",
    val s2Stage: Int = 0,
    val deviceProfile: UserAgentProfile = UserAgentProfile.CHROME_PIXEL_8,
    val loadTrigger: Long = 0L,
    val resumeTrigger: Long = 0L,
    val autofillTrigger: Long = 0L,
    val clearSessionTrigger: Long = 0L,
    val progress: Int = 10
)

data class MainUiState(
    val isDarkTheme: Boolean = true,
    val selectedCountry: String? = null,
    val generatedNumber: String = "",
    val masterPassword: String = "",
    val twoFaSecret: String = "",
    val proxyConfig: ProxyConfig = ProxyConfig(),
    val proxyOn: Boolean = false,
    val sheetFormat: SheetFormat = SheetFormat.NUMBER_PASSWORD_COOKIES,
    val tempMailUser: String = AppConstants.DEFAULT_TEMPMAIL_USER,
    val tempMailInboxKey: String = AppConstants.DEFAULT_TEMPMAIL_INBOX_KEY,
    val userAgentProfile: UserAgentProfile = UserAgentProfile.CHROME_PIXEL_8,
    val autoRotateUserAgent: Boolean = true,
    val activeScreenIndex: Int = 1,
    val activeScreenCount: Int = 4,
    val accountCountInput: String = "1",
    val savedAccounts: List<SavedAccountEntity> = emptyList(),
    val activeModal: ActiveModal = ActiveModal.NONE,
    val isDrawerOpen: Boolean = false,
    val countryQuery: String = "",
    val screen1: ScreenRuntimeState = ScreenRuntimeState(
        url = AppConstants.META_SCREEN1_URL,
        isRunning = true,
        phase = 1,
        birthYear = 2002,
        deviceProfile = UserAgentProfile.GALAXY_S25_ULTRA,
        loadTrigger = 1L,
        progress = 10
    ),
    val screen2: ScreenRuntimeState = ScreenRuntimeState(
        url = AppConstants.META_SCREEN1_URL,
        isRunning = true,
        phase = 1,
        birthYear = 2003,
        deviceProfile = UserAgentProfile.CHROME_PIXEL_9_PRO,
        loadTrigger = 1L,
        progress = 10
    ),
    val screen3: ScreenRuntimeState = ScreenRuntimeState(
        url = AppConstants.META_SCREEN1_URL,
        isRunning = true,
        phase = 1,
        birthYear = 2001,
        deviceProfile = UserAgentProfile.ONEPLUS_13,
        loadTrigger = 1L,
        progress = 10
    ),
    val screen4: ScreenRuntimeState = ScreenRuntimeState(
        url = AppConstants.META_SCREEN1_URL,
        isRunning = true,
        phase = 1,
        birthYear = 2004,
        deviceProfile = UserAgentProfile.XIAOMI_15_ULTRA,
        loadTrigger = 1L,
        progress = 10
    ),
    val logs: List<LogEntry> = emptyList(),
    val isCheckingOtp: Boolean = false,
    val autoPollOtp: Boolean = false,
    val latestOtp: String? = null,
    val lastCheckedTime: String? = null
) {
    fun screenAt(index: Int): ScreenRuntimeState = when (index) {
        2 -> screen2
        3 -> screen3
        4 -> screen4
        else -> screen1
    }

    val enabledIndices: List<Int>
        get() = (1..activeScreenCount.coerceIn(1, 4)).toList()

    val anyScreenRunning: Boolean
        get() = enabledIndices.any { screenAt(it).isRunning }

    val filteredCountries: List<Pair<Int, CountryItem>>
        get() {
            val q = countryQuery.trim()
            val qLower = q.lowercase(Locale.ROOT)
            val result = mutableListOf<Pair<Int, CountryItem>>()
            var serial = 0
            for (item in AppConstants.COUNTRIES) {
                if (q.isEmpty() ||
                    item.english.lowercase(Locale.ROOT).contains(qLower) ||
                    item.bengali.contains(q) ||
                    item.dialCode.contains(q)
                ) {
                    serial++
                    result.add(serial to item)
                }
            }
            return result
        }
}

sealed interface UiEffect {
    data class ShowToast(val message: String) : UiEffect
    data class LaunchXlsxExport(val suggestedName: String) : UiEffect
    data class CopyToClipboard(val label: String, val text: String) : UiEffect
    data class ClearAllWebViewCookies(val inactiveOnlyAbove: Int = 0) : UiEffect
    data class AutoSaveCompletedAccount(val screenIndex: Int) : UiEffect
    data object OpenTelegram : UiEffect
}

class MainViewModel(
    private val repository: AccountRepository,
    private val tempMailService: TempMailService = TempMailService()
) : ViewModel() {

    private data class TransientState(
        val activeScreenIndex: Int = 1,
        val activeScreenCount: Int = 4,
        val accountCountInput: String = "1",
        val activeModal: ActiveModal = ActiveModal.NONE,
        val isDrawerOpen: Boolean = false,
        val countryQuery: String = "",
        val screen1: ScreenRuntimeState = ScreenRuntimeState(
            url = AppConstants.ABOUT_BLANK,
            isRunning = false,
            phase = 1,
            birthDay = randomBirthDay(),
            birthMonth = randomBirthMonth(),
            birthYear = randomBirthYear(),
            deviceProfile = UserAgentProfile.GALAXY_S25_ULTRA,
            loadTrigger = 0L,
            progress = 0
        ),
        val screen2: ScreenRuntimeState = ScreenRuntimeState(
            url = AppConstants.ABOUT_BLANK,
            isRunning = false,
            phase = 1,
            birthDay = randomBirthDay(),
            birthMonth = randomBirthMonth(),
            birthYear = randomBirthYear(),
            deviceProfile = UserAgentProfile.CHROME_PIXEL_9_PRO,
            loadTrigger = 0L,
            progress = 0
        ),
        val screen3: ScreenRuntimeState = ScreenRuntimeState(
            url = AppConstants.ABOUT_BLANK,
            isRunning = false,
            phase = 1,
            birthDay = randomBirthDay(),
            birthMonth = randomBirthMonth(),
            birthYear = randomBirthYear(),
            deviceProfile = UserAgentProfile.ONEPLUS_13,
            loadTrigger = 0L,
            progress = 0
        ),
        val screen4: ScreenRuntimeState = ScreenRuntimeState(
            url = AppConstants.ABOUT_BLANK,
            isRunning = false,
            phase = 1,
            birthDay = randomBirthDay(),
            birthMonth = randomBirthMonth(),
            birthYear = randomBirthYear(),
            deviceProfile = UserAgentProfile.XIAOMI_15_ULTRA,
            loadTrigger = 0L,
            progress = 0
        ),
        val logs: List<LogEntry> = emptyList(),
        val isCheckingOtp: Boolean = false,
        val autoPollOtp: Boolean = false,
        val latestOtp: String? = null,
        val lastCheckedTime: String? = null
    ) {
        fun screenAt(index: Int): ScreenRuntimeState = when (index) {
            2 -> screen2
            3 -> screen3
            4 -> screen4
            else -> screen1
        }
    }

    private val transientState = MutableStateFlow(TransientState())
    private val _effects = MutableSharedFlow<UiEffect>(extraBufferCapacity = 32)
    val effects = _effects.asSharedFlow()

    private var logSequence = 0L
    private var autoPollJob: Job? = null
    private val loadingWatchdogJobs = mutableMapOf<Int, Job>()
    private val phase3LoadingRetryCount = mutableMapOf<Int, Int>()
    private val p2OtpSubmittedAtMs = mutableMapOf<Int, Long>()
    private val phase2InitialPageLoaded = mutableSetOf<Int>()
    private val phase3InitialPageLoaded = mutableSetOf<Int>()
    private val autoSavedAccountKeys = mutableSetOf<String>()
    private val lastLoggedFieldKey = mutableMapOf<String, String>()

    val uiState: StateFlow<MainUiState> = combine(
        repository.userPreferences,
        repository.savedAccounts,
        transientState
    ) { prefs, accounts, transient ->
        val savedCount = prefs.activeScreenCount.coerceIn(1, 4)
        val clampedActiveIdx = if (transient.activeScreenIndex > savedCount) 1 else transient.activeScreenIndex
        val activeState = transient.screenAt(clampedActiveIdx)
        val activeNumber = activeState.generatedNumber.ifBlank {
            (1..savedCount).firstNotNullOfOrNull { idx ->
                transient.screenAt(idx).generatedNumber.takeIf { it.isNotBlank() }
            }.orEmpty()
        }
        val activeMail = activeState.tempMailAddress.ifBlank { prefs.tempMailUser }
        val activeOtp = activeState.firstOtp.ifBlank { transient.latestOtp.orEmpty() }.ifBlank { null }
        MainUiState(
            isDarkTheme = prefs.isDarkTheme,
            selectedCountry = prefs.selectedCountry,
            generatedNumber = activeNumber,
            masterPassword = prefs.masterPassword,
            twoFaSecret = prefs.twoFaSecret,
            proxyConfig = prefs.proxyConfig,
            proxyOn = prefs.proxyOn,
            sheetFormat = prefs.sheetFormat,
            tempMailUser = activeMail,
            tempMailInboxKey = prefs.tempMailInboxKey,
            userAgentProfile = prefs.userAgentProfile,
            autoRotateUserAgent = prefs.autoRotateUserAgent,
            activeScreenIndex = clampedActiveIdx,
            activeScreenCount = savedCount,
            accountCountInput = transient.accountCountInput,
            savedAccounts = accounts,
            activeModal = transient.activeModal,
            isDrawerOpen = transient.isDrawerOpen,
            countryQuery = transient.countryQuery,
            screen1 = transient.screen1,
            screen2 = transient.screen2,
            screen3 = transient.screen3,
            screen4 = transient.screen4,
            logs = transient.logs,
            isCheckingOtp = transient.isCheckingOtp,
            autoPollOtp = transient.autoPollOtp,
            latestOtp = activeOtp,
            lastCheckedTime = transient.lastCheckedTime
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MainUiState()
    )

    init {
        viewModelScope.launch {
            val savedPrefs = repository.userPreferences.first()
            val savedCount = savedPrefs.activeScreenCount.coerceIn(1, 4)
            val trigger = System.nanoTime()
            transientState.update { state ->
                var updated = state.copy(
                    activeScreenCount = savedCount,
                    activeScreenIndex = if (state.activeScreenIndex > savedCount) 1 else state.activeScreenIndex
                )
                for (idx in SCREEN_INDICES) {
                    updated = if (idx <= savedCount) {
                        updateScreenInState(updated, idx) {
                            it.copy(
                                url = AppConstants.META_SCREEN1_URL,
                                isRunning = true,
                                loadTrigger = trigger,
                                progress = 10
                            )
                        }
                    } else {
                        updateScreenInState(updated, idx) {
                            it.copy(
                                url = AppConstants.ABOUT_BLANK,
                                isRunning = false,
                                isAutomationActive = false,
                                progress = 0
                            )
                        }
                    }
                }
                updated
            }
            appendLog(
                "SYS",
                "Raj Meta Tools ready • $savedCount Screen${if (savedCount > 1) "s" else ""} active",
                LogLevel.INFO
            )
            tempMailService.refreshDomainsIfNeeded()
        }
    }

    private fun updateScreenInState(
        state: TransientState,
        screenIndex: Int,
        transform: (ScreenRuntimeState) -> ScreenRuntimeState
    ): TransientState = when (screenIndex) {
        1 -> state.copy(screen1 = transform(state.screen1))
        2 -> state.copy(screen2 = transform(state.screen2))
        3 -> state.copy(screen3 = transform(state.screen3))
        4 -> state.copy(screen4 = transform(state.screen4))
        else -> state
    }

    private fun updateScreen(screenIndex: Int, transform: (ScreenRuntimeState) -> ScreenRuntimeState) {
        if (screenIndex !in SCREEN_INDICES) return
        transientState.update { state -> updateScreenInState(state, screenIndex, transform) }
    }

    fun setActiveScreen(screenIndex: Int) {
        val maxCount = transientState.value.activeScreenCount.coerceIn(1, 4)
        if (screenIndex !in 1..maxCount) return
        if (transientState.value.activeScreenIndex != screenIndex) {
            transientState.update { it.copy(activeScreenIndex = screenIndex) }
        }
    }

    fun selectScreenCount(count: Int) {
        val clamped = count.coerceIn(1, 4)
        if (transientState.value.activeScreenCount == clamped && uiState.value.activeScreenCount == clamped) return
        val trigger = System.nanoTime()
        transientState.update { state ->
            var updated = state.copy(
                activeScreenCount = clamped,
                activeScreenIndex = if (state.activeScreenIndex > clamped) 1 else state.activeScreenIndex
            )
            for (idx in SCREEN_INDICES) {
                if (idx > clamped) {
                    loadingWatchdogJobs.remove(idx)?.cancel()
                    updated = updateScreenInState(updated, idx) {
                        it.copy(
                            isRunning = false,
                            isAutomationActive = false,
                            waitingForOtp = false,
                            otpPollAttempts = 0,
                            progress = 0
                        )
                    }
                } else if (state.screenAt(idx).url == AppConstants.ABOUT_BLANK || state.screenAt(idx).url.isBlank()) {
                    val homeUrl = if (state.screenAt(idx).phase == 3) AppConstants.META_SCREEN2_URL else AppConstants.META_SCREEN1_URL
                    updated = updateScreenInState(updated, idx) {
                        it.copy(
                            url = homeUrl,
                            isRunning = true,
                            loadTrigger = trigger,
                            progress = 10
                        )
                    }
                }
            }
            updated
        }
        viewModelScope.launch {
            repository.setActiveScreenCount(clamped)
        }
        appendLog("LAYOUT", "Active screens saved: $clamped (S1${if (clamped > 1) "–S$clamped" else ""})", LogLevel.INFO)
        emitToast("${clamped}টি স্ক্রিন সেভ হয়েছে")
    }

    fun toggleTheme() {
        val nextDark = !uiState.value.isDarkTheme
        viewModelScope.launch {
            repository.setDarkTheme(nextDark)
        }
    }

    fun openModal(modal: ActiveModal) {
        transientState.update {
            it.copy(
                activeModal = modal,
                countryQuery = if (modal == ActiveModal.COUNTRY) "" else it.countryQuery,
                isDrawerOpen = false
            )
        }
    }

    fun closeModal() {
        transientState.update { it.copy(activeModal = ActiveModal.NONE) }
    }

    fun setDrawerOpen(open: Boolean) {
        transientState.update { it.copy(isDrawerOpen = open) }
    }

    fun updateCountryQuery(query: String) {
        transientState.update { it.copy(countryQuery = query) }
    }

    private fun generateDistinctNumbers(country: CountryItem, count: Int): List<String> {
        val used = mutableSetOf<String>()
        return List(count) {
            var candidate = country.generateRandomNumber()
            var attempts = 0
            while (candidate in used && attempts < 6) {
                candidate = country.generateRandomNumber()
                attempts++
            }
            used.add(candidate)
            candidate
        }
    }

    private fun generateDistinctMails(count: Int): List<String> {
        val used = mutableSetOf<String>()
        return List(count) {
            var candidate = tempMailService.generateRandomAddress()
            var attempts = 0
            while (candidate in used && attempts < 6) {
                candidate = tempMailService.generateRandomAddress()
                attempts++
            }
            used.add(candidate)
            candidate
        }
    }

    private fun generateDistinctProfiles(current: TransientState): List<UserAgentProfile> {
        val used = mutableSetOf<UserAgentProfile>()
        return SCREEN_INDICES.map { idx ->
            val prev = current.screenAt(idx).deviceProfile
            val picked = UserAgentProfile.randomAndroidProfile(exclude = prev, excludeSet = used)
            used.add(picked)
            picked
        }
    }

    fun selectCountry(country: String) {
        val countryItem = AppConstants.findCountry(country)
        val enabledCount = transientState.value.activeScreenCount.coerceIn(1, 4)
        val nums = if (countryItem != null) generateDistinctNumbers(countryItem, 4) else List(4) { "" }
        viewModelScope.launch {
            repository.setSelectedCountry(country)
            val trigger = System.nanoTime()
            transientState.update { state ->
                var updated = state
                for (idx in 1..enabledCount) {
                    updated = updateScreenInState(updated, idx) {
                        it.copy(generatedNumber = nums[idx - 1], autofillTrigger = trigger)
                    }
                }
                updated
            }
            closeModal()
            for (i in 0 until enabledCount) {
                appendLog("S${i + 1}", "$country number: ${nums[i]}", LogLevel.SUCCESS, nums[i])
            }
            val scopeLabel = if (enabledCount == 1) "S1" else "S1–S$enabledCount"
            emitToast("Country: $country • $scopeLabel Ready")
        }
    }

    fun regenerateRandomNumber() {
        val countryName = uiState.value.selectedCountry
        val country = AppConstants.findCountry(countryName)
        if (country == null) {
            emitToast("⚠ আগে Country নির্বাচন করুন")
            openModal(ActiveModal.COUNTRY)
            return
        }
        val activeIdx = uiState.value.activeScreenIndex
        val otherNums = SCREEN_INDICES.filter { it != activeIdx }.map { transientState.value.screenAt(it).generatedNumber }.toSet()
        var newNum = country.generateRandomNumber()
        var attempts = 0
        while (newNum in otherNums && attempts < 6) {
            newNum = country.generateRandomNumber()
            attempts++
        }
        val trigger = System.nanoTime()
        updateScreen(activeIdx) { it.copy(generatedNumber = newNum, autofillTrigger = trigger) }
        appendLog("S$activeIdx", "New number (${country.english}): $newNum", LogLevel.SUCCESS, newNum)
        emitToast("S$activeIdx Number: $newNum")
    }

    fun savePasswordAndTwoFa(password: String, twoFa: String) {
        viewModelScope.launch {
            repository.setMasterPassword(password)
            repository.setTwoFaSecret(twoFa.trim())
            val trigger = System.nanoTime()
            transientState.update { state ->
                state.copy(
                    screen1 = state.screen1.copy(autofillTrigger = trigger),
                    screen2 = state.screen2.copy(autofillTrigger = trigger),
                    screen3 = state.screen3.copy(autofillTrigger = trigger),
                    screen4 = state.screen4.copy(autofillTrigger = trigger)
                )
            }
            closeModal()
            appendLog("PASS", "Master password & 2FA updated", LogLevel.INFO)
            emitToast("পাসওয়ার্ড সেভ হয়েছে")
        }
    }

    fun toggleProxy() {
        val next = !uiState.value.proxyOn
        viewModelScope.launch {
            repository.setProxyOn(next)
            appendLog(
                "PROXY",
                if (next) "Proxy enabled (${uiState.value.proxyConfig.displayText()})" else "Proxy disabled",
                LogLevel.INFO
            )
            emitToast(if (next) "Proxy ON" else "Proxy OFF")
        }
    }

    fun saveProxyConfig(host: String, port: String, username: String, password: String) {
        val clean = ProxyConfig(
            host = host.trim(),
            port = port.trim(),
            username = username.trim(),
            password = password
        )
        val shouldAutoEnable = clean.host.isNotBlank() && !uiState.value.proxyOn
        viewModelScope.launch {
            repository.setProxyConfig(clean, autoEnable = shouldAutoEnable)
            closeModal()
            appendLog("PROXY", "Proxy saved: ${clean.displayText()}", LogLevel.SUCCESS)
            emitToast("Proxy সেভ হয়েছে")
        }
    }

    fun selectSheetFormat(format: SheetFormat) {
        viewModelScope.launch {
            repository.setSheetFormat(format)
            appendLog("SHEET", "Format changed: ${format.title}", LogLevel.INFO)
            emitToast("ফরমেট সিলেক্ট: ${format.title}")
        }
    }

    fun selectUserAgentProfile(profile: UserAgentProfile) {
        val targetScreen = uiState.value.activeScreenIndex
        viewModelScope.launch {
            repository.setUserAgentProfile(profile)
            updateScreen(targetScreen) { it.copy(deviceProfile = profile) }
            appendLog("UA", "S$targetScreen Device: ${profile.title}", LogLevel.SUCCESS)
            emitToast("S$targetScreen: ${profile.title}")
        }
    }

    fun toggleAutoRotateUserAgent() {
        val next = !uiState.value.autoRotateUserAgent
        viewModelScope.launch {
            repository.setAutoRotateUserAgent(next)
            if (next) {
                val profiles = generateDistinctProfiles(transientState.value)
                transientState.update { state ->
                    state.copy(
                        screen1 = state.screen1.copy(deviceProfile = profiles[0]),
                        screen2 = state.screen2.copy(deviceProfile = profiles[1]),
                        screen3 = state.screen3.copy(deviceProfile = profiles[2]),
                        screen4 = state.screen4.copy(deviceProfile = profiles[3])
                    )
                }
                appendLog(
                    "UA",
                    "Auto-Rotate ON • ${profiles.mapIndexed { i, p -> "S${i + 1}=${p.deviceModel}" }.joinToString(", ")}",
                    LogLevel.INFO
                )
                emitToast("Auto-Rotate Android Devices ON")
            } else {
                appendLog("UA", "Auto-Rotate OFF", LogLevel.INFO)
                emitToast("Auto-Rotate OFF")
            }
        }
    }

    fun rotateAllDeviceProfiles() {
        val profiles = generateDistinctProfiles(transientState.value)
        transientState.update { state ->
            state.copy(
                screen1 = state.screen1.copy(deviceProfile = profiles[0]),
                screen2 = state.screen2.copy(deviceProfile = profiles[1]),
                screen3 = state.screen3.copy(deviceProfile = profiles[2]),
                screen4 = state.screen4.copy(deviceProfile = profiles[3])
            )
        }
        appendLog(
            "UA",
            "Rotated devices • ${profiles.mapIndexed { i, p -> "S${i + 1}=${p.deviceModel}" }.joinToString(" | ")}",
            LogLevel.SUCCESS
        )
        emitToast("নতুন ডিভাইস প্রোফাইল সেট হয়েছে")
    }

    fun clearBrowserCookiesOnly() {
        _effects.tryEmit(UiEffect.ClearAllWebViewCookies(uiState.value.activeScreenCount.coerceIn(1, 4)))
        val trigger = System.nanoTime()
        transientState.update { state ->
            state.copy(
                screen1 = state.screen1.copy(clearSessionTrigger = trigger),
                screen2 = state.screen2.copy(clearSessionTrigger = trigger),
                screen3 = state.screen3.copy(clearSessionTrigger = trigger),
                screen4 = state.screen4.copy(clearSessionTrigger = trigger)
            )
        }
        appendLog("COOKIES", "Cleared all 4 WebView profiles, cookies & cache", LogLevel.WARN)
        emitToast("Cookies ও Cache ক্লিয়ার হয়েছে")
    }

    fun updateAccountCountInput(raw: String) {
        val digitsOnly = raw.filter { it.isDigit() }.take(2)
        transientState.update { it.copy(accountCountInput = digitsOnly) }
    }

    fun stepAccountCount(delta: Int) {
        val current = uiState.value.accountCountInput.toIntOrNull() ?: 1
        val next = (current + delta).coerceIn(1, 10)
        transientState.update { it.copy(accountCountInput = next.toString()) }
    }

    fun startAllScreens() {
        val current = uiState.value
        val country = AppConstants.findCountry(current.selectedCountry)
        if (country == null) {
            emitToast("⚠ আগে Country নির্বাচন করুন")
            openModal(ActiveModal.COUNTRY)
            return
        }

        val activeCount = current.activeScreenCount.coerceIn(1, 4)
        val parsedCount = (current.accountCountInput.toIntOrNull() ?: 1).coerceIn(1, 10)
        val inboxKey = current.tempMailInboxKey.ifBlank { AppConstants.DEFAULT_TEMPMAIL_INBOX_KEY }

        val profiles = if (current.autoRotateUserAgent) {
            generateDistinctProfiles(transientState.value)
        } else {
            SCREEN_INDICES.map { transientState.value.screenAt(it).deviceProfile }
        }

        val days = List(4) { randomBirthDay() }
        val months = List(4) { randomBirthMonth() }
        val years = List(4) { randomBirthYear() }

        lastLoggedFieldKey.clear()
        loadingWatchdogJobs.values.forEach { it.cancel() }
        loadingWatchdogJobs.clear()
        phase3LoadingRetryCount.clear()
        p2OtpSubmittedAtMs.clear()
        phase2InitialPageLoaded.clear()
        phase3InitialPageLoaded.clear()
        autoSavedAccountKeys.clear()

        viewModelScope.launch {
            withTimeoutOrNull(3_500L) {
                tempMailService.refreshDomainsIfNeeded()
            }
            val nums = generateDistinctNumbers(country, activeCount)
            val mails = generateDistinctMails(activeCount)
            val trigger = System.nanoTime()

            fun buildFreshScreen(idxZeroBased: Int): ScreenRuntimeState {
                val isEnabled = idxZeroBased < activeCount
                if (!isEnabled) {
                    return ScreenRuntimeState(
                        url = AppConstants.ABOUT_BLANK,
                        isRunning = false,
                        isAutomationActive = false,
                        phase = 1,
                        deviceProfile = profiles[idxZeroBased],
                        progress = 0
                    )
                }
                return ScreenRuntimeState(
                    url = AppConstants.META_SCREEN1_URL,
                    isRunning = true,
                    isAutomationActive = true,
                    phase = 1,
                    generatedNumber = nums[idxZeroBased],
                    tempMailAddress = mails[idxZeroBased],
                    firstOtp = "",
                    p2PasswordDone = false,
                    waitingForOtp = false,
                    otpPollAttempts = 0,
                    birthDay = days[idxZeroBased],
                    birthMonth = months[idxZeroBased],
                    birthYear = years[idxZeroBased],
                    capturedTwoFa = "",
                    s2Stage = 0,
                    deviceProfile = profiles[idxZeroBased],
                    loadTrigger = trigger,
                    autofillTrigger = trigger,
                    clearSessionTrigger = trigger,
                    progress = 10
                )
            }

            repository.setTempMailConfig(mails[0], inboxKey)
            transientState.update {
                it.copy(
                    accountCountInput = parsedCount.toString(),
                    latestOtp = null,
                    activeScreenIndex = if (it.activeScreenIndex > activeCount) 1 else it.activeScreenIndex,
                    screen1 = buildFreshScreen(0),
                    screen2 = buildFreshScreen(1),
                    screen3 = buildFreshScreen(2),
                    screen4 = buildFreshScreen(3)
                )
            }
            startAutoPollIfNeeded()
            appendLog("START", "$activeCount-Screen Phase 1 started ($parsedCount account mode)", LogLevel.SUCCESS)
            for (i in 0 until activeCount) {
                appendLog(
                    "S${i + 1}",
                    "Num=${nums[i]} • Mail=${mails[i]} • DOB=${days[i]}/${months[i]}/${years[i]}",
                    LogLevel.INFO,
                    nums[i]
                )
            }
            emitToast("${activeCount}টি স্ক্রিন চালু হয়েছে")
        }
    }

    /** Middle blue button on Screen 1..4: refreshes ONLY that screen's current phase home URL. */
    fun reloadScreen(screenIndex: Int) {
        setActiveScreen(screenIndex)
        val trigger = System.nanoTime()
        loadingWatchdogJobs.remove(screenIndex)?.cancel()
        phase3LoadingRetryCount.remove(screenIndex)
        phase2InitialPageLoaded.remove(screenIndex)
        phase3InitialPageLoaded.remove(screenIndex)
        val currentScreen = transientState.value.screenAt(screenIndex)
        val url = if (currentScreen.phase == 3) AppConstants.META_SCREEN2_URL else AppConstants.META_SCREEN1_URL
        updateScreen(screenIndex) {
            it.copy(
                url = url,
                isRunning = true,
                s2Stage = 0,
                p2PasswordDone = false,
                waitingForOtp = false,
                otpPollAttempts = 0,
                loadTrigger = trigger,
                progress = 10
            )
        }
        appendLog("S$screenIndex", "Reloaded Screen $screenIndex (Phase ${currentScreen.phase})", LogLevel.INFO)
    }

    /**
     * Right green ▶ button on Screen 1..4:
     * Resumes or starts automation right from that screen's current page without wiping the other 3 screens!
     */
    fun resumeOrStartScreen(screenIndex: Int) {
        setActiveScreen(screenIndex)
        val trigger = System.nanoTime()
        val current = uiState.value
        val country = AppConstants.findCountry(current.selectedCountry)
        val screenState = current.screenAt(screenIndex)

        var number = screenState.generatedNumber
        if (number.isBlank() && country != null) {
            val otherNums = SCREEN_INDICES.filter { it != screenIndex }.map { current.screenAt(it).generatedNumber }.toSet()
            number = country.generateRandomNumber()
            var attempts = 0
            while (number in otherNums && attempts < 6) {
                number = country.generateRandomNumber()
                attempts++
            }
        }
        val otherMails = SCREEN_INDICES.filter { it != screenIndex }.map { current.screenAt(it).tempMailAddress }.toSet()
        var mail = screenState.tempMailAddress
        if (mail.isBlank()) {
            mail = tempMailService.generateRandomAddress()
            var attempts = 0
            while (mail in otherMails && attempts < 6) {
                mail = tempMailService.generateRandomAddress()
                attempts++
            }
        }
        val birthDay = if (screenState.birthDay in 1..28) screenState.birthDay else randomBirthDay()
        val birthMonth = if (screenState.birthMonth in 1..12) screenState.birthMonth else randomBirthMonth()
        val birthYear = if (screenState.birthYear in 2000..2005) screenState.birthYear else randomBirthYear()
        val homeUrl = if (screenState.phase == 3) AppConstants.META_SCREEN2_URL else AppConstants.META_SCREEN1_URL
        val needsLoad = screenState.url == AppConstants.ABOUT_BLANK || screenState.url.isBlank()

        updateScreen(screenIndex) {
            it.copy(
                url = if (needsLoad) homeUrl else it.url,
                isRunning = true,
                isAutomationActive = true,
                generatedNumber = number,
                tempMailAddress = mail,
                birthDay = birthDay,
                birthMonth = birthMonth,
                birthYear = birthYear,
                loadTrigger = if (needsLoad) trigger else it.loadTrigger,
                resumeTrigger = trigger,
                autofillTrigger = trigger,
                progress = if (needsLoad) 10 else it.progress
            )
        }
        startAutoPollIfNeeded()
        appendLog(
            "S$screenIndex",
            "Started/Resumed P${screenState.phase} (Num=${number.ifBlank { "—" }}, Mail=$mail)",
            LogLevel.SUCCESS
        )
        emitToast("Screen $screenIndex এই জায়গা থেকেই চালু হয়েছে")
    }

    /**
     * Left red button on Screen 1..4:
     * Clears ONLY that screen's cookies, storage, and runtime data, rotates its Android device profile,
     * and IMMEDIATELY reloads that screen back to Phase 1 home page without touching the other 3 screens!
     */
    fun clearSingleScreen(screenIndex: Int) {
        setActiveScreen(screenIndex)
        val trigger = System.nanoTime()
        lastLoggedFieldKey.keys.removeAll { it.startsWith("$screenIndex:") }
        loadingWatchdogJobs.remove(screenIndex)?.cancel()
        phase3LoadingRetryCount.remove(screenIndex)
        p2OtpSubmittedAtMs.remove(screenIndex)
        phase2InitialPageLoaded.remove(screenIndex)
        phase3InitialPageLoaded.remove(screenIndex)
        autoSavedAccountKeys.removeAll { it.startsWith("$screenIndex:") }

        val current = uiState.value
        val currentProfile = current.screenAt(screenIndex).deviceProfile
        val otherProfiles = SCREEN_INDICES.filter { it != screenIndex }.map { current.screenAt(it).deviceProfile }.toSet()
        val nextProfile = if (current.autoRotateUserAgent) {
            UserAgentProfile.randomAndroidProfile(exclude = currentProfile, excludeSet = otherProfiles)
        } else {
            currentProfile
        }

        val remainingOtp = SCREEN_INDICES
            .filter { it != screenIndex }
            .firstNotNullOfOrNull { idx -> transientState.value.screenAt(idx).firstOtp.takeIf { it.isNotBlank() } }
        transientState.update { state ->
            updateScreenInState(state.copy(latestOtp = remainingOtp), screenIndex) {
                ScreenRuntimeState(
                    url = AppConstants.META_SCREEN1_URL,
                    isRunning = true,
                    isAutomationActive = false,
                    phase = 1,
                    generatedNumber = "",
                    tempMailAddress = "",
                    firstOtp = "",
                    p2PasswordDone = false,
                    waitingForOtp = false,
                    otpPollAttempts = 0,
                    birthDay = randomBirthDay(),
                    birthMonth = randomBirthMonth(),
                    birthYear = randomBirthYear(),
                    capturedTwoFa = "",
                    s2Stage = 0,
                    deviceProfile = nextProfile,
                    loadTrigger = trigger,
                    clearSessionTrigger = trigger,
                    progress = 10
                )
            }
        }
        appendLog(
            "S$screenIndex",
            "Cleared ONLY S$screenIndex data & reloaded Phase 1 (${nextProfile.deviceModel})",
            LogLevel.WARN
        )
        emitToast("Screen $screenIndex ক্লিয়ার হয়ে রিলোড হয়েছে")
    }

    /** Top Clear All button: deletes ALL 4 screens' data & cookies, clears logs, and reloads all 4 home screens. */
    fun clearAllScreens() {
        val trigger = System.nanoTime()
        autoPollJob?.cancel()
        autoPollJob = null
        lastLoggedFieldKey.clear()
        loadingWatchdogJobs.values.forEach { it.cancel() }
        loadingWatchdogJobs.clear()
        phase3LoadingRetryCount.clear()
        p2OtpSubmittedAtMs.clear()
        phase2InitialPageLoaded.clear()
        phase3InitialPageLoaded.clear()
        autoSavedAccountKeys.clear()
        val current = uiState.value
        val activeCount = current.activeScreenCount.coerceIn(1, 4)
        _effects.tryEmit(UiEffect.ClearAllWebViewCookies(activeCount))
        val profiles = if (current.autoRotateUserAgent) {
            generateDistinctProfiles(transientState.value)
        } else {
            SCREEN_INDICES.map { current.screenAt(it).deviceProfile }
        }

        fun clearedState(idxZeroBased: Int, profile: UserAgentProfile): ScreenRuntimeState {
            val isEnabled = idxZeroBased < activeCount
            return ScreenRuntimeState(
                url = if (isEnabled) AppConstants.META_SCREEN1_URL else AppConstants.ABOUT_BLANK,
                isRunning = isEnabled,
                isAutomationActive = false,
                phase = 1,
                generatedNumber = "",
                tempMailAddress = "",
                firstOtp = "",
                p2PasswordDone = false,
                waitingForOtp = false,
                otpPollAttempts = 0,
                birthDay = randomBirthDay(),
                birthMonth = randomBirthMonth(),
                birthYear = randomBirthYear(),
                capturedTwoFa = "",
                s2Stage = 0,
                deviceProfile = profile,
                loadTrigger = trigger,
                clearSessionTrigger = trigger,
                progress = if (isEnabled) 10 else 0
            )
        }

        transientState.update {
            it.copy(
                accountCountInput = "1",
                logs = emptyList(),
                autoPollOtp = false,
                latestOtp = null,
                screen1 = clearedState(0, profiles[0]),
                screen2 = clearedState(1, profiles[1]),
                screen3 = clearedState(2, profiles[2]),
                screen4 = clearedState(3, profiles[3])
            )
        }
        appendLog("RESET", "Cleared S1–S4 & Logs • Reloaded active Phase 1 screens", LogLevel.INFO)
        emitToast("সব ডাটা ক্লিয়ার করে হোমস্ক্রিন রিলোড হয়েছে")
    }

    fun updateScreenProgress(screenIndex: Int, progress: Int) {
        if (screenIndex !in SCREEN_INDICES) return
        updateScreen(screenIndex) { it.copy(progress = progress) }
        val sState = transientState.value.screenAt(screenIndex)
        val p2OtpSubmitted = sState.phase == 2 && p2OtpSubmittedAtMs.containsKey(screenIndex)
        val hasP2OtpPending = p2OtpSubmitted && sState.firstOtp.isNotBlank()
        if (progress >= 95 || !sState.isRunning || (!sState.isAutomationActive && !hasP2OtpPending)) {
            if (!hasP2OtpPending) {
                loadingWatchdogJobs.remove(screenIndex)?.cancel()
            }
            if (progress >= 95 && sState.phase == 3) {
                phase3LoadingRetryCount[screenIndex] = 0
            }
            return
        }

        val watchPhase2Otp = hasP2OtpPending
        val watchPhase2Load = sState.phase == 2 && screenIndex !in phase2InitialPageLoaded && !p2OtpSubmitted && !sState.waitingForOtp && !sState.p2PasswordDone && progress in 10..25
        val watchPhase3Load = sState.phase == 3 && sState.s2Stage == 0 && screenIndex !in phase3InitialPageLoaded && progress in 10..90
        if (watchPhase2Otp) {
            startPhase2OtpConfirmWatchdog(screenIndex, forceRestart = false)
            return
        }
        if (watchPhase2Load) {
            if (loadingWatchdogJobs[screenIndex]?.isActive != true) {
                startPhase2InitialLoadWatchdog(screenIndex)
            }
            return
        }
        if (watchPhase3Load) {
            if (loadingWatchdogJobs[screenIndex]?.isActive != true) {
                loadingWatchdogJobs[screenIndex] = viewModelScope.launch {
                    delay(15_000L)
                    val latest = transientState.value.screenAt(screenIndex)
                    if (screenIndex in phase3InitialPageLoaded || !latest.isRunning || latest.progress >= 95) return@launch
                    if (latest.phase == 3 && latest.s2Stage == 0) {
                        val retries = phase3LoadingRetryCount[screenIndex] ?: 0
                        if (retries < 2) {
                            phase3LoadingRetryCount[screenIndex] = retries + 1
                            phase3InitialPageLoaded.remove(screenIndex)
                            val trigger = System.nanoTime()
                            appendLog(
                                "S$screenIndex",
                                "Phase 3 loading stuck at ${latest.progress}% -> Clear Data & reload (${retries + 1}/2)",
                                LogLevel.WARN
                            )
                            updateScreen(screenIndex) {
                                it.copy(
                                    url = AppConstants.META_SCREEN2_URL,
                                    isRunning = true,
                                    isAutomationActive = true,
                                    s2Stage = 0,
                                    p2PasswordDone = false,
                                    clearSessionTrigger = trigger,
                                    loadTrigger = trigger,
                                    autofillTrigger = trigger,
                                    progress = 10
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    private fun startPhase2InitialLoadWatchdog(screenIndex: Int) {
        loadingWatchdogJobs.remove(screenIndex)?.cancel()
        loadingWatchdogJobs[screenIndex] = viewModelScope.launch {
            delay(14_000L)
            val latest = transientState.value.screenAt(screenIndex)
            if (screenIndex in phase2InitialPageLoaded ||
                !latest.isRunning || latest.phase != 2 || latest.waitingForOtp || latest.p2PasswordDone || latest.progress >= 95
            ) {
                return@launch
            }
            val trigger = System.nanoTime()
            appendLog(
                "S$screenIndex",
                "Phase 2 page load stuck (${latest.progress}%) -> Reloading Phase 2",
                LogLevel.WARN
            )
            updateScreen(screenIndex) {
                it.copy(
                    url = AppConstants.META_SCREEN1_URL,
                    isRunning = true,
                    isAutomationActive = true,
                    loadTrigger = trigger,
                    autofillTrigger = trigger,
                    progress = 10
                )
            }
        }
    }

    private fun startPhase2OtpConfirmWatchdog(screenIndex: Int, forceRestart: Boolean = false) {
        if (!forceRestart && loadingWatchdogJobs[screenIndex]?.isActive == true) return
        loadingWatchdogJobs.remove(screenIndex)?.cancel()
        loadingWatchdogJobs[screenIndex] = viewModelScope.launch {
            delay(5_000L)
            val latest = transientState.value.screenAt(screenIndex)
            if (!latest.isRunning || latest.phase != 2 || latest.firstOtp.isBlank()) return@launch
            if (p2OtpSubmittedAtMs.containsKey(screenIndex)) {
                lastLoggedFieldKey["$screenIndex:p2_done"] = latest.tempMailAddress.ifBlank { "done" }
                appendLog(
                    "S$screenIndex",
                    "Phase 2 OTP confirmed (5s) -> Clear Web & starting Phase 3",
                    LogLevel.SUCCESS
                )
                transitionToPhase3WithClearData(screenIndex)
            }
        }
    }

    private fun transitionToPhase3WithClearData(screenIndex: Int) {
        val currentScreen = transientState.value.screenAt(screenIndex)
        if (currentScreen.phase >= 3) return
        loadingWatchdogJobs.remove(screenIndex)?.cancel()
        phase3LoadingRetryCount[screenIndex] = 0
        p2OtpSubmittedAtMs.remove(screenIndex)
        phase2InitialPageLoaded.remove(screenIndex)
        phase3InitialPageLoaded.remove(screenIndex)
        autoSavedAccountKeys.removeAll { it.startsWith("$screenIndex:") }
        val trigger = System.nanoTime()
        clearTransitionalLogKeys(screenIndex)
        updateScreen(screenIndex) {
            it.copy(
                url = AppConstants.META_SCREEN2_URL,
                isRunning = true,
                isAutomationActive = true,
                phase = 3,
                s2Stage = 0,
                p2PasswordDone = false,
                waitingForOtp = false,
                otpPollAttempts = 0,
                clearSessionTrigger = trigger,
                loadTrigger = trigger,
                autofillTrigger = trigger,
                progress = 10
            )
        }
        emitToast("S$screenIndex ক্লিয়ার ডাটা হয়ে ৩য় ধাপ শুরু হয়েছে")
    }

    fun onWebPageLoaded(screenIndex: Int, url: String) {
        val shortUrl = url.substringBefore("?").take(44)
        appendLog("S$screenIndex", "Loaded: $shortUrl", LogLevel.INFO)
        val cur = transientState.value.screenAt(screenIndex)
        if (cur.phase == 2 && !p2OtpSubmittedAtMs.containsKey(screenIndex)) {
            phase2InitialPageLoaded.add(screenIndex)
            loadingWatchdogJobs.remove(screenIndex)?.cancel()
        } else if (cur.phase == 3 && url != AppConstants.ABOUT_BLANK) {
            phase3InitialPageLoaded.add(screenIndex)
            loadingWatchdogJobs.remove(screenIndex)?.cancel()
        }
    }

    fun onWebFieldFilled(screenIndex: Int, fieldType: String, value: String) {
        if (screenIndex !in SCREEN_INDICES) return
        val dedupeKey = "$screenIndex:$fieldType"
        if (lastLoggedFieldKey[dedupeKey] == value) return
        lastLoggedFieldKey[dedupeKey] = value
        val label = when (fieldType) {
            "number" -> "Number saved & filled: $value"
            "birthday" -> "Birthday set: $value"
            "email" -> "TempMail filled: $value"
            "password" -> "Password autofilled"
            "p2_password_done" -> "Password submitted"
            "p2_wait_otp" -> "Waiting for OTP on $value..."
            "p2_otp_submitted" -> "Phase 2 OTP Continue clicked -> Clear Web in 5s"
            "p2_otp_error" -> "OTP error on confirm -> waiting for valid code"
            "otp" -> "First OTP filled: $value"
            "totp" -> "2FA 6-digit code generated & filled: $value"
            "click" -> "Auto clicked: $value"
            "pause" -> "Automation paused: $value"
            "s1_done", "p1_done" -> "Phase 1 OTP box ready -> Clear Web, Phase 2 & OTP check started"
            "s1_wait_oops" -> "Oops! error on OTP send -> Waiting for loading bar before Clear Web"
            "p1_oops_clear" -> "Loading bar finished after Oops! -> Clear Web & restarting Phase 1"
            "p2_oops_retry" -> "Phase 2 Oops! -> Clear Web & retrying login/OTP confirm"
            "p2_account_not_created" -> "Phase 2 landed on DOB/Create Password (account not created) -> Clear Web & restarting Phase 1"
            "p2_done" -> "Phase 2 OTP confirmed -> Clear Data & starting Phase 3"
            "s2_stage" -> "Phase 3 stage -> $value"
            "s2_done", "p3_done" -> "Phase 3 setup completed (2FA & email cleanup): $value"
            "load_error" -> "Page load error ($value) -> Reloading"
            else -> "$fieldType: $value"
        }
        val level = when (fieldType) {
            "pause", "s1_wait_oops", "p1_oops_clear", "p2_oops_retry", "p2_account_not_created", "load_error", "p2_otp_error" -> LogLevel.WARN
            "click", "birthday", "s2_stage", "p2_password_done", "p2_wait_otp", "p2_otp_submitted" -> LogLevel.INFO
            "otp", "totp" -> LogLevel.OTP
            else -> LogLevel.SUCCESS
        }
        val highlight = if (fieldType == "number" || fieldType == "email" || fieldType == "otp") value else null
        appendLog("S$screenIndex", label, level, highlight)

        when (fieldType) {
            "load_error" -> {
                val cur = transientState.value.screenAt(screenIndex)
                if (cur.isRunning && cur.url != AppConstants.ABOUT_BLANK) {
                    val trigger = System.nanoTime()
                    updateScreen(screenIndex) {
                        it.copy(loadTrigger = trigger, progress = 10)
                    }
                }
            }
            "s1_done", "p1_done" -> {
                loadingWatchdogJobs.remove(screenIndex)?.cancel()
                p2OtpSubmittedAtMs.remove(screenIndex)
                phase2InitialPageLoaded.remove(screenIndex)
                phase3InitialPageLoaded.remove(screenIndex)
                val trigger = System.nanoTime()
                clearTransitionalLogKeys(screenIndex)
                updateScreen(screenIndex) {
                    it.copy(
                        url = AppConstants.META_SCREEN1_URL,
                        isRunning = true,
                        isAutomationActive = true,
                        phase = 2,
                        s2Stage = 0,
                        p2PasswordDone = false,
                        waitingForOtp = false,
                        otpPollAttempts = 0,
                        clearSessionTrigger = trigger,
                        loadTrigger = trigger,
                        autofillTrigger = trigger,
                        progress = 10
                    )
                }
                startPhase2InitialLoadWatchdog(screenIndex)
                startAutoPollIfNeeded()
                viewModelScope.launch {
                    delay(1_200L)
                    checkOtpNow(silentIfEmpty = true)
                }
                emitToast("S$screenIndex ওয়েব ক্লিয়ার হয়ে ২য় ধাপ ও OTP চেক শুরু হয়েছে")
            }
            "p1_oops_clear" -> {
                restartScreenFreshFromPhase1(screenIndex)
            }
            "p2_account_not_created" -> {
                restartScreenFreshFromPhase1(screenIndex)
                emitToast("S$screenIndex একাউন্ট তৈরি হয়নি — নতুন করে শুরু হচ্ছে")
            }
            "p2_oops_retry" -> {
                loadingWatchdogJobs.remove(screenIndex)?.cancel()
                p2OtpSubmittedAtMs.remove(screenIndex)
                phase2InitialPageLoaded.remove(screenIndex)
                val trigger = System.nanoTime()
                clearTransitionalLogKeys(screenIndex)
                updateScreen(screenIndex) {
                    it.copy(
                        url = AppConstants.META_SCREEN1_URL,
                        isRunning = true,
                        isAutomationActive = true,
                        phase = 2,
                        s2Stage = 0,
                        p2PasswordDone = false,
                        waitingForOtp = false,
                        clearSessionTrigger = trigger,
                        loadTrigger = trigger,
                        autofillTrigger = trigger,
                        progress = 10
                    )
                }
                emitToast("S$screenIndex Oops এর পরে ক্লিয়ার হয়ে পুনরায় চেষ্টা করছে")
            }
            "p2_password_done" -> {
                updateScreen(screenIndex) { it.copy(p2PasswordDone = true) }
            }
            "p2_wait_otp" -> {
                val cur = transientState.value.screenAt(screenIndex)
                if (cur.firstOtp.isNotBlank()) {
                    val trigger = System.nanoTime()
                    updateScreen(screenIndex) {
                        it.copy(
                            isAutomationActive = true,
                            waitingForOtp = false,
                            autofillTrigger = trigger
                        )
                    }
                } else {
                    updateScreen(screenIndex) { it.copy(isAutomationActive = false, waitingForOtp = true) }
                    startAutoPollIfNeeded()
                    viewModelScope.launch {
                        checkOtpNow(silentIfEmpty = true)
                    }
                }
            }
            "p2_otp_submitted" -> {
                p2OtpSubmittedAtMs[screenIndex] = System.currentTimeMillis()
                startPhase2OtpConfirmWatchdog(screenIndex, forceRestart = true)
            }
            "p2_otp_error" -> {
                p2OtpSubmittedAtMs.remove(screenIndex)
                loadingWatchdogJobs.remove(screenIndex)?.cancel()
            }
            "otp" -> {
                val cur = transientState.value.screenAt(screenIndex)
                if (cur.phase == 2) {
                    p2OtpSubmittedAtMs.putIfAbsent(screenIndex, System.currentTimeMillis())
                    startPhase2OtpConfirmWatchdog(screenIndex, forceRestart = false)
                }
            }
            "p2_done" -> {
                transitionToPhase3WithClearData(screenIndex)
            }
            "s2_stage" -> {
                val nextStage = value.toIntOrNull()
                if (nextStage != null) {
                    updateScreen(screenIndex) { it.copy(s2Stage = nextStage) }
                }
            }
            "s2_done", "p3_done" -> {
                updateScreen(screenIndex) { it.copy(isAutomationActive = false, s2Stage = 5) }
                _effects.tryEmit(UiEffect.AutoSaveCompletedAccount(screenIndex))
            }
        }
    }

    private fun clearTransitionalLogKeys(screenIndex: Int) {
        val prefix = "$screenIndex:"
        lastLoggedFieldKey.keys.removeAll { key ->
            key == "${prefix}click" ||
                key == "${prefix}email" ||
                key == "${prefix}password" ||
                key == "${prefix}p2_password_done" ||
                key == "${prefix}p2_wait_otp" ||
                key == "${prefix}p2_otp_submitted" ||
                key == "${prefix}p2_otp_error" ||
                key == "${prefix}otp" ||
                key == "${prefix}s1_done" ||
                key == "${prefix}p1_done" ||
                key == "${prefix}s1_wait_oops" ||
                key == "${prefix}p1_oops_clear" ||
                key == "${prefix}p2_account_not_created" ||
                key == "${prefix}p2_oops_retry" ||
                key == "${prefix}p2_done" ||
                key == "${prefix}load_error"
        }
    }

    fun onTwoFaDetected(screenIndex: Int, secret: String) {
        if (screenIndex !in SCREEN_INDICES) return
        val clean = secret.trim().uppercase(Locale.ROOT)
        if (clean.isBlank()) return
        val existingScreenSecret = transientState.value.screenAt(screenIndex).capturedTwoFa
        if (clean == existingScreenSecret) return

        updateScreen(screenIndex) { it.copy(capturedTwoFa = clean) }
        viewModelScope.launch {
            repository.setTwoFaSecret(clean)
            appendLog("S$screenIndex", "2FA Secret captured: $clean", LogLevel.OTP, clean)
            emitToast("S$screenIndex 2FA Key ক্যাপচার হয়েছে")
        }
    }

    fun generateNewTempMail() {
        val targetScreen = uiState.value.activeScreenIndex
        val otherMails = SCREEN_INDICES.filter { it != targetScreen }.map { transientState.value.screenAt(it).tempMailAddress }.toSet()
        var newAddress = tempMailService.generateRandomAddress()
        var attempts = 0
        while (newAddress in otherMails && attempts < 6) {
            newAddress = tempMailService.generateRandomAddress()
            attempts++
        }
        val key = uiState.value.tempMailInboxKey.ifBlank { AppConstants.DEFAULT_TEMPMAIL_INBOX_KEY }
        viewModelScope.launch {
            repository.setTempMailConfig(newAddress, key)
            val trigger = System.nanoTime()
            transientState.update { state ->
                updateScreenInState(
                    state.copy(latestOtp = null),
                    targetScreen
                ) {
                    it.copy(
                        tempMailAddress = newAddress,
                        firstOtp = "",
                        otpPollAttempts = 0,
                        autofillTrigger = trigger
                    )
                }
            }
            appendLog("MAIL", "S$targetScreen New TempMail: $newAddress", LogLevel.SUCCESS, newAddress)
            emitToast("S$targetScreen Mail: $newAddress")
        }
    }

    fun saveTempMailConfig(email: String, inboxKey: String) {
        val targetScreen = uiState.value.activeScreenIndex
        val cleanEmail = email.trim().ifBlank { AppConstants.DEFAULT_TEMPMAIL_USER }
        val cleanKey = inboxKey.trim().ifBlank { AppConstants.DEFAULT_TEMPMAIL_INBOX_KEY }
        viewModelScope.launch {
            repository.setTempMailConfig(cleanEmail, cleanKey)
            closeModal()
            val trigger = System.nanoTime()
            updateScreen(targetScreen) {
                it.copy(
                    tempMailAddress = cleanEmail,
                    autofillTrigger = trigger
                )
            }
            appendLog("MAIL", "S$targetScreen TempMail updated: $cleanEmail", LogLevel.INFO, cleanEmail)
            emitToast("S$targetScreen TempMail সেভ হয়েছে")
        }
    }

    fun checkOtpNow(silentIfEmpty: Boolean = false) {
        if (transientState.value.isCheckingOtp) return
        val current = uiState.value
        val activeIdx = current.activeScreenIndex

        viewModelScope.launch {
            transientState.update { it.copy(isCheckingOtp = true) }
            try {
                val enabledCount = current.activeScreenCount.coerceIn(1, 4)
                val screensToCheck = if (silentIfEmpty) {
                    (1..enabledCount).filter { idx ->
                        val s = transientState.value.screenAt(idx)
                        s.tempMailAddress.isNotBlank() && s.firstOtp.isBlank() && s.isRunning && s.phase >= 2
                    }
                } else {
                    val primaryEmail = current.screenAt(activeIdx).tempMailAddress.ifBlank { current.tempMailUser }
                    buildList {
                        if (primaryEmail.isNotBlank()) add(activeIdx)
                        for (idx in 1..enabledCount) {
                            if (idx == activeIdx) continue
                            val s = current.screenAt(idx)
                            if (s.tempMailAddress.isNotBlank() && s.firstOtp.isBlank()) add(idx)
                        }
                    }
                }

                for (idx in screensToCheck) {
                    val sState = transientState.value.screenAt(idx)
                    val email = sState.tempMailAddress.ifBlank { current.tempMailUser }
                    val key = current.tempMailInboxKey
                    if (email.isBlank()) continue

                    if (!silentIfEmpty) {
                        appendLog("OTP", "Checking S$idx inbox: $email", LogLevel.INFO)
                    }
                    val result = tempMailService.fetchMessages(email, key)
                    val now = currentTimeText()
                    transientState.update { st -> st.copy(lastCheckedTime = now) }

                    if (!result.activeKey.isNullOrBlank() && result.activeKey != key) {
                        repository.setTempMailConfig(email, result.activeKey)
                    }

                    if (result.error != null) {
                        appendLog("OTP", "S$idx check failed (${result.error})", LogLevel.ERROR)
                        if (!silentIfEmpty && idx == activeIdx) emitToast("⚠ OTP চেক ব্যর্থ: ${result.error}")
                        if (silentIfEmpty && sState.waitingForOtp) {
                            handleOtpWaitAttempt(idx)
                        }
                        continue
                    }

                    if (result.messages.isEmpty()) {
                        if (!silentIfEmpty && idx == activeIdx) {
                            appendLog("OTP", "S$idx inbox empty (HTTP ${result.rawStatus})", LogLevel.WARN)
                            emitToast("S$idx-এ এখনো কোনো মেইল আসেনি")
                        }
                        if (silentIfEmpty && sState.waitingForOtp) {
                            handleOtpWaitAttempt(idx)
                        }
                    } else {
                        val otp = result.latestOtp
                        val first = result.messages.first()
                        val latestScreenState = transientState.value.screenAt(idx)
                        if (otp != null) {
                            // Never overwrite the FIRST OTP once locked for this account!
                            val lockedOtp = latestScreenState.firstOtp.ifBlank { otp }
                            val alreadyHadOtp = latestScreenState.firstOtp.isNotBlank()
                            val trigger = System.nanoTime()

                            if (!alreadyHadOtp) {
                                val wasPausedWaitingOtp = latestScreenState.phase == 2 && !latestScreenState.isAutomationActive
                                transientState.update { state ->
                                    updateScreenInState(
                                        state.copy(latestOtp = lockedOtp),
                                        idx
                                    ) { baseScreen ->
                                        baseScreen.copy(
                                            firstOtp = lockedOtp,
                                            waitingForOtp = false,
                                            otpPollAttempts = 0,
                                            isAutomationActive = if (wasPausedWaitingOtp) true else baseScreen.isAutomationActive,
                                            resumeTrigger = if (wasPausedWaitingOtp) trigger else baseScreen.resumeTrigger,
                                            autofillTrigger = trigger
                                        )
                                    }
                                }
                                if (latestScreenState.phase == 2 && p2OtpSubmittedAtMs.containsKey(idx)) {
                                    startPhase2OtpConfirmWatchdog(idx, forceRestart = false)
                                }
                                appendLog(
                                    source = "OTP",
                                    message = "S$idx First OTP: $lockedOtp (${first.subject})",
                                    level = LogLevel.OTP,
                                    highlightValue = lockedOtp
                                )
                                emitToast("S$idx OTP পাওয়া গেছে: $lockedOtp")
                            } else if (!silentIfEmpty && idx == activeIdx) {
                                appendLog(
                                    source = "OTP",
                                    message = "S$idx keeping original OTP: $lockedOtp",
                                    level = LogLevel.INFO,
                                    highlightValue = lockedOtp
                                )
                            }
                        } else {
                            if (!silentIfEmpty && idx == activeIdx) {
                                appendLog(
                                    source = "MAIL",
                                    message = "S$idx: ${result.messages.size} msg(s) • ${first.subject}: ${first.body.take(80)}",
                                    level = LogLevel.SUCCESS
                                )
                                emitToast("${result.messages.size} টি মেইল পাওয়া গেছে")
                            }
                            if (silentIfEmpty && sState.waitingForOtp) {
                                handleOtpWaitAttempt(idx)
                            }
                        }
                    }
                }
            } finally {
                transientState.update { it.copy(isCheckingOtp = false) }
            }
        }
    }

    private fun handleOtpWaitAttempt(screenIndex: Int) {
        val currentScreen = transientState.value.screenAt(screenIndex)
        if (currentScreen.phase != 2 || !currentScreen.waitingForOtp || currentScreen.firstOtp.isNotBlank()) return
        val nextAttempts = currentScreen.otpPollAttempts + 1
        if (nextAttempts >= MAX_OTP_POLL_ATTEMPTS) {
            restartScreenFreshFromPhase1(screenIndex)
        } else {
            updateScreen(screenIndex) { it.copy(otpPollAttempts = nextAttempts) }
            appendLog(
                "OTP",
                "S$screenIndex OTP check $nextAttempts/$MAX_OTP_POLL_ATTEMPTS (no code yet)",
                LogLevel.INFO
            )
        }
    }

    private fun restartScreenFreshFromPhase1(screenIndex: Int) {
        val current = uiState.value
        val country = AppConstants.findCountry(current.selectedCountry) ?: return
        val otherNums = SCREEN_INDICES.filter { it != screenIndex }.map { current.screenAt(it).generatedNumber }.toSet()
        val otherMails = SCREEN_INDICES.filter { it != screenIndex }.map { current.screenAt(it).tempMailAddress }.toSet()
        val otherProfiles = SCREEN_INDICES.filter { it != screenIndex }.map { current.screenAt(it).deviceProfile }.toSet()
        val currentScreen = current.screenAt(screenIndex)

        var newNum = country.generateRandomNumber()
        var numTry = 0
        while (newNum in otherNums && numTry < 6) {
            newNum = country.generateRandomNumber()
            numTry++
        }
        var newMail = tempMailService.generateRandomAddress()
        var mailTry = 0
        while (newMail in otherMails && mailTry < 6) {
            newMail = tempMailService.generateRandomAddress()
            mailTry++
        }
        val nextProfile = if (current.autoRotateUserAgent) {
            UserAgentProfile.randomAndroidProfile(exclude = currentScreen.deviceProfile, excludeSet = otherProfiles)
        } else {
            currentScreen.deviceProfile
        }

        val trigger = System.nanoTime()
        lastLoggedFieldKey.keys.removeAll { it.startsWith("$screenIndex:") }
        loadingWatchdogJobs.remove(screenIndex)?.cancel()
        phase3LoadingRetryCount.remove(screenIndex)
        p2OtpSubmittedAtMs.remove(screenIndex)
        phase2InitialPageLoaded.remove(screenIndex)
        phase3InitialPageLoaded.remove(screenIndex)
        autoSavedAccountKeys.removeAll { it.startsWith("$screenIndex:") }

        val remainingOtp = SCREEN_INDICES
            .filter { it != screenIndex }
            .firstNotNullOfOrNull { idx -> transientState.value.screenAt(idx).firstOtp.takeIf { it.isNotBlank() } }
        transientState.update { state ->
            updateScreenInState(state.copy(latestOtp = remainingOtp), screenIndex) {
                ScreenRuntimeState(
                    url = AppConstants.META_SCREEN1_URL,
                    isRunning = true,
                    isAutomationActive = true,
                    phase = 1,
                    generatedNumber = newNum,
                    tempMailAddress = newMail,
                    firstOtp = "",
                    p2PasswordDone = false,
                    waitingForOtp = false,
                    otpPollAttempts = 0,
                    birthDay = randomBirthDay(),
                    birthMonth = randomBirthMonth(),
                    birthYear = randomBirthYear(),
                    capturedTwoFa = "",
                    s2Stage = 0,
                    deviceProfile = nextProfile,
                    loadTrigger = trigger,
                    autofillTrigger = trigger,
                    clearSessionTrigger = trigger,
                    progress = 10
                )
            }
        }
        appendLog(
            "OTP",
            "S$screenIndex OTP not received after $MAX_OTP_POLL_ATTEMPTS checks — Clear Web & restarted ONLY S$screenIndex ($newNum • $newMail)",
            LogLevel.WARN
        )
        emitToast("S$screenIndex OTP না আসায় নতুন করে শুরু হয়েছে")
    }

    private fun startAutoPollIfNeeded() {
        if (autoPollJob?.isActive == true && transientState.value.autoPollOtp) return
        transientState.update { it.copy(autoPollOtp = true) }
        autoPollJob?.cancel()
        appendLog("OTP", "Auto OTP polling active for S1–S4 (every 4s)", LogLevel.INFO)
        autoPollJob = viewModelScope.launch {
            while (isActive) {
                checkOtpNow(silentIfEmpty = true)
                delay(4_000L)
            }
        }
    }

    fun toggleAutoPollOtp() {
        val next = !uiState.value.autoPollOtp
        transientState.update { it.copy(autoPollOtp = next) }
        autoPollJob?.cancel()
        if (next) {
            appendLog("OTP", "Auto OTP polling started (every 4s)", LogLevel.INFO)
            autoPollJob = viewModelScope.launch {
                while (isActive) {
                    checkOtpNow(silentIfEmpty = true)
                    delay(4_000L)
                }
            }
        } else {
            appendLog("OTP", "Auto OTP polling stopped", LogLevel.INFO)
        }
    }

    fun clearLogs() {
        lastLoggedFieldKey.clear()
        transientState.update { it.copy(logs = emptyList(), latestOtp = null) }
    }

    fun copyText(label: String, value: String) {
        _effects.tryEmit(UiEffect.CopyToClipboard(label, value))
        emitToast("$label কপি হয়েছে")
    }

    fun saveCurrentAccount(cookieCollector: (Int) -> String) {
        val current = uiState.value
        val countryName = current.selectedCountry
        if (countryName.isNullOrBlank()) {
            emitToast("⚠ আগে Country নির্বাচন করুন")
            openModal(ActiveModal.COUNTRY)
            return
        }

        val targetScreen = current.activeScreenIndex
        val screenState = current.screenAt(targetScreen)
        var activeNumber = screenState.generatedNumber
        if (activeNumber.isBlank()) {
            activeNumber = AppConstants.findCountry(countryName)?.generateRandomNumber().orEmpty()
            updateScreen(targetScreen) { it.copy(generatedNumber = activeNumber) }
        }

        val capturedCookies = cookieCollector(targetScreen)
        val twoFa = screenState.capturedTwoFa.ifBlank { current.twoFaSecret }.ifBlank { "—" }
        val accountEmail = screenState.tempMailAddress.ifBlank { current.tempMailUser }
        val nowText = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date())

        val entity = SavedAccountEntity(
            country = countryName,
            number = activeNumber,
            password = current.masterPassword,
            cookies = capturedCookies.ifBlank { "—" },
            twoFa = twoFa,
            email = accountEmail,
            proxy = current.proxyConfig.displayText(),
            savedAt = nowText,
            format = current.sheetFormat.storageKey
        )

        viewModelScope.launch {
            repository.saveAccount(entity)
            val newCount = current.savedAccounts.size + 1
            appendLog(
                source = "SAVE",
                message = "Saved #$newCount from S$targetScreen ($activeNumber • $accountEmail)",
                level = LogLevel.SUCCESS
            )
            emitToast("💾 S$targetScreen একাউন্ট সেভ হয়েছে (#$newCount)")
        }
    }

    fun autoSaveCompletedAccount(screenIndex: Int, cookieCollector: (Int) -> String) {
        if (screenIndex !in SCREEN_INDICES) return
        val current = uiState.value
        val screenState = current.screenAt(screenIndex)
        val countryName = current.selectedCountry.orEmpty().ifBlank { "Global" }
        val activeNumber = screenState.generatedNumber.ifBlank {
            AppConstants.findCountry(current.selectedCountry)?.generateRandomNumber().orEmpty()
        }
        val accountEmail = screenState.tempMailAddress.ifBlank { current.tempMailUser }
        val dedupeKey = "$screenIndex:$activeNumber:$accountEmail"
        if (!autoSavedAccountKeys.add(dedupeKey)) return

        val capturedCookies = cookieCollector(screenIndex)
        val twoFa = screenState.capturedTwoFa.ifBlank { current.twoFaSecret }.ifBlank { "—" }
        val password = current.masterPassword
        val nowText = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date())

        val entity = SavedAccountEntity(
            country = countryName,
            number = activeNumber,
            password = password,
            cookies = capturedCookies.ifBlank { "—" },
            twoFa = twoFa,
            email = accountEmail,
            proxy = current.proxyConfig.displayText(),
            savedAt = nowText,
            format = current.sheetFormat.storageKey
        )

        val copyPayload = listOf(activeNumber, password, twoFa)
            .filter { it.isNotBlank() && it != "—" }
            .joinToString(" | ")
        if (copyPayload.isNotBlank()) {
            _effects.tryEmit(UiEffect.CopyToClipboard("Account S$screenIndex", copyPayload))
        }

        viewModelScope.launch {
            repository.saveAccount(entity)
            val newCount = current.savedAccounts.size + 1
            appendLog(
                source = "SAVE",
                message = "Auto-saved #$newCount & copied S$screenIndex ($activeNumber | 2FA: $twoFa)",
                level = LogLevel.SUCCESS,
                highlightValue = copyPayload.ifBlank { null }
            )
            emitToast("💾 S$screenIndex সেভ ও কপি হয়েছে (#$newCount)")
        }
    }

    fun deleteAccount(id: Long) {
        viewModelScope.launch {
            repository.deleteAccount(id)
        }
    }

    fun clearAllSavedAccounts() {
        if (uiState.value.savedAccounts.isEmpty()) return
        viewModelScope.launch {
            repository.clearAllAccounts()
            appendLog("VIEW", "Cleared all saved accounts", LogLevel.WARN)
            emitToast("সব একাউন্ট মুছে ফেলা হয়েছে")
        }
    }

    fun requestDownload() {
        if (uiState.value.savedAccounts.isEmpty()) {
            emitToast("⚠ ডাউনলোড করার মতো কোনো একাউন্ট নেই")
            return
        }
        _effects.tryEmit(UiEffect.LaunchXlsxExport(XlsxExporter.suggestedXlsxFileName()))
    }

    fun openTelegram() {
        setDrawerOpen(false)
        _effects.tryEmit(UiEffect.OpenTelegram)
    }

    fun notifyExportSuccess() {
        appendLog("EXPORT", "XLSX exported (${uiState.value.sheetFormat.title})", LogLevel.SUCCESS)
        emitToast("⬇ XLSX ডাউনলোড সম্পন্ন হয়েছে")
    }

    fun notifyExportError(reason: String) {
        appendLog("EXPORT", "Export error: $reason", LogLevel.ERROR)
        emitToast("⚠ এক্সপোর্ট ব্যর্থ হয়েছে: $reason")
    }

    private fun appendLog(
        source: String,
        message: String,
        level: LogLevel,
        highlightValue: String? = null
    ) {
        val entry = LogEntry(
            id = ++logSequence,
            timestamp = currentTimeText(),
            source = source,
            message = message,
            level = level,
            highlightValue = highlightValue
        )
        transientState.update { state ->
            val updated = (listOf(entry) + state.logs).take(160)
            state.copy(logs = updated)
        }
    }

    private fun currentTimeText(): String =
        SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())

    private fun emitToast(msg: String) {
        _effects.tryEmit(UiEffect.ShowToast(msg))
    }

    override fun onCleared() {
        autoPollJob?.cancel()
        loadingWatchdogJobs.values.forEach { it.cancel() }
        loadingWatchdogJobs.clear()
        super.onCleared()
    }

    companion object {
        val SCREEN_INDICES = listOf(1, 2, 3, 4)
        const val MAX_OTP_POLL_ATTEMPTS = 10
        fun randomBirthDay(): Int = Random.nextInt(1, 29)
        fun randomBirthMonth(): Int = Random.nextInt(1, 13)
        fun randomBirthYear(): Int = Random.nextInt(2000, 2006)
    }

    class Factory(private val repository: AccountRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(repository) as T
        }
    }
}
