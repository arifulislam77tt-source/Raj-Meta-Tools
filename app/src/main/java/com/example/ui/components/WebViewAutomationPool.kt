package com.example.ui.components

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.HttpAuthHandler
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.webkit.Profile
import androidx.webkit.ProfileStore
import androidx.webkit.ProxyConfig as WebKitProxyConfig
import androidx.webkit.ProxyController
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.example.data.AppConstants
import com.example.data.ProxyConfig
import com.example.data.UserAgentProfile
import com.example.ui.ScreenRuntimeState
import com.example.util.TotpGenerator
import org.json.JSONObject
import java.util.concurrent.Executor
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.roundToInt

data class AutofillPayload(
    val number: String,
    val recoveryNumber: String,
    val birthDay: Int,
    val birthMonth: Int,
    val birthYear: Int,
    val email: String,
    val password: String,
    val latestOtp: String,
    val twoFaSecret: String = "",
    val phase: Int = 1,
    val s2Stage: Int = 0,
    val p2PasswordDone: Boolean = false,
    val isAutomationActive: Boolean,
    val deviceProfile: UserAgentProfile
)

class ScaledWebViewContainer(
    context: Context,
    initialWebView: WebView
) : FrameLayout(context) {
    var webView: WebView? = initialWebView
        private set

    private var lastContainerWidthPx: Int = 0
    private var lastContainerHeightPx: Int = 0
    private var lastDensity: Float = 0f

    init {
        clipChildren = true
        clipToPadding = true
        setBackgroundColor(AndroidColor.parseColor("#0B0F18"))
        addView(initialWebView)
    }

    fun detachAndDestroyCurrentWebView(clearLegacyCache: Boolean = false) {
        val old = webView
        webView = null
        removeAllViews()
        if (old != null) {
            runCatching {
                old.stopLoading()
                old.onPause()
                old.clearHistory()
                old.clearFormData()
                if (clearLegacyCache) {
                    old.clearCache(true)
                }
                old.removeJavascriptInterface("RajBridge")
                old.destroy()
            }
        }
    }

    fun attachWebView(newWebView: WebView) {
        if (webView !== newWebView) {
            detachAndDestroyCurrentWebView(clearLegacyCache = false)
            webView = newWebView
            addView(newWebView)
        }
        if (lastContainerWidthPx > 0 && lastContainerHeightPx > 0 && lastDensity > 0f) {
            updateViewportDimensions(lastContainerWidthPx, lastContainerHeightPx, lastDensity)
        }
        runCatching { newWebView.onResume() }
        requestLayout()
        invalidate()
    }

    fun updateViewportDimensions(containerWidthPx: Int, containerHeightPx: Int, density: Float) {
        if (containerWidthPx <= 0 || containerHeightPx <= 0) return
        lastContainerWidthPx = containerWidthPx
        lastContainerHeightPx = containerHeightPx
        lastDensity = density
        val target = webView ?: return
        val virtualPhoneWidthPx = (390f * density).roundToInt()

        if (containerWidthPx >= virtualPhoneWidthPx) {
            val lp = target.layoutParams as? LayoutParams
            if (lp == null || lp.width != ViewGroup.LayoutParams.MATCH_PARENT || lp.height != ViewGroup.LayoutParams.MATCH_PARENT) {
                target.layoutParams = LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            }
            target.pivotX = 0f
            target.pivotY = 0f
            target.scaleX = 1f
            target.scaleY = 1f
        } else {
            val scale = (containerWidthPx.toFloat() / virtualPhoneWidthPx.toFloat()).coerceIn(0.32f, 1f)
            val targetHeightPx = (containerHeightPx.toFloat() / scale).roundToInt()
            val lp = target.layoutParams as? LayoutParams
            if (lp == null || lp.width != virtualPhoneWidthPx || lp.height != targetHeightPx) {
                target.layoutParams = LayoutParams(virtualPhoneWidthPx, targetHeightPx)
            }
            target.pivotX = 0f
            target.pivotY = 0f
            target.scaleX = scale
            target.scaleY = scale
        }
    }
}

class WebViewPool(private val hostContext: Context) {
    private data class ScreenCallbacks(
        val onProgress: (Int) -> Unit,
        val onPageLoaded: (Int, String) -> Unit,
        val onFieldFilled: (Int, String, String) -> Unit,
        val onTwoFaDetected: (Int, String) -> Unit
    )

    private val containers = mutableMapOf<Int, ScaledWebViewContainer>()
    private val screenCallbacks = mutableMapOf<Int, ScreenCallbacks>()
    private val clearEpochs = mutableMapOf<Int, Long>()
    private val profileEpochs = mutableMapOf<Int, Long>()
    private val lastLoadTriggers = mutableMapOf<Int, Long>()
    private val lastResumeTriggers = mutableMapOf<Int, Long>()
    private val lastFillTriggers = mutableMapOf<Int, Long>()
    private val lastClearTriggers = mutableMapOf<Int, Long>()
    private val payloads = mutableMapOf<Int, AutofillPayload>()
    private val activeProfiles = mutableMapOf<Int, UserAgentProfile>()
    private var currentProxyKey: String = ""
    private var currentProxyConfig: ProxyConfig = ProxyConfig()
    private var currentProxyEnabled: Boolean = false

    private val installedWebViewVersion: String? by lazy {
        runCatching { WebViewCompat.getCurrentWebViewPackage(hostContext)?.versionName }.getOrNull()
    }

    private class RajJsBridge(
        private val screenIndex: Int,
        private val onFieldFilled: (Int, String, String) -> Unit,
        private val onTwoFaDetected: (Int, String) -> Unit
    ) {
        private val mainHandler = Handler(Looper.getMainLooper())

        @JavascriptInterface
        fun onFieldFilled(fieldType: String, value: String) {
            mainHandler.post {
                onFieldFilled(screenIndex, fieldType, value)
            }
        }

        @JavascriptInterface
        fun onTwoFaDetected(secret: String) {
            val cleaned = TotpGenerator.extractBase32Secret(secret) ?: secret
            mainHandler.post {
                onTwoFaDetected(screenIndex, cleaned)
            }
        }

        @JavascriptInterface
        fun generateTotpCode(secret: String): String {
            return TotpGenerator.generateCode(secret)
        }
    }

    private fun createDarkAwareContext(base: Context): Context {
        val config = Configuration(base.resources.configuration)
        config.uiMode =
            (config.uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or Configuration.UI_MODE_NIGHT_YES
        return base.createConfigurationContext(config)
    }

    private fun profileNameFor(screenIndex: Int): String {
        val epoch = profileEpochs.getOrPut(screenIndex) { 1L }
        return "raj_screen_${screenIndex}_$epoch"
    }

    private fun getIsolatedProfile(screenIndex: Int): Profile? {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) return null
        return runCatching {
            ProfileStore.getInstance().getOrCreateProfile(profileNameFor(screenIndex))
        }.getOrNull()
    }

    fun getCookiesForScreen(screenIndex: Int): String {
        val manager = getIsolatedProfile(screenIndex)?.cookieManager
            ?: runCatching { CookieManager.getInstance() }.getOrNull()
            ?: return ""
        val urls = listOf(
            "https://auth.meta.com",
            "https://accountscenter.meta.com",
            "https://www.meta.com",
            "https://www.meta.ai",
            "https://muse.ai"
        )
        val merged = linkedMapOf<String, String>()
        for (url in urls) {
            val raw = runCatching { manager.getCookie(url) }.getOrNull().orEmpty()
            raw.split(";").forEach { part ->
                val trimmed = part.trim()
                val eqIndex = trimmed.indexOf('=')
                if (eqIndex > 0) {
                    val name = trimmed.substring(0, eqIndex).trim()
                    val value = trimmed.substring(eqIndex + 1).trim()
                    if (name.isNotEmpty()) merged[name] = value
                }
            }
        }
        return merged.entries.joinToString("; ") { "${it.key}=${it.value}" }
    }

    private fun abortAndBlankWebView(webView: WebView, loadBlank: Boolean = false) {
        runCatching {
            webView.evaluateJavascript(
                "try{window.__rajClearingStorage=true;clearTimeout(window.__rajRetryTimer);clearTimeout(window.__rajAutoTimer);clearInterval(window.__rajHeartbeat);window.__rajData={active:false};localStorage.clear();sessionStorage.clear();}catch(e){}",
                null
            )
        }
        runCatching {
            webView.stopLoading()
            if (loadBlank) {
                webView.loadUrl(AppConstants.ABOUT_BLANK)
            }
            webView.clearHistory()
            webView.clearFormData()
        }
    }

    private fun defaultProfileFor(screenIndex: Int): UserAgentProfile = when (screenIndex) {
        1 -> UserAgentProfile.GALAXY_S25_ULTRA
        2 -> UserAgentProfile.CHROME_PIXEL_9_PRO
        3 -> UserAgentProfile.ONEPLUS_13
        else -> UserAgentProfile.XIAOMI_15_ULTRA
    }

    fun clearAllIsolatedProfiles(inactiveOnlyAbove: Int = 0) {
        val multiProfileSupported = WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)
        for (idx in 1..4) {
            if (inactiveOnlyAbove > 0 && idx <= inactiveOnlyAbove) continue
            clearScreenProfileStorage(idx)
        }
        if (multiProfileSupported) {
            val activeNames = (1..4).map { profileNameFor(it) }.toSet()
            runCatching {
                val store = ProfileStore.getInstance()
                store.allProfileNames.forEach { name ->
                    if (name.startsWith("raj_screen_") && name !in activeNames) {
                        runCatching { store.deleteProfile(name) }
                    }
                }
            }
        }
        runCatching {
            val cm = CookieManager.getInstance()
            cm.removeAllCookies { runCatching { cm.flush() } }
            WebStorage.getInstance().deleteAllData()
        }
    }

    private fun deleteStaleProfileLater(oldProfileName: String, mainHandler: Handler) {
        val cleanup = Runnable {
            runCatching { ProfileStore.getInstance().deleteProfile(oldProfileName) }
        }
        mainHandler.postDelayed(cleanup, 300L)
        mainHandler.postDelayed(cleanup, 1800L)
    }

    private fun clearScreenProfileStorage(screenIndex: Int, onCleared: ((WebView) -> Unit)? = null) {
        val multiProfileSupported = WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)
        val oldProfileName = profileNameFor(screenIndex)
        val oldProfile = if (multiProfileSupported) {
            runCatching { ProfileStore.getInstance().getOrCreateProfile(oldProfileName) }.getOrNull()
        } else {
            null
        }
        val oldCookieMgr = oldProfile?.cookieManager ?: runCatching { CookieManager.getInstance() }.getOrNull()

        val container = containers[screenIndex]
        val oldWebView = container?.webView
        if (oldWebView != null) {
            abortAndBlankWebView(oldWebView, loadBlank = false)
            container.detachAndDestroyCurrentWebView(clearLegacyCache = !multiProfileSupported)
        }

        if (multiProfileSupported) {
            profileEpochs[screenIndex] = (profileEpochs[screenIndex] ?: 1L) + 1L
        }

        runCatching {
            oldProfile?.webStorage?.deleteAllData()
            WebStorage.getInstance().deleteAllData()
        }

        val mainHandler = Handler(Looper.getMainLooper())
        if (multiProfileSupported) {
            if (oldCookieMgr != null) {
                runCatching {
                    oldCookieMgr.removeAllCookies {
                        runCatching { oldCookieMgr.flush() }
                    }
                }
            }
            deleteStaleProfileLater(oldProfileName, mainHandler)

            if (onCleared != null) {
                clearEpochs[screenIndex] = System.nanoTime()
                val targetProfile = activeProfiles[screenIndex] ?: defaultProfileFor(screenIndex)
                val targetContainer = containers[screenIndex]
                val freshWebView = if (targetContainer != null) {
                    createConfiguredWebView(screenIndex, targetProfile).also { fresh ->
                        targetContainer.attachWebView(fresh)
                    }
                } else {
                    ensureContainerWebView(screenIndex)
                }
                onCleared.invoke(freshWebView)
            }
            return
        }

        if (onCleared == null) {
            if (oldCookieMgr != null) {
                runCatching {
                    oldCookieMgr.removeAllCookies { runCatching { oldCookieMgr.flush() } }
                }
            }
            return
        }

        val clearEpoch = System.nanoTime()
        clearEpochs[screenIndex] = clearEpoch
        val invoked = AtomicBoolean(false)
        val fireOnce = Runnable {
            if (clearEpochs[screenIndex] != clearEpoch) return@Runnable
            if (invoked.compareAndSet(false, true)) {
                val targetProfile = activeProfiles[screenIndex] ?: defaultProfileFor(screenIndex)
                val targetContainer = containers[screenIndex]
                val freshWebView = if (targetContainer != null) {
                    createConfiguredWebView(screenIndex, targetProfile).also { fresh ->
                        targetContainer.attachWebView(fresh)
                    }
                } else {
                    ensureContainerWebView(screenIndex)
                }
                onCleared.invoke(freshWebView)
            }
        }

        mainHandler.postDelayed(fireOnce, 350L)

        if (oldCookieMgr != null) {
            runCatching {
                oldCookieMgr.removeAllCookies {
                    runCatching { oldCookieMgr.flush() }
                    mainHandler.post(fireOnce)
                }
            }.onFailure {
                mainHandler.post(fireOnce)
            }
        } else {
            mainHandler.post(fireOnce)
        }
    }

    fun syncProxy(proxyOn: Boolean, config: ProxyConfig) {
        currentProxyEnabled = proxyOn
        currentProxyConfig = config
        val nextKey = if (proxyOn && config.host.isNotBlank()) {
            "${config.host}:${config.port}"
        } else {
            "OFF"
        }
        if (nextKey == currentProxyKey) return
        currentProxyKey = nextKey

        if (!WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)) return
        val executor = Executor { runnable -> runnable.run() }
        if (proxyOn && config.host.isNotBlank()) {
            val rule = if (config.port.isNotBlank()) {
                "${config.host}:${config.port}"
            } else {
                config.host
            }
            val proxyRule = if (rule.contains("://")) rule else "http://$rule"
            runCatching {
                val webKitProxy = WebKitProxyConfig.Builder()
                    .addProxyRule(proxyRule)
                    .build()
                ProxyController.getInstance().setProxyOverride(webKitProxy, executor) {}
            }
        } else {
            runCatching {
                ProxyController.getInstance().clearProxyOverride(executor) {}
            }
        }
    }

    private fun loadUrlWithDarkHeaders(webView: WebView, url: String) {
        if (url == AppConstants.ABOUT_BLANK) {
            webView.stopLoading()
            webView.loadUrl(AppConstants.ABOUT_BLANK)
        } else {
            webView.loadUrl(
                url,
                mapOf(
                    "Sec-CH-Prefers-Color-Scheme" to "dark",
                    "Accept-Language" to "en-US,en;q=0.9"
                )
            )
        }
    }

    @SuppressLint("SetJavaScriptEnabled", "JavascriptInterface")
    private fun createConfiguredWebView(
        screenIndex: Int,
        initialProfile: UserAgentProfile
    ): WebView {
        val themedContext = createDarkAwareContext(hostContext)
        return WebView(themedContext).apply {
            val webViewInstance = this
            setBackgroundColor(AndroidColor.parseColor("#121212"))

            if (WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) {
                runCatching {
                    WebViewCompat.setProfile(webViewInstance, profileNameFor(screenIndex))
                }
            }

            settings.apply {
                userAgentString = initialProfile.buildMatchedUserAgent(installedWebViewVersion)
                javaScriptEnabled = true
                domStorageEnabled = true
                @Suppress("DEPRECATION")
                databaseEnabled = true
                javaScriptCanOpenWindowsAutomatically = true
                setSupportMultipleWindows(false)
                useWideViewPort = true
                loadWithOverviewMode = true
                layoutAlgorithm = WebSettings.LayoutAlgorithm.TEXT_AUTOSIZING
                textZoom = 100
                builtInZoomControls = true
                displayZoomControls = false
                setSupportZoom(true)
                cacheMode = WebSettings.LOAD_DEFAULT
                mediaPlaybackRequiresUserGesture = false
                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    safeBrowsingEnabled = true
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    offscreenPreRaster = true
                }
                if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
                    WebSettingsCompat.setAlgorithmicDarkeningAllowed(this, true)
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    isAlgorithmicDarkeningAllowed = true
                }
                if (WebViewFeature.isFeatureSupported(WebViewFeature.FORCE_DARK)) {
                    @Suppress("DEPRECATION")
                    WebSettingsCompat.setForceDark(this, WebSettingsCompat.FORCE_DARK_ON)
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    @Suppress("DEPRECATION")
                    forceDark = WebSettings.FORCE_DARK_ON
                }
                if (WebViewFeature.isFeatureSupported(WebViewFeature.FORCE_DARK_STRATEGY)) {
                    @Suppress("DEPRECATION")
                    WebSettingsCompat.setForceDarkStrategy(
                        this,
                        WebSettingsCompat.DARK_STRATEGY_PREFER_WEB_THEME_OVER_USER_AGENT_DARKENING
                    )
                }
                if (WebViewFeature.isFeatureSupported(WebViewFeature.REQUESTED_WITH_HEADER_ALLOW_LIST)) {
                    @Suppress("DEPRECATION")
                    runCatching {
                        WebSettingsCompat.setRequestedWithHeaderOriginAllowList(this, emptySet())
                    }
                }
            }

            val cookieMgr = getIsolatedProfile(screenIndex)?.cookieManager
                ?: CookieManager.getInstance()
            cookieMgr.apply {
                setAcceptCookie(true)
                setAcceptThirdPartyCookies(webViewInstance, true)
            }

            if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
                runCatching {
                    WebViewCompat.addDocumentStartJavaScript(
                        webViewInstance,
                        buildDocumentStartScript(initialProfile),
                        setOf("*")
                    )
                }
            }

            addJavascriptInterface(
                RajJsBridge(
                    screenIndex = screenIndex,
                    onFieldFilled = { idx, fieldType, value ->
                        screenCallbacks[idx]?.onFieldFilled?.invoke(idx, fieldType, value)
                    },
                    onTwoFaDetected = { idx, secret ->
                        screenCallbacks[idx]?.onTwoFaDetected?.invoke(idx, secret)
                    }
                ),
                "RajBridge"
            )

            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?
                ): Boolean {
                    val scheme = request?.url?.scheme?.lowercase() ?: return false
                    return scheme != "http" && scheme != "https" && scheme != "about"
                }

                override fun onReceivedHttpAuthRequest(
                    view: WebView?,
                    handler: HttpAuthHandler?,
                    host: String?,
                    realm: String?
                ) {
                    if (currentProxyEnabled && currentProxyConfig.username.isNotBlank()) {
                        handler?.proceed(
                            currentProxyConfig.username,
                            currentProxyConfig.password
                        )
                    } else {
                        super.onReceivedHttpAuthRequest(view, handler, host, realm)
                    }
                }

                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                    super.onPageStarted(view, url, favicon)
                    if (containers[screenIndex]?.webView !== view) return
                    if (view != null && !url.isNullOrBlank() && url != AppConstants.ABOUT_BLANK) {
                        val profile = activeProfiles[screenIndex] ?: initialProfile
                        view.evaluateJavascript(buildDocumentStartScript(profile), null)
                    }
                }

                override fun onPageCommitVisible(view: WebView?, url: String?) {
                    super.onPageCommitVisible(view, url)
                    if (containers[screenIndex]?.webView !== view) return
                    if (view != null && !url.isNullOrBlank() && url != AppConstants.ABOUT_BLANK) {
                        val profile = activeProfiles[screenIndex] ?: initialProfile
                        view.evaluateJavascript(buildDocumentStartScript(profile), null)
                    }
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    if (containers[screenIndex]?.webView !== view) return
                    if (view != null && !url.isNullOrBlank() && url != AppConstants.ABOUT_BLANK) {
                        val profile = activeProfiles[screenIndex] ?: initialProfile
                        view.evaluateJavascript(buildDocumentStartScript(profile), null)
                        val payload = payloads[screenIndex]
                        if (payload != null) {
                            injectAutofillAndAutomation(view, screenIndex, payload, forceImmediate = false)
                        }
                        screenCallbacks[screenIndex]?.onPageLoaded?.invoke(screenIndex, url)
                    }
                }

                override fun onReceivedError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    error: WebResourceError?
                ) {
                    super.onReceivedError(view, request, error)
                    if (containers[screenIndex]?.webView !== view) return
                    val reqUrl = request?.url?.toString()
                    if (request?.isForMainFrame == true && !reqUrl.isNullOrBlank() && reqUrl != AppConstants.ABOUT_BLANK) {
                        val desc = error?.description?.toString()?.take(40) ?: "load_error"
                        screenCallbacks[screenIndex]?.onFieldFilled?.invoke(screenIndex, "load_error", desc)
                    }
                }

                override fun doUpdateVisitedHistory(
                    view: WebView?,
                    url: String?,
                    isReload: Boolean
                ) {
                    super.doUpdateVisitedHistory(view, url, isReload)
                    if (containers[screenIndex]?.webView !== view) return
                    if (view != null && !url.isNullOrBlank() && url != AppConstants.ABOUT_BLANK) {
                        view.postDelayed({
                            if (containers[screenIndex]?.webView !== view) return@postDelayed
                            payloads[screenIndex]?.let { payload ->
                                injectAutofillAndAutomation(view, screenIndex, payload, forceImmediate = false)
                            }
                        }, 200L)
                    }
                }
            }

            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    if (containers[screenIndex]?.webView !== view) return
                    screenCallbacks[screenIndex]?.onProgress?.invoke(newProgress)
                    view?.evaluateJavascript(
                        "try{window.__rajWebProgress=$newProgress;}catch(e){}",
                        null
                    )
                }
            }
        }
    }

    private fun ensureContainerWebView(screenIndex: Int): WebView {
        val profile = activeProfiles[screenIndex] ?: defaultProfileFor(screenIndex)
        val existingContainer = containers[screenIndex]
        if (existingContainer != null) {
            val current = existingContainer.webView
            if (current != null) return current
            return createConfiguredWebView(screenIndex, profile).also {
                existingContainer.attachWebView(it)
            }
        }
        val themedContext = createDarkAwareContext(hostContext)
        val fresh = createConfiguredWebView(screenIndex, profile)
        containers[screenIndex] = ScaledWebViewContainer(themedContext, fresh)
        return fresh
    }

    fun getOrCreateContainer(
        screenIndex: Int,
        onProgress: (Int) -> Unit,
        onPageLoaded: (Int, String) -> Unit,
        onFieldFilled: (Int, String, String) -> Unit,
        onTwoFaDetected: (Int, String) -> Unit
    ): ScaledWebViewContainer {
        screenCallbacks[screenIndex] = ScreenCallbacks(
            onProgress = onProgress,
            onPageLoaded = onPageLoaded,
            onFieldFilled = onFieldFilled,
            onTwoFaDetected = onTwoFaDetected
        )
        return containers.getOrPut(screenIndex) {
            val themedContext = createDarkAwareContext(hostContext)
            val initialProfile = activeProfiles[screenIndex] ?: defaultProfileFor(screenIndex)
            val webView = createConfiguredWebView(screenIndex, initialProfile)
            ScaledWebViewContainer(themedContext, webView)
        }
    }

    fun syncState(
        screenIndex: Int,
        state: ScreenRuntimeState,
        payload: AutofillPayload,
        onProgress: (Int) -> Unit,
        onPageLoaded: (Int, String) -> Unit,
        onFieldFilled: (Int, String, String) -> Unit,
        onTwoFaDetected: (Int, String) -> Unit
    ) {
        payloads[screenIndex] = payload
        val prevProfile = activeProfiles[screenIndex]
        val profileChanged = prevProfile != null && prevProfile != state.deviceProfile
        activeProfiles[screenIndex] = state.deviceProfile
        screenCallbacks[screenIndex] = ScreenCallbacks(
            onProgress = onProgress,
            onPageLoaded = onPageLoaded,
            onFieldFilled = onFieldFilled,
            onTwoFaDetected = onTwoFaDetected
        )

        val prevClear = lastClearTriggers[screenIndex]
        val clearTriggered = if (prevClear == null) state.clearSessionTrigger > 0L else prevClear != state.clearSessionTrigger
        lastClearTriggers[screenIndex] = state.clearSessionTrigger

        val prevLoad = lastLoadTriggers[screenIndex]
        val loadTriggered = prevLoad != state.loadTrigger
        if (loadTriggered) {
            lastLoadTriggers[screenIndex] = state.loadTrigger
        }

        val prevResume = lastResumeTriggers[screenIndex]
        val resumeTriggered = prevResume != null && prevResume != state.resumeTrigger
        lastResumeTriggers[screenIndex] = state.resumeTrigger

        val prevFill = lastFillTriggers[screenIndex]
        val fillTriggered = prevFill != state.autofillTrigger
        lastFillTriggers[screenIndex] = state.autofillTrigger

        if (state.url == AppConstants.ABOUT_BLANK && !state.isRunning) {
            if (clearTriggered) {
                clearScreenProfileStorage(screenIndex, onCleared = null)
            }
            return
        }

        if (clearTriggered) {
            if (state.url != AppConstants.ABOUT_BLANK) {
                clearScreenProfileStorage(screenIndex) { freshWebView ->
                    loadUrlWithDarkHeaders(freshWebView, state.url)
                }
            } else {
                clearScreenProfileStorage(screenIndex, onCleared = null)
            }
            return
        }

        val container = getOrCreateContainer(
            screenIndex = screenIndex,
            onProgress = onProgress,
            onPageLoaded = onPageLoaded,
            onFieldFilled = onFieldFilled,
            onTwoFaDetected = onTwoFaDetected
        )
        val webView = ensureContainerWebView(screenIndex)

        val matchedUa = state.deviceProfile.buildMatchedUserAgent(installedWebViewVersion)
        if (profileChanged || webView.settings.userAgentString != matchedUa) {
            webView.settings.userAgentString = matchedUa
            webView.evaluateJavascript(buildDocumentStartScript(state.deviceProfile), null)
        }

        if (loadTriggered) {
            runCatching { webView.stopLoading() }
            loadUrlWithDarkHeaders(webView, state.url)
        } else if (profileChanged && state.url != AppConstants.ABOUT_BLANK) {
            webView.reload()
        }

        if ((resumeTriggered || fillTriggered) && !loadTriggered && state.url != AppConstants.ABOUT_BLANK) {
            injectAutofillAndAutomation(
                webView = webView,
                screenIndex = screenIndex,
                payload = payload,
                forceImmediate = resumeTriggered
            )
        }
    }

    private fun buildDocumentStartScript(profile: UserAgentProfile): String {
        val modelJson = JSONObject.quote(profile.deviceModel)
        val osVerJson = JSONObject.quote(profile.androidVersion)
        val chromeMajorJson = JSONObject.quote(profile.matchedChromeMajor(installedWebViewVersion))
        val hw = profile.hardwareConcurrency
        val mem = profile.deviceMemoryGb
        val isAndroid = profile.isMobileAndroid
        return """
            (function() {
              try {
                window.__rajDevice = {
                  model: $modelJson,
                  osVersion: $osVerJson,
                  chromeMajor: $chromeMajorJson,
                  hw: $hw,
                  mem: $mem,
                  isAndroid: $isAndroid
                };

                try {
                  Object.defineProperty(navigator, 'webdriver', { get: function() { return undefined; }, configurable: true });
                } catch (e) {}

                try {
                  Object.defineProperty(navigator, 'hardwareConcurrency', { get: function() { return window.__rajDevice.hw; }, configurable: true });
                  Object.defineProperty(navigator, 'deviceMemory', { get: function() { return window.__rajDevice.mem; }, configurable: true });
                  Object.defineProperty(navigator, 'languages', { get: function() { return ['en-US', 'en']; }, configurable: true });
                  Object.defineProperty(navigator, 'vendor', { get: function() { return window.__rajDevice.isAndroid ? 'Google Inc.' : 'Apple Computer, Inc.'; }, configurable: true });
                  if (window.__rajDevice.isAndroid) {
                    Object.defineProperty(navigator, 'platform', { get: function() { return 'Linux armv8l'; }, configurable: true });
                    Object.defineProperty(navigator, 'maxTouchPoints', { get: function() { return 5; }, configurable: true });
                  }
                } catch (e) {}

                if (window.__rajDevice.isAndroid) {
                  if (!window.chrome) { window.chrome = { runtime: {}, app: {} }; }
                  try {
                    if (!navigator.connection) {
                      Object.defineProperty(navigator, 'connection', {
                        get: function() { return { effectiveType: '4g', rtt: 50, downlink: 10, saveData: false }; },
                        configurable: true
                      });
                    }
                  } catch (e) {}
                  try {
                    var uaDataObj = {
                      brands: [
                        { brand: 'Google Chrome', version: window.__rajDevice.chromeMajor },
                        { brand: 'Chromium', version: window.__rajDevice.chromeMajor },
                        { brand: 'Not_A Brand', version: '24' }
                      ],
                      mobile: true,
                      platform: 'Android',
                      getHighEntropyValues: function(hints) {
                        var dev = window.__rajDevice;
                        return Promise.resolve({
                          architecture: 'arm',
                          bitness: '64',
                          brands: uaDataObj.brands,
                          mobile: true,
                          model: dev.model,
                          platform: 'Android',
                          platformVersion: dev.osVersion,
                          uaFullVersion: dev.chromeMajor + '.0.0.0'
                        });
                      },
                      toJSON: function() {
                        return { brands: uaDataObj.brands, mobile: true, platform: 'Android' };
                      }
                    };
                    Object.defineProperty(navigator, 'userAgentData', { get: function() { return uaDataObj; }, configurable: true });
                  } catch (e) {}
                }

                // Signal dark preference cleanly to JS matchMedia AND Meta CSS theme classes
                // (Notice: DO NOT inject <meta name="color-scheme" content="dark">, otherwise Chromium skips Algorithmic Darkening when Meta uses light-mode CSS!)
                if (window.matchMedia && !window.__rajDarkPatched) {
                  window.__rajDarkPatched = true;
                  var origMatch = window.matchMedia.bind(window);
                  window.matchMedia = function(q) {
                    if (typeof q === 'string' && q.indexOf('prefers-color-scheme') !== -1) {
                      var isDarkQ = q.indexOf('dark') !== -1;
                      return {
                        matches: isDarkQ,
                        media: q,
                        onchange: null,
                        addListener: function() {},
                        removeListener: function() {},
                        addEventListener: function() {},
                        removeEventListener: function() {},
                        dispatchEvent: function() { return false; }
                      };
                    }
                    return origMatch(q);
                  };
                }

                function applyOfficialMetaDarkClass() {
                  var root = document.documentElement;
                  if (!root) return;
                  if (root.classList.contains('__fb-light-mode')) {
                    root.classList.remove('__fb-light-mode');
                    root.classList.add('__fb-dark-mode');
                  }
                }
                function parseRgbLum(bg) {
                  if (!bg || bg === 'transparent' || bg === 'rgba(0, 0, 0, 0)') return null;
                  var m = bg.match(/rgba?\((\d+),\s*(\d+),\s*(\d+)/);
                  if (!m) return null;
                  return (0.299 * Number(m[1]) + 0.587 * Number(m[2]) + 0.114 * Number(m[3]));
                }
                function ensureCohesiveDarkTheme() {
                  applyOfficialMetaDarkClass();
                  if (!document.body || !document.head) return;
                  var lum = parseRgbLum(getComputedStyle(document.body).backgroundColor);
                  if (lum === null) {
                    var firstWrap = document.body.firstElementChild;
                    if (firstWrap) lum = parseRgbLum(getComputedStyle(firstWrap).backgroundColor);
                  }
                  if (lum !== null && lum < 120) {
                    document.documentElement.classList.remove('__rajInvertFallback');
                    return;
                  }
                  if (lum !== null && lum > 175) {
                    if (!document.getElementById('__rajDarkFallback')) {
                      var st = document.createElement('style');
                      st.id = '__rajDarkFallback';
                      st.textContent =
                        'html.__rajInvertFallback { filter: invert(0.92) hue-rotate(180deg); background: #121212 !important; }' +
                        'html.__rajInvertFallback img, html.__rajInvertFallback video, html.__rajInvertFallback picture, html.__rajInvertFallback canvas, html.__rajInvertFallback svg { filter: invert(1) hue-rotate(180deg); }';
                      document.head.appendChild(st);
                    }
                    document.documentElement.classList.add('__rajInvertFallback');
                  }
                }
                applyOfficialMetaDarkClass();
                if (!window.__rajClassObserver && document.documentElement) {
                  window.__rajClassObserver = new MutationObserver(ensureCohesiveDarkTheme);
                  window.__rajClassObserver.observe(document.documentElement, { attributes: true, attributeFilter: ['class'] });
                }
                setTimeout(ensureCohesiveDarkTheme, 350);
                setTimeout(ensureCohesiveDarkTheme, 1200);
              } catch (e) {}
            })();
        """.trimIndent()
    }

    private fun injectAutofillAndAutomation(
        webView: WebView,
        screenIndex: Int,
        payload: AutofillPayload,
        forceImmediate: Boolean
    ) {
        val numberJson = JSONObject.quote(payload.number)
        val recoveryNumberJson = JSONObject.quote(payload.recoveryNumber.ifBlank { payload.number })
        val emailJson = JSONObject.quote(payload.email)
        val passJson = JSONObject.quote(payload.password)
        val otpJson = JSONObject.quote(payload.latestOtp)
        val twoFaJson = JSONObject.quote(payload.twoFaSecret)
        val deviceModelJson = JSONObject.quote(payload.deviceProfile.deviceModel)
        val birthDay = payload.birthDay
        val birthMonth = payload.birthMonth
        val birthYear = payload.birthYear
        val phase = payload.phase
        val s2Stage = payload.s2Stage
        val p2PasswordDone = payload.p2PasswordDone
        val activeFlag = payload.isAutomationActive

        val js = """
            (function() {
              try {
                window.__rajData = {
                  screenIndex: $screenIndex,
                  number: $numberJson,
                  recoveryNumber: $recoveryNumberJson,
                  birthDay: $birthDay,
                  birthMonth: $birthMonth,
                  birthYear: $birthYear,
                  email: $emailJson,
                  password: $passJson,
                  otp: $otpJson,
                  twoFaSecret: $twoFaJson,
                  phase: $phase,
                  s2Stage: $s2Stage,
                  p2PasswordDone: $p2PasswordDone,
                  deviceModel: $deviceModelJson,
                  active: $activeFlag
                };
                if (window.__rajPrevPhase && window.__rajPrevPhase !== window.__rajData.phase) {
                  window.__rajS1EmailSubmitted = false;
                  window.__rajS1EmailSubmittedTs = 0;
                  window.__rajS1OtpBoxSeenTs = 0;
                  window.__rajS1EmailSwitchClicked = false;
                  window.__rajS1OopsTs = 0;
                  window.__rajP2PasswordDone = !!window.__rajData.p2PasswordDone;
                  window.__rajP2OtpSubmitted = false;
                  window.__rajP2OtpSubmittedTs = 0;
                  window.__rajP2OtpNoPassTs = 0;
                  window.__rajP2OopsTs = 0;
                  window.__rajOtpNudgeCount = 0;
                  window.__rajP2NotNowClicked = false;
                  window.__rajS2PasswordDone = !!window.__rajData.p2PasswordDone;
                  window.__rajS2LoggedIn = false;
                  window.__rajS2PostLoginTs = 0;
                  window.__rajS2AcEnteredTs = 0;
                  window.__rajS2Stage1WaitTs = 0;
                  window.__rajS2Stage2WaitTs = 0;
                  window.__rajS2Stage3WaitTs = 0;
                  window.__rajS2Stage4WaitTs = 0;
                  window.__rajS2MenuClicks = 0;
                  window.__rajS2WaSelected = false;
                  window.__rajS2WaCodeSent = false;
                  window.__rajS2ContactPhoneSent = false;
                  window.__rajS2AuthAppClicked = false;
                  window.__rajS2KeyCopied = false;
                  window.__rajS2DeleteAddrClicked = false;
                  window.__rajS2DeleteClicked = false;
                  window.__rajS2DeletePassSubmitted = false;
                  window.__rajClickPending = false;
                  window.__rajLastClickTs = 0;
                  window.__rajLastStepSig = '';
                  window.__rajLastNavUrl = '';
                }
                window.__rajPrevPhase = window.__rajData.phase;
                if (window.__rajData.p2PasswordDone) {
                  window.__rajP2PasswordDone = true;
                  window.__rajS2PasswordDone = true;
                }
                if (window.__rajData.twoFaSecret && !window.__rajS2TotpSecret) {
                  window.__rajS2TotpSecret = window.__rajData.twoFaSecret;
                }
                if (${if (forceImmediate) "true" else "false"}) {
                  window.__rajClickPending = false;
                  window.__rajLastClickTs = 0;
                  window.__rajLastStepSig = '';
                  window.__rajLastNavUrl = '';
                }

                function setNativeValue(el, value, forceReplace) {
                  if (!el || value === undefined || value === null || value === '') return false;
                  if (el.value === value) return false;
                  if (!forceReplace && el.value && el.value.length > 0) return false;
                  try { el.focus(); } catch (e) {}
                  var lastValue = el.value || '';
                  var proto = Object.getPrototypeOf(el);
                  var desc = Object.getOwnPropertyDescriptor(proto, 'value') ||
                             Object.getOwnPropertyDescriptor(HTMLInputElement.prototype, 'value');
                  if (forceReplace && lastValue.length > 0) {
                    if (desc && desc.set) desc.set.call(el, '');
                    else el.value = '';
                    try {
                      if (el._valueTracker && typeof el._valueTracker.setValue === 'function') {
                        el._valueTracker.setValue(lastValue);
                      }
                    } catch (e) {}
                    try {
                      el.dispatchEvent(new InputEvent('input', { bubbles: true, cancelable: true, data: '', inputType: 'deleteContentBackward' }));
                    } catch (e) {
                      el.dispatchEvent(new Event('input', { bubbles: true }));
                    }
                    lastValue = '';
                  }
                  try {
                    el.dispatchEvent(new InputEvent('beforeinput', { bubbles: true, cancelable: true, data: value, inputType: 'insertText' }));
                  } catch (e) {}
                  if (desc && desc.set) {
                    desc.set.call(el, value);
                  } else {
                    el.value = value;
                  }
                  try {
                    if (el._valueTracker && typeof el._valueTracker.setValue === 'function') {
                      el._valueTracker.setValue(lastValue === value ? '' : lastValue);
                    }
                  } catch (e) {}
                  try {
                    el.dispatchEvent(new InputEvent('input', { bubbles: true, cancelable: true, data: value, inputType: 'insertText' }));
                  } catch (e) {
                    el.dispatchEvent(new Event('input', { bubbles: true }));
                  }
                  try {
                    el.dispatchEvent(new KeyboardEvent('keyup', { bubbles: true, cancelable: true, key: 'Unidentified' }));
                  } catch (e) {}
                  el.dispatchEvent(new Event('change', { bubbles: true }));
                  return true;
                }

                function dispatchClick(node) {
                  if (!node || node.disabled || node.getAttribute('aria-disabled') === 'true') return;
                  try {
                    if (node.tagName === 'A' && node.getAttribute('target') === '_blank') {
                      node.removeAttribute('target');
                    }
                  } catch (e) {}
                  try { node.scrollIntoView({ block: 'center', inline: 'center' }); } catch (e) {}
                  try { if (typeof node.focus === 'function') node.focus({ preventScroll: true }); } catch (e) {}
                  try { node.click(); } catch (e) {}
                }

                function isVisible(el) {
                  if (!el) return false;
                  var style = getComputedStyle(el);
                  if (style.display === 'none' || style.visibility === 'hidden' || style.opacity === '0') return false;
                  var r = el.getBoundingClientRect();
                  return r.width > 0 && r.height > 0;
                }

                function findClickableByText(patterns, maxLen) {
                  var limit = maxLen || 84;
                  var selectors = [
                    'button, div[role="button"], a[role="button"], a, [role="link"], label, [role="radio"], [role="menuitem"], input[type="submit"]',
                    'div[tabindex="0"], span[tabindex="0"], span[role="button"]'
                  ];
                  for (var s = 0; s < selectors.length; s++) {
                    var nodes = document.querySelectorAll(selectors[s]);
                    for (var i = 0; i < nodes.length; i++) {
                      var n = nodes[i];
                      if (!isVisible(n) || n.disabled || n.getAttribute('aria-disabled') === 'true') continue;
                      var t = (n.innerText || n.textContent || n.value || n.getAttribute('aria-label') || '').trim();
                      if (!t || t.length > limit) continue;
                      for (var p = 0; p < patterns.length; p++) {
                        if (patterns[p].test(t)) return { node: n, label: t };
                      }
                    }
                  }
                  var pointers = document.querySelectorAll('span, div[tabindex], p a');
                  for (var k = 0; k < pointers.length; k++) {
                    var pn = pointers[k];
                    if (!isVisible(pn) || pn.disabled || pn.getAttribute('aria-disabled') === 'true') continue;
                    if (getComputedStyle(pn).cursor !== 'pointer' && pn.tagName !== 'A') continue;
                    var pt = (pn.innerText || pn.textContent || '').trim();
                    if (!pt || pt.length > Math.min(limit, 64)) continue;
                    for (var p2 = 0; p2 < patterns.length; p2++) {
                      if (patterns[p2].test(pt)) return { node: pn, label: pt };
                    }
                  }
                  return null;
                }

                function isTopProgressBarActive() {
                  try {
                    if (typeof window.__rajWebProgress === 'number' && window.__rajWebProgress > 0 && window.__rajWebProgress < 95) {
                      return true;
                    }
                    var bars = document.querySelectorAll('[role="progressbar"], [aria-busy="true"]');
                    for (var i = 0; i < bars.length; i++) {
                      if (isVisible(bars[i])) return true;
                    }
                  } catch (e) {}
                  return false;
                }

                function isBusySubmitting() {
                  try {
                    var spinners = document.querySelectorAll('button [role="progressbar"], div[role="button"] [role="progressbar"], button [aria-busy="true"], div[role="button"] [aria-busy="true"]');
                    for (var i = 0; i < spinners.length; i++) {
                      if (isVisible(spinners[i])) return true;
                    }
                    var btns = document.querySelectorAll('button, div[role="button"]');
                    for (var j = 0; j < btns.length; j++) {
                      var b = btns[j];
                      if (!isVisible(b)) continue;
                      var bTxt = (b.innerText || b.textContent || '').trim();
                      var hasSvgSpinner = !!(b.querySelector && b.querySelector('svg, [role="progressbar"], span, div'));
                      if (hasSvgSpinner && !bTxt && b.offsetWidth > 120 && b.offsetHeight >= 32 && b.offsetHeight <= 68) return true;
                    }
                  } catch (e) {}
                  return false;
                }

                function findFormSubmitFallback(inputs, patterns) {
                  if (!inputs || inputs.length === 0) return null;
                  var form = inputs[0].closest ? inputs[0].closest('form') : null;
                  var scope = form || document;
                  var candidates = scope.querySelectorAll('button, div[role="button"], input[type="submit"]');
                  for (var i = 0; i < candidates.length; i++) {
                    var c = candidates[i];
                    if (!isVisible(c) || c.disabled || c.getAttribute('aria-disabled') === 'true') continue;
                    var t = (c.innerText || c.textContent || c.value || c.getAttribute('aria-label') || '').trim();
                    if (patterns) {
                      for (var p = 0; p < patterns.length; p++) {
                        if (t && patterns[p].test(t)) return { node: c, label: t };
                      }
                    }
                    if (c.type === 'submit' && (!t || !/resend|send.*again|back|cancel|edit|already have/i.test(t))) {
                      return { node: c, label: t || 'Submit' };
                    }
                  }
                  return null;
                }

                function findTopCornerMenuButton() {
                  var nodes = document.querySelectorAll('button, div[role="button"], a[role="button"], [aria-label]');
                  var best = null;
                  var bestScore = -9999;
                  var vw = window.innerWidth || 390;
                  for (var i = 0; i < nodes.length; i++) {
                    var n = nodes[i];
                    if (!isVisible(n) || n.disabled || n.getAttribute('aria-disabled') === 'true') continue;
                    var aria = (n.getAttribute('aria-label') || n.getAttribute('title') || '').trim().toLowerCase();
                    var txt = (n.innerText || n.textContent || '').trim();
                    if (aria.indexOf('close') !== -1 || aria.indexOf('dismiss') !== -1 || aria.indexOf('back') !== -1 ||
                        aria.indexOf('search') !== -1 || aria.indexOf('clear') !== -1 ||
                        txt === '✕' || txt === '✖' || txt === '×' || txt === 'X' || txt === '←' || txt === '<') {
                      continue;
                    }
                    var rect = n.getBoundingClientRect();
                    if (rect.top < 0 || rect.top > 170 || rect.width > 80 || rect.height > 80) continue;
                    var isMenuLabel = /menu|more|options|settings|navigation|drawer|profile|account|dots|overflow/i.test(aria);
                    var isMenuGlyph = txt === '⋮' || txt === '⋯' || txt === '...' || txt === '•••' || txt === '☰' || txt === '≡';
                    var hasIconSvg = !!(n.querySelector && n.querySelector('svg, img'));
                    var inCorner = rect.right > vw - 96 || rect.left < 96;
                    if (isMenuLabel || isMenuGlyph || (hasIconSvg && inCorner && txt.length <= 2)) {
                      var score = (isMenuLabel ? 200 : 0) + (isMenuGlyph ? 150 : 0) + (rect.right > vw - 96 ? 120 : 60) - rect.top;
                      if (score > bestScore) {
                        bestScore = score;
                        best = { node: n, label: aria || txt || 'Menu' };
                      }
                    }
                  }
                  return best;
                }

                function findCloseTopButton() {
                  var nodes = document.querySelectorAll('button, div[role="button"], a[role="button"], [aria-label]');
                  var best = null;
                  var bestScore = -9999;
                  for (var i = 0; i < nodes.length; i++) {
                    var n = nodes[i];
                    if (!isVisible(n)) continue;
                    var aria = (n.getAttribute('aria-label') || '').trim().toLowerCase();
                    var txt = (n.innerText || n.textContent || '').trim();
                    var isClose = aria.indexOf('close') !== -1 || aria.indexOf('dismiss') !== -1 ||
                                  txt === '✕' || txt === '✖' || txt === '×' || txt === 'X';
                    if (isClose) {
                      var rect = n.getBoundingClientRect();
                      if (rect.top < 220 && rect.width <= 76 && rect.height <= 76) {
                        var score = rect.right - rect.top * 2;
                        if (score > bestScore) {
                          bestScore = score;
                          best = n;
                        }
                      }
                    }
                  }
                  return best;
                }

                function findBackNavButton() {
                  var nodes = document.querySelectorAll('button, div[role="button"], a[role="button"], [aria-label]');
                  for (var i = 0; i < nodes.length; i++) {
                    var n = nodes[i];
                    if (!isVisible(n)) continue;
                    var aria = (n.getAttribute('aria-label') || '').trim().toLowerCase();
                    var txt = (n.innerText || n.textContent || '').trim();
                    if (aria === 'back' || aria.indexOf('go back') !== -1 || aria.indexOf('navigate up') !== -1 ||
                        aria.indexOf('previous') !== -1 || txt === '<' || txt === '←') {
                      return n;
                    }
                  }
                  for (var j = 0; j < nodes.length; j++) {
                    var b = nodes[j];
                    if (!isVisible(b)) continue;
                    var bAria = (b.getAttribute('aria-label') || '').trim().toLowerCase();
                    var bTxt = (b.innerText || b.textContent || '').trim();
                    if (bAria.indexOf('close') !== -1 || bAria.indexOf('dismiss') !== -1 || bTxt === '✕' || bTxt === '×') continue;
                    var rect = b.getBoundingClientRect();
                    if (rect.top >= 0 && rect.top < 175 && rect.left < 96 && rect.width <= 72 && rect.height <= 72 &&
                        b.querySelector && b.querySelector('svg')) {
                      return b;
                    }
                  }
                  return null;
                }

                function extractSetupKey(text) {
                  if (!text) return null;
                  var grouped = text.match(/\b(?:[A-Za-z2-7]{4}[\s-]+){3,9}[A-Za-z2-7]{2,4}\b/);
                  if (grouped && grouped[0]) {
                    var cleaned = grouped[0].replace(/[\s-]+/g, '').toUpperCase();
                    if (cleaned.length >= 16 && cleaned.length <= 40) return cleaned;
                  }
                  var single = text.match(/\b[A-Z2-7]{16,40}\b/);
                  return (single && single[0]) ? single[0] : null;
                }

                var MONTH_SHORT = ['jan', 'feb', 'mar', 'apr', 'may', 'jun', 'jul', 'aug', 'sep', 'oct', 'nov', 'dec'];
                var MONTH_LONG = ['january', 'february', 'march', 'april', 'may', 'june', 'july', 'august', 'september', 'october', 'november', 'december'];

                function matchesMonthOption(textOrVal, targetMonth) {
                  var raw = String(textOrVal || '').trim().toLowerCase();
                  var numStr = String(targetMonth);
                  var padStr = targetMonth < 10 ? ('0' + targetMonth) : numStr;
                  if (raw === numStr || raw === padStr) return true;
                  var shortName = MONTH_SHORT[targetMonth - 1];
                  var longName = MONTH_LONG[targetMonth - 1];
                  return raw === shortName || raw === longName || raw.indexOf(longName) === 0 || raw.indexOf(shortName) === 0;
                }

                function matchesDayOption(textOrVal, targetDay) {
                  var raw = String(textOrVal || '').trim();
                  var numStr = String(targetDay);
                  var padStr = targetDay < 10 ? ('0' + targetDay) : numStr;
                  return raw === numStr || raw === padStr;
                }

                function trySelectBirthday(targetDay, targetMonth, targetYear) {
                  var changed = false;
                  var dayStr = String(targetDay);
                  var dayPad = targetDay < 10 ? ('0' + targetDay) : dayStr;
                  var monthPad = targetMonth < 10 ? ('0' + targetMonth) : String(targetMonth);
                  var yearStr = String(targetYear);

                  var selects = document.querySelectorAll('select');
                  for (var i = 0; i < selects.length; i++) {
                    var sel = selects[i];
                    if (!isVisible(sel)) continue;
                    var hint = ((sel.name || '') + ' ' + (sel.id || '') + ' ' + (sel.getAttribute('aria-label') || '')).toLowerCase();
                    var opts = sel.options || [];
                    if (hint.indexOf('year') !== -1 || (opts.length > 20 && Array.from(opts).some(function(o){ return o.value === yearStr || o.text.trim() === yearStr; }))) {
                      for (var j = 0; j < opts.length; j++) {
                        if (opts[j].value === yearStr || opts[j].text.trim() === yearStr) {
                          if (sel.selectedIndex !== j) {
                            sel.selectedIndex = j;
                            sel.dispatchEvent(new Event('change', { bubbles: true }));
                            changed = true;
                          }
                          break;
                        }
                      }
                    } else if (hint.indexOf('month') !== -1 || (opts.length >= 12 && opts.length <= 14 && Array.from(opts).some(function(o){ return /jan|feb|march/i.test(o.text); }))) {
                      for (var m = 0; m < opts.length; m++) {
                        if (matchesMonthOption(opts[m].value, targetMonth) || matchesMonthOption(opts[m].text, targetMonth)) {
                          if (sel.selectedIndex !== m) {
                            sel.selectedIndex = m;
                            sel.dispatchEvent(new Event('change', { bubbles: true }));
                            changed = true;
                          }
                          break;
                        }
                      }
                    } else if (hint.indexOf('day') !== -1 || (opts.length >= 28 && opts.length <= 32)) {
                      for (var dIdx = 0; dIdx < opts.length; dIdx++) {
                        if (matchesDayOption(opts[dIdx].value, targetDay) || matchesDayOption(opts[dIdx].text, targetDay)) {
                          if (sel.selectedIndex !== dIdx) {
                            sel.selectedIndex = dIdx;
                            sel.dispatchEvent(new Event('change', { bubbles: true }));
                            changed = true;
                          }
                          break;
                        }
                      }
                    }
                  }

                  var inputs = document.querySelectorAll('input');
                  for (var k = 0; k < inputs.length; k++) {
                    var inp = inputs[k];
                    if (!isVisible(inp) || inp.disabled || inp.readOnly) continue;
                    var ih = ((inp.name || '') + ' ' + (inp.id || '') + ' ' + (inp.placeholder || '') + ' ' + (inp.getAttribute('aria-label') || '')).toLowerCase();
                    if (ih.indexOf('year') !== -1 || ih.indexOf('yyyy') !== -1) {
                      if (setNativeValue(inp, yearStr, true)) changed = true;
                    } else if (ih.indexOf('month') !== -1 || ih === 'mm') {
                      if (setNativeValue(inp, monthPad, true)) changed = true;
                    } else if (ih.indexOf('day') !== -1 || ih === 'dd') {
                      if (setNativeValue(inp, dayPad, true)) changed = true;
                    } else if (inp.type === 'date' || ih.indexOf('birthday') !== -1 || ih.indexOf('birth date') !== -1) {
                      if (setNativeValue(inp, yearStr + '-' + monthPad + '-' + dayPad, true)) changed = true;
                    }
                  }

                  // Handle ARIA comboboxes sequentially (Year -> Month -> Day)
                  var comboSig = dayPad + '/' + monthPad + '/' + yearStr;
                  if (window.__rajComboBusy) return changed;
                  var combos = document.querySelectorAll('[role="combobox"], button[aria-haspopup="listbox"], div[aria-haspopup="listbox"]');
                  for (var c = 0; c < combos.length; c++) {
                    var cb = combos[c];
                    if (!isVisible(cb)) continue;
                    var ct = ((cb.innerText || '') + ' ' + (cb.getAttribute('aria-label') || '')).toLowerCase();
                    var mode = null;
                    if (ct.indexOf('year') !== -1 && ct.indexOf(yearStr) === -1) mode = 'year';
                    else if (ct.indexOf('month') !== -1 && !matchesMonthOption((cb.innerText || '').trim(), targetMonth) && window.__rajComboMonthSet !== comboSig) mode = 'month';
                    else if (ct.indexOf('day') !== -1 && !matchesDayOption((cb.innerText || '').trim(), targetDay) && window.__rajComboDaySet !== comboSig) mode = 'day';

                    if (mode) {
                      window.__rajComboBusy = true;
                      (function(cbNode, mMode) {
                        cbNode.click();
                        setTimeout(function() {
                          var options = document.querySelectorAll('[role="option"], li, div[role="menuitem"]');
                          for (var o = 0; o < options.length; o++) {
                            var oTxt = (options[o].innerText || options[o].textContent || '').trim();
                            var matched = (mMode === 'year' && oTxt === yearStr) ||
                                          (mMode === 'month' && matchesMonthOption(oTxt, targetMonth)) ||
                                          (mMode === 'day' && matchesDayOption(oTxt, targetDay));
                            if (matched) {
                              options[o].click();
                              if (mMode === 'month') window.__rajComboMonthSet = comboSig;
                              if (mMode === 'day') window.__rajComboDaySet = comboSig;
                              if (window.RajBridge) window.RajBridge.onFieldFilled('birthday', dayPad + '/' + monthPad + '/' + yearStr);
                              break;
                            }
                          }
                          window.__rajComboBusy = false;
                        }, 160);
                      })(cb, mode);
                      changed = true;
                      break;
                    }
                  }

                  if (changed && window.RajBridge) {
                    window.RajBridge.onFieldFilled('birthday', dayPad + '/' + monthPad + '/' + yearStr);
                  }
                  return changed;
                }

                function inputHint(el) {
                  var lblText = '';
                  try {
                    var lblBy = el.getAttribute('aria-labelledby');
                    if (lblBy) {
                      lblBy.split(/\s+/).forEach(function(id) {
                        var n = document.getElementById(id);
                        if (n) lblText += ' ' + (n.innerText || n.textContent || '');
                      });
                    }
                    var wrap = el.closest('label, [role="textbox"]') || el.parentElement;
                    if (wrap && wrap.innerText && wrap.innerText.length < 120) {
                      lblText += ' ' + wrap.innerText;
                    }
                  } catch (e) {}
                  return ((el.type || '') + ' ' + (el.name || '') + ' ' + (el.id || '') + ' ' +
                          (el.placeholder || '') + ' ' + (el.getAttribute('aria-label') || '') + ' ' +
                          (el.autocomplete || '') + ' ' + lblText).toLowerCase();
                }

                function scheduleRetry(delayMs) {
                  clearTimeout(window.__rajRetryTimer);
                  window.__rajRetryTimer = setTimeout(runStep, delayMs);
                }

                function navigateS2(targetUrl) {
                  var nowTs = Date.now();
                  if (window.__rajLastNavUrl === targetUrl && (nowTs - (window.__rajLastNavTs || 0)) < 3500) {
                    return;
                  }
                  window.__rajLastNavUrl = targetUrl;
                  window.__rajLastNavTs = nowTs;
                  window.__rajLastClickTs = nowTs;
                  setTimeout(function() {
                    window.location.href = targetUrl;
                  }, 180);
                }

                function queueSingleClick(node, label, delayMs, sig, afterClick) {
                  if (!node || window.__rajClickPending) return;
                  var qNow = Date.now();
                  window.__rajClickPending = true;
                  window.__rajLastClickTs = qNow;
                  window.__rajLastStepSig = sig;
                  setTimeout(function() {
                    window.__rajClickPending = false;
                    window.__rajLastClickTs = Date.now();
                    dispatchClick(node);
                    if (window.RajBridge && label) {
                      window.RajBridge.onFieldFilled('click', label);
                    }
                    if (afterClick) afterClick();
                  }, delayMs);
                }

                function runStep() {
                  var d = window.__rajData || {};
                  var bodyText = document.body ? (document.body.innerText || '') : '';
                  var href = (window.location && window.location.href) ? window.location.href : '';

                  if (/access denied|you are not allowed to access this page|try again later/i.test(bodyText)) {
                    if (d.active && window.RajBridge) {
                      window.RajBridge.onFieldFilled('pause', 'Access Denied / Blocked');
                    }
                    return;
                  }

                  var visibleInputs = Array.from(document.querySelectorAll('input')).filter(function(el) {
                    return isVisible(el) && !el.disabled && !el.readOnly && el.type !== 'hidden' && el.type !== 'checkbox' && el.type !== 'radio';
                  });

                  // Capture any Base32 TOTP setup key visible during Phase 3
                  if (d.phase === 3 && bodyText && /two-factor|authenticator|authentication app|2fa|setup key|secret key|copy key/i.test(bodyText)) {
                    var foundKey = extractSetupKey(bodyText);
                    if (foundKey) {
                      window.__rajS2TotpSecret = foundKey;
                      d.twoFaSecret = foundKey;
                      if (window.RajBridge) window.RajBridge.onTwoFaDetected(foundKey);
                    }
                  }

                  if (!d.active || window.__rajClearingStorage) return;

                  if (window.__rajClickPending) {
                    scheduleRetry(450);
                    return;
                  }

                  var now = Date.now();
                  var sinceLastClick = now - (window.__rajLastClickTs || 0);
                  if (window.__rajLastClickTs && sinceLastClick < 1100) {
                    scheduleRetry(1150 - sinceLastClick);
                    return;
                  }

                  var sig = href.slice(0, 70) + '|' +
                            (d.phase || 1) + ':' + (d.s2Stage || 0) + '|' +
                            visibleInputs.map(function(x){ return (x.name || x.id || x.type) + ':' + (x.value ? '1' : '0'); }).join('|') +
                            '#' + bodyText.slice(0, 80);
                  if (window.__rajLastStepSig === sig && sinceLastClick < 2600) {
                    scheduleRetry(2650 - sinceLastClick);
                    return;
                  }

                  // ==================== PHASE 1: ACCOUNT CREATION (ACTIVE SCREENS) ====================
                  if ((d.phase || 1) === 1) {
                    // 0) Detect "Oops! Something went wrong" or send failure -> wait 2-3s -> Clear Web!
                    var isOopsError = /oops!|something went wrong|we're working on getting this fixed|couldn't complete your request|try again later|unable to send|error occurred|failed to send|enter a valid email|invalid email|cannot use this email/i.test(bodyText);
                    if (isOopsError) {
                      if (!window.__rajS1OopsTs) {
                        window.__rajS1OopsTs = now;
                        if (window.RajBridge) window.RajBridge.onFieldFilled('s1_wait_oops', d.email || 'oops');
                      }
                      var oopsElapsed = now - window.__rajS1OopsTs;
                      var barLoading = isTopProgressBarActive();
                      if (oopsElapsed < 2700 || (barLoading && oopsElapsed < 3600)) {
                        scheduleRetry(500);
                        return;
                      }
                      if (window.RajBridge) window.RajBridge.onFieldFilled('p1_oops_clear', d.email || 'oops');
                      return;
                    }
                    window.__rajS1OopsTs = 0;

                    // 1) Check page state: OTP confirmation box vs contact/email input screen
                    var hasCodeInputS1 = visibleInputs.some(function(el) {
                      var h = inputHint(el);
                      return /code|otp|confirmation|verification/i.test(h) || el.inputMode === 'numeric';
                    });
                    var stillOnEmailInput = visibleInputs.some(function(el) {
                      var h = inputHint(el);
                      return el.type === 'email' || /mobile|phone|email|contact_point/i.test(h);
                    }) && !hasCodeInputS1;
                    var isS1OtpPage = hasCodeInputS1 || /confirm your account|enter the confirmation code|confirmation code|enter.*code|check your sms|check your email|confirm your mobile|confirm your email|we sent a code/i.test(bodyText);

                    // 2) After submitting TempMail in Phase 1, wait 4s on OTP confirmation page before Clear Web
                    if (window.__rajS1EmailSubmitted) {
                      var submittedElapsed = now - (window.__rajS1EmailSubmittedTs || now);
                      var hasConfirmedOtpBox = !stillOnEmailInput && (hasCodeInputS1 || /confirm your account|enter the confirmation code|we sent a code/i.test(bodyText));
                      if (hasConfirmedOtpBox) {
                        window.__rajS1OtpBoxSeenTs = window.__rajS1OtpBoxSeenTs || now;
                        if ((now - window.__rajS1OtpBoxSeenTs) >= 4000) {
                          if (window.RajBridge) window.RajBridge.onFieldFilled('p1_done', d.email || 'done');
                          return;
                        }
                        scheduleRetry(500);
                        return;
                      }
                      if (submittedElapsed < 28000) {
                        scheduleRetry(550);
                        return;
                      }
                      if (window.RajBridge) window.RajBridge.onFieldFilled('p1_oops_clear', d.email || 'timeout');
                      return;
                    }

                    // Wait quietly while Meta is submitting/loading without clicking again
                    if (isBusySubmitting()) {
                      scheduleRetry(550);
                      return;
                    }

                    // 2B) Initial landing screen: click "Use mobile number or email address" once
                    if (visibleInputs.length === 0 && /log in or create an account/i.test(bodyText)) {
                      var entryBtn = findClickableByText([/use mobile number/i, /create new account/i, /get started/i]);
                      if (entryBtn) {
                        queueSingleClick(entryBtn.node, entryBtn.label, 350, sig, null);
                        return;
                      }
                    }

                    // 3) On code confirmation page BEFORE email submitted -> click "Edit mobile number or email address" once
                    if (!window.__rajS1EmailSubmitted && isS1OtpPage && !window.__rajS1EmailSwitchClicked) {
                      var switchContactBtn = findClickableByText([
                        /edit mobile number or email/i,
                        /edit mobile number/i,
                        /edit.*email/i,
                        /update contact/i,
                        /change.*mobile/i,
                        /change.*number/i,
                        /use email/i,
                        /email instead/i,
                        /verify with email/i,
                        /confirm.*email/i,
                        /didn'?t (get|receive).*code/i,
                        /try another way/i,
                        /other options/i
                      ], 100);
                      if (switchContactBtn) {
                        window.__rajS1EmailSwitchClicked = true;
                        queueSingleClick(switchContactBtn.node, switchContactBtn.label, 350, sig, null);
                        return;
                      }
                    }

                    // 4) Confirmation step: click "Confirm" once
                    var confirmBtn = findClickableByText([/^confirm$/i]);
                    if (confirmBtn && /edit your|meta ai details|by tapping confirm|username/i.test(bodyText) && !isS1OtpPage) {
                      queueSingleClick(confirmBtn.node, confirmBtn.label, 350, sig, null);
                      return;
                    }

                    // 5) Birthday (Random Day, Month, Year 2000..2005)
                    var birthdayChanged = false;
                    if (/birthday|date of birth|born|when were you born/i.test(bodyText) || document.querySelectorAll('select, [role="combobox"], [aria-haspopup="listbox"]').length > 0) {
                      birthdayChanged = trySelectBirthday(d.birthDay || 14, d.birthMonth || 5, d.birthYear || 2002);
                    }

                    // 6) Fill mobile number (first step), password (DOB+Password step), or email (Edit mobile/email step)
                    var filledS1 = birthdayChanged;
                    var isEmailStepS1 = window.__rajS1EmailSwitchClicked ||
                      (/update contact|add email|add your email|enter your email|new email|edit.*contact|change.*email|what'?s your email/i.test(bodyText) && !/what'?s your mobile number or email/i.test(bodyText));
                    var emailJustFilled = false;

                    for (var i = 0; i < visibleInputs.length; i++) {
                      var el = visibleInputs[i];
                      var h = inputHint(el);

                      if (el.type === 'password' && d.password) {
                        if (setNativeValue(el, d.password, false)) {
                          filledS1 = true;
                          if (window.RajBridge) window.RajBridge.onFieldFilled('password', '***');
                        }
                        continue;
                      }

                      var isEmailOnly = (el.type === 'email') || (/email/i.test(h) && !/mobile|phone/i.test(h));
                      var isContactInput = el.type === 'tel' ||
                        /mobile|phone|number|contact_point/i.test(h) ||
                        (visibleInputs.length === 1 && el.type !== 'password' && el.type !== 'search' && !/code|otp|pin|username|name|year|month|day/i.test(h));

                      if ((isEmailOnly || (isContactInput && isEmailStepS1)) && d.email && d.email.indexOf('@') !== -1 && !window.__rajS1EmailSubmitted) {
                        if (el.value !== d.email && setNativeValue(el, d.email, true)) {
                          filledS1 = true;
                          emailJustFilled = true;
                          if (window.RajBridge) window.RajBridge.onFieldFilled('email', d.email);
                        } else if (el.value === d.email) {
                          emailJustFilled = true;
                        }
                      } else if (isContactInput && !isEmailStepS1 && d.number) {
                        if (setNativeValue(el, d.number, false)) {
                          filledS1 = true;
                          if (window.RajBridge) window.RajBridge.onFieldFilled('number', d.number);
                        }
                      }
                    }

                    // 7) Click "Continue" ONCE when ready (human-paced 850ms after email entry so React validates cleanly)
                    var hasEmptyRequired = visibleInputs.some(function(el) {
                      var h = inputHint(el);
                      return el.type !== 'search' && h.indexOf('optional') === -1 && !el.value;
                    });
                    if (!hasEmptyRequired && !window.__rajComboBusy) {
                      var s1Btn = findClickableByText([/^continue$/i, /^send code$/i, /^confirm$/i, /^next$/i, /^update$/i, /^save$/i, /^add$/i, /continue/i]) ||
                                  findFormSubmitFallback(visibleInputs, [/continue|send code|confirm|next|update|save|add/i]);
                      if (s1Btn) {
                        var submitDelay = emailJustFilled ? 850 : (filledS1 ? 480 : 320);
                        queueSingleClick(s1Btn.node, s1Btn.label, submitDelay, sig, function() {
                          if (emailJustFilled) {
                            window.__rajS1EmailSubmitted = true;
                            window.__rajS1EmailSubmittedTs = Date.now();
                          }
                          scheduleRetry(900);
                        });
                      } else if (visibleInputs.length > 0 || filledS1) {
                        scheduleRetry(350);
                      }
                    }
                    return;
                  }

                  // ==================== PHASE 2: CLEAR-WEB FRESH LOGIN (EMAIL -> ENTER PASSWORD INSTEAD -> PASSWORD -> WAIT/CONFIRM OTP) ====================
                  if (d.phase === 2) {
                    var p2Host = (window.location && window.location.hostname) ? window.location.hostname.toLowerCase() : '';

                    // 2O) Handle "Oops! Something went wrong" during Phase 2 -> wait top loading bar -> Clear Web & retry Phase 2
                    var isP2Oops = /oops!|something went wrong|we're working on getting this fixed|couldn't complete your request/i.test(bodyText);
                    if (isP2Oops) {
                      if (!window.__rajP2OopsTs) {
                        window.__rajP2OopsTs = now;
                      }
                      var p2OopsElapsed = now - window.__rajP2OopsTs;
                      var p2BarLoading = isTopProgressBarActive();
                      if (p2OopsElapsed < 2800 || (p2BarLoading && p2OopsElapsed < 12000)) {
                        scheduleRetry(550);
                        return;
                      }
                      if (window.RajBridge) window.RajBridge.onFieldFilled('p2_oops_retry', d.email || 'oops');
                      return;
                    }
                    window.__rajP2OopsTs = 0;

                    // 2A) "Save your login info?" after OTP confirmation -> click "Not now" -> wait 4.5-5s total -> Phase 3
                    if (visibleInputs.length === 0 && /save your login info|save.*login/i.test(bodyText)) {
                      var p2NotNow = findClickableByText([/^not now$/i, /^skip$/i]);
                      if (p2NotNow) {
                        window.__rajP2NotNowClicked = true;
                        if (!window.__rajP2OtpSubmittedTs) window.__rajP2OtpSubmittedTs = now;
                        queueSingleClick(p2NotNow.node, p2NotNow.label, 300, sig, function() {
                          var waitLeft = Math.max(900, 4800 - (Date.now() - (window.__rajP2OtpSubmittedTs || Date.now())));
                          setTimeout(function() {
                            if (window.RajBridge) window.RajBridge.onFieldFilled('p2_done', d.email || 'done');
                          }, waitLeft);
                        });
                        return;
                      }
                    }

                    // 2B) Detect Phase 2 completion after OTP Continue click -> wait 5s -> Clear Web & start Phase 3!
                    var hasOtpError = /incorrect code|that code didn'?t work|invalid code|wrong code|code.*expired|doesn'?t match|isn'?t valid/i.test(bodyText);
                    var hasSpinningSubmit = isBusySubmitting();
                    var hasLoadingBar = isTopProgressBarActive();
                    if (hasOtpError && window.__rajP2OtpSubmitted) {
                      window.__rajP2OtpSubmitted = false;
                      window.__rajP2OtpSubmittedTs = 0;
                      if (window.RajBridge) window.RajBridge.onFieldFilled('p2_otp_error', 'error');
                    }
                    if (!window.__rajP2OtpSubmitted && d.otp && visibleInputs.length === 1 && visibleInputs[0].value === d.otp && (hasSpinningSubmit || hasLoadingBar) && !hasOtpError) {
                      window.__rajP2OtpSubmitted = true;
                      window.__rajP2OtpSubmittedTs = window.__rajP2OtpSubmittedTs || now;
                      if (window.RajBridge) window.RajBridge.onFieldFilled('p2_otp_submitted', d.otp);
                    }
                    if (window.__rajP2OtpSubmitted || window.__rajP2NotNowClicked) {
                      var elapsedSinceOtpSubmit = window.__rajP2OtpSubmittedTs ? (now - window.__rajP2OtpSubmittedTs) : 0;
                      if (!hasOtpError && elapsedSinceOtpSubmit >= 4800) {
                        if (window.RajBridge) window.RajBridge.onFieldFilled('p2_done', d.email || 'done');
                        return;
                      }
                      if (!hasOtpError) {
                        scheduleRetry(600);
                        return;
                      }
                    }

                    if (hasSpinningSubmit) {
                      scheduleRetry(550);
                      return;
                    }

                    // 2B-2) If Phase 2 login with TempMail landed on signup (birthday / Create password / Meta AI details), account was NOT created -> Clear Web & restart Phase 1!
                    var isBirthdaySignup = /what'?s your birthday|date of birth|when were you born/i.test(bodyText) ||
                      document.querySelectorAll('select, [role="combobox"][aria-label*="Year" i], button[aria-haspopup="listbox"][aria-label*="Year" i]').length > 0;
                    var isCreatePassSignup = /create a password|choose a password/i.test(bodyText);
                    var isDetailsSignup = /edit your meta ai details|by tapping confirm|choose a username|what'?s your full name/i.test(bodyText);
                    if (!window.__rajP2OtpSubmitted && (isBirthdaySignup || isCreatePassSignup || isDetailsSignup)) {
                      if (window.RajBridge) window.RajBridge.onFieldFilled('p2_account_not_created', d.email || 'not_created');
                      return;
                    }

                    // 2C) Landing page after Clear Web: click "Use mobile number or email address"
                    if (visibleInputs.length === 0 && /log in or create an account/i.test(bodyText)) {
                      var p2Start = findClickableByText([/use mobile number/i, /log in/i, /create.*account/i, /get started/i]);
                      if (p2Start) {
                        queueSingleClick(p2Start.node, p2Start.label, 300, sig, null);
                        return;
                      }
                    }

                    // 2D) On code box BEFORE password -> click "Enter password instead" (do NOT pause or enter OTP yet!)
                    var p2HasPassInput = visibleInputs.some(function(el) { return el.type === 'password'; });
                    var p2HasCodeInput = visibleInputs.some(function(el) {
                      var h = inputHint(el);
                      return /code|otp|pin|confirmation|verification/i.test(h) || el.inputMode === 'numeric';
                    });
                    var p2PassSubmitted = !!(d.p2PasswordDone || window.__rajP2PasswordDone);
                    var p2IsOtpPage = p2HasCodeInput || /confirm your account|confirmation code|enter.*code|check your email|we sent a code/i.test(bodyText);
                    var p2PassOptAvail = (!p2PassSubmitted && !p2HasPassInput && p2IsOtpPage) ? findClickableByText([
                      /enter password instead/i,
                      /use password instead/i,
                      /use password/i,
                      /enter password/i,
                      /log in with password/i,
                      /sign in with password/i,
                      /use your password/i,
                      /password instead/i,
                      /try another way/i,
                      /^password$/i
                    ], 100) : null;

                    if (p2PassOptAvail) {
                      window.__rajP2OtpNoPassTs = 0;
                      queueSingleClick(p2PassOptAvail.node, p2PassOptAvail.label, 300, sig, null);
                      return;
                    }

                    // Give "Enter password instead" up to 4s to appear before assuming password prompt is skipped
                    if (!p2PassSubmitted && !p2HasPassInput && p2IsOtpPage) {
                      if (!window.__rajP2OtpNoPassTs) {
                        window.__rajP2OtpNoPassTs = now;
                      }
                      if ((now - window.__rajP2OtpNoPassTs) < 4000) {
                        scheduleRetry(450);
                        return;
                      }
                    } else {
                      window.__rajP2OtpNoPassTs = 0;
                    }

                    // 2E) Only AFTER password submitted (or >4s with no password option), if on OTP box with NO OTP yet -> pause & poll!
                    var p2ReadyForOtp = p2PassSubmitted || (!p2PassOptAvail && window.__rajP2OtpNoPassTs && (now - window.__rajP2OtpNoPassTs) >= 4000);
                    if (p2ReadyForOtp && !p2HasPassInput && !d.otp && p2IsOtpPage) {
                      if (window.RajBridge) window.RajBridge.onFieldFilled('p2_wait_otp', d.email || 'waiting');
                      return;
                    }

                    // 2F) Fill Email, Password, or FIRST OTP
                    var filledP2 = false;
                    var p2PassJustFilled = false;
                    var p2OtpReadyToSubmit = false;
                    var p2OtpEl = null;
                    for (var j2 = 0; j2 < visibleInputs.length; j2++) {
                      var inp2 = visibleInputs[j2];
                      var ih2 = inputHint(inp2);

                      if (inp2.type === 'password' && d.password) {
                        window.__rajP2OtpNoPassTs = 0;
                        if (setNativeValue(inp2, d.password, false)) {
                          filledP2 = true;
                          p2PassJustFilled = true;
                          window.__rajP2PasswordDone = true;
                          d.p2PasswordDone = true;
                          if (window.RajBridge) {
                            window.RajBridge.onFieldFilled('password', '***');
                            window.RajBridge.onFieldFilled('p2_password_done', '1');
                          }
                        } else if (inp2.value === d.password) {
                          window.__rajP2PasswordDone = true;
                          d.p2PasswordDone = true;
                          if (window.RajBridge) window.RajBridge.onFieldFilled('p2_password_done', '1');
                        }
                        continue;
                      }

                      var isOtpBoxP2 = /code|otp|pin|confirmation|verification/i.test(ih2) ||
                        inp2.inputMode === 'numeric' ||
                        (visibleInputs.length === 1 && p2IsOtpPage);
                      if (isOtpBoxP2 && p2ReadyForOtp) {
                        if (!d.otp) {
                          if (window.RajBridge) window.RajBridge.onFieldFilled('p2_wait_otp', d.email || 'waiting');
                          return;
                        }
                        p2OtpEl = inp2;
                        if (inp2.value !== d.otp && setNativeValue(inp2, d.otp, true)) {
                          filledP2 = true;
                          p2OtpReadyToSubmit = true;
                          if (window.RajBridge) window.RajBridge.onFieldFilled('otp', d.otp);
                        } else if (inp2.value === d.otp) {
                          p2OtpReadyToSubmit = true;
                        }
                        continue;
                      }

                      if (!p2PassSubmitted && !isOtpBoxP2 && !p2IsOtpPage && d.email &&
                          (inp2.type === 'email' || inp2.type === 'tel' || /email|mail|contact_point|mobile|phone|number/i.test(ih2) || visibleInputs.length === 1)) {
                        var hadDigitsP2 = !!(inp2.value && /^\+?\d[\d\s()-]{5,}$/.test(inp2.value.trim()));
                        if (setNativeValue(inp2, d.email, hadDigitsP2)) {
                          filledP2 = true;
                          if (window.RajBridge) window.RajBridge.onFieldFilled('email', d.email);
                        }
                      }
                    }

                    var hasEmptyP2 = visibleInputs.some(function(el) {
                      var h = inputHint(el);
                      return el.type !== 'search' && h.indexOf('optional') === -1 && !el.value;
                    });
                    if (!hasEmptyP2 && visibleInputs.length > 0) {
                      var p2Next = findClickableByText([/^continue$/i, /^confirm$/i, /^log in$/i, /^next$/i, /^submit$/i, /^verify$/i, /continue/i]) ||
                                   findFormSubmitFallback(visibleInputs, [/continue|confirm|log in|next|submit|verify/i]);
                      if (p2Next) {
                        if (p2PassJustFilled) {
                          window.__rajP2PasswordDone = true;
                          d.p2PasswordDone = true;
                          if (window.RajBridge) window.RajBridge.onFieldFilled('p2_password_done', '1');
                        }
                        queueSingleClick(p2Next.node, p2Next.label, filledP2 ? 500 : 300, sig, function() {
                          if (p2OtpReadyToSubmit) {
                            window.__rajP2OtpSubmitted = true;
                            window.__rajP2OtpSubmittedTs = Date.now();
                            if (window.RajBridge) window.RajBridge.onFieldFilled('p2_otp_submitted', d.otp || '1');
                            scheduleRetry(5050);
                          }
                        });
                      } else {
                        if (p2OtpEl && d.otp && p2OtpEl.value === d.otp && (window.__rajOtpNudgeCount || 0) < 3) {
                          window.__rajOtpNudgeCount = (window.__rajOtpNudgeCount || 0) + 1;
                          try {
                            p2OtpEl.focus();
                            if (p2OtpEl._valueTracker) p2OtpEl._valueTracker.setValue('');
                            p2OtpEl.dispatchEvent(new Event('input', { bubbles: true }));
                            p2OtpEl.dispatchEvent(new KeyboardEvent('keyup', { bubbles: true, key: 'Unidentified' }));
                            p2OtpEl.dispatchEvent(new Event('change', { bubbles: true }));
                          } catch (e) {}
                        }
                        scheduleRetry(350);
                      }
                    }
                    return;
                  }

                  // ==================== PHASE 3: ACCOUNTS CENTER 2FA, PHONE SAVE, TOTP & EMAIL CLEANUP ====================
                  if (d.phase === 3) {
                    var URL_2FA = 'https://accountscenter.meta.com/password_and_security/two_factor';
                    var URL_CONTACT_POINTS = 'https://accountscenter.meta.com/youraccount/contact_points/';
                    var stage = d.s2Stage || 0;

                    var currentHost = (window.location && window.location.hostname) ? window.location.hostname.toLowerCase() : '';
                    var currentPath = (window.location && window.location.pathname) ? window.location.pathname.toLowerCase() : '';
                    var isAccountsCenter = currentHost === 'accountscenter.meta.com' ||
                      currentHost === 'accountsettings.meta.com' ||
                      (currentHost.indexOf('meta.com') !== -1 && /login and security|login & recovery|set up extra protection|help protect your account|meta account[\s\S]{0,200}manage account/i.test(bodyText));

                    function setS2Stage(nextStage) {
                      d.s2Stage = nextStage;
                      if (window.RajBridge) window.RajBridge.onFieldFilled('s2_stage', String(nextStage));
                    }

                    function tryClickMenuFor2FA() {
                      if (isAccountsCenter) {
                        var twoFaBtn = findClickableByText([/^two-factor authentication$/i, /two-factor authentication/i], 96);
                        if (twoFaBtn) {
                          queueSingleClick(twoFaBtn.node, twoFaBtn.label, 250, sig, null);
                          return true;
                        }
                        var passSecBtn = findClickableByText([
                          /^login and security$/i,
                          /login and security/i,
                          /^password and security$/i,
                          /password and security/i
                        ], 96);
                        if (passSecBtn) {
                          queueSingleClick(passSecBtn.node, passSecBtn.label, 250, sig, null);
                          return true;
                        }
                        var backAcBtn = findBackNavButton();
                        if (backAcBtn && (currentPath.indexOf('contact_points') !== -1 || /contact info|manage your contact/i.test(bodyText))) {
                          queueSingleClick(backAcBtn, 'Back', 250, sig, null);
                          return true;
                        }
                      }
                      var acMenuBtn = findClickableByText([
                        /meta accounts center/i,
                        /see more in accounts center/i,
                        /accounts center/i,
                        /manage accounts/i,
                        /^accounts$/i,
                        /^settings and privacy$/i,
                        /^settings$/i,
                        /account settings/i
                      ], 96);
                      if (acMenuBtn) {
                        queueSingleClick(acMenuBtn.node, acMenuBtn.label, 250, sig, null);
                        return true;
                      }
                      if ((window.__rajS2MenuClicks || 0) < 5) {
                        var cornerBtn = findTopCornerMenuButton();
                        if (cornerBtn) {
                          window.__rajS2MenuClicks = (window.__rajS2MenuClicks || 0) + 1;
                          queueSingleClick(cornerBtn.node, 'Menu: ' + cornerBtn.label, 250, sig, null);
                          return true;
                        }
                      }
                      return false;
                    }

                    function tryClickMenuForContactPoints() {
                      if (isAccountsCenter) {
                        var contactBtn = findClickableByText([/^contact info$/i, /contact info/i, /contact information/i, /manage contact/i, /contact_points/i], 96);
                        if (contactBtn) {
                          queueSingleClick(contactBtn.node, contactBtn.label, 250, sig, null);
                          return true;
                        }
                        var personalBtn = findClickableByText([
                          /^login and security$/i,
                          /login and security/i,
                          /^personal details$/i,
                          /personal details/i
                        ], 96);
                        if (personalBtn) {
                          queueSingleClick(personalBtn.node, personalBtn.label, 250, sig, null);
                          return true;
                        }
                        var closeAcBtn = findCloseTopButton() || findBackNavButton();
                        if (closeAcBtn && (currentPath.indexOf('two_factor') !== -1 || /set up extra protection|help protect your account|authentication app|sms or whatsapp/i.test(bodyText))) {
                          queueSingleClick(closeAcBtn, 'Back / Close', 250, sig, null);
                          return true;
                        }
                      }
                      return tryClickMenuFor2FA();
                    }

                    // --- STAGE 4: Contact Points -> Click TempMail -> "Delete email address" -> "Delete" -> Password -> "Continue" -> Done ---
                    if (stage === 4) {
                      var delPassInp = visibleInputs.find(function(el) { return el.type === 'password'; });
                      if (window.__rajS2DeleteClicked && delPassInp && d.password) {
                        if (setNativeValue(delPassInp, d.password, false)) {
                          if (window.RajBridge) window.RajBridge.onFieldFilled('password', '***');
                        }
                        var contDelBtn = findClickableByText([/^continue$/i, /^confirm$/i, /^submit$/i, /^delete$/i]);
                        if (contDelBtn) {
                          window.__rajS2DeletePassSubmitted = true;
                          queueSingleClick(contDelBtn.node, contDelBtn.label, 350, sig, null);
                          return;
                        }
                      }

                      if (window.__rajS2DeletePassSubmitted && !delPassInp &&
                          (!d.email || bodyText.toLowerCase().indexOf(d.email.toLowerCase()) === -1 || /you deleted|removed/i.test(bodyText))) {
                        setS2Stage(5);
                        if (window.RajBridge) window.RajBridge.onFieldFilled('p3_done', d.email || 'completed');
                        return;
                      }

                      if (window.__rajS2DeleteAddrClicked || /delete email|remove.*email|are you sure/i.test(bodyText)) {
                        var confirmDel = findClickableByText([/^delete$/i, /^delete email$/i, /^remove$/i]);
                        if (confirmDel) {
                          window.__rajS2DeleteClicked = true;
                          queueSingleClick(confirmDel.node, confirmDel.label, 350, sig, null);
                          return;
                        }
                      }

                      var delEmailOpt = findClickableByText([/delete email address/i, /delete email/i, /remove email/i]);
                      if (delEmailOpt) {
                        window.__rajS2DeleteAddrClicked = true;
                        queueSingleClick(delEmailOpt.node, delEmailOpt.label, 350, sig, null);
                        return;
                      }

                      if (d.email && bodyText.toLowerCase().indexOf(d.email.toLowerCase()) !== -1) {
                        var mailEsc = d.email.replace(/[.*+?^${'$'}{}()|[\]\\]/g, '\\${'$'}&');
                        var mailRow = findClickableByText([new RegExp(mailEsc, 'i')], 120);
                        if (mailRow) {
                          queueSingleClick(mailRow.node, mailRow.label, 350, sig, null);
                          return;
                        }
                      }

                      if (!isAccountsCenter || currentPath.indexOf('contact_points') === -1) {
                        window.__rajS2Stage4WaitTs = window.__rajS2Stage4WaitTs || now;
                        if (tryClickMenuForContactPoints()) return;
                        if ((now - window.__rajS2Stage4WaitTs) >= 8500) {
                          navigateS2(URL_CONTACT_POINTS);
                        } else {
                          scheduleRetry(600);
                        }
                        return;
                      }
                      window.__rajS2Stage4WaitTs = 0;
                      return;
                    }

                    // --- STAGE 3: Two-Factor Auth -> "Authentication app" -> "Continue" -> Device Name -> Setup Key -> 6-digit TOTP -> "Next" -> "Done" -> Stage 4 ---
                    if (stage === 3) {
                      if (isAccountsCenter && /two-factor authentication has been set up|two-factor authentication is on|2fa is on|you're all set/i.test(bodyText)) {
                        var doneBtn = findClickableByText([/^done$/i, /^finish$/i]);
                        setS2Stage(4);
                        window.__rajS2Stage4WaitTs = now;
                        if (doneBtn) {
                          queueSingleClick(doneBtn.node, doneBtn.label, 350, sig, function() {
                            scheduleRetry(900);
                          });
                          return;
                        }
                        return;
                      }

                      var totpCodeInput = visibleInputs.find(function(el) {
                        var h = inputHint(el);
                        return /code|otp|pin|verification|6-digit/i.test(h) || el.maxLength === 6;
                      });
                      var activeSecret = window.__rajS2TotpSecret || d.twoFaSecret;
                      if (isAccountsCenter && totpCodeInput && activeSecret && window.RajBridge) {
                        var liveCode6 = window.RajBridge.generateTotpCode(activeSecret);
                        if (liveCode6 && liveCode6.length === 6) {
                          if (setNativeValue(totpCodeInput, liveCode6, true)) {
                            window.RajBridge.onFieldFilled('totp', liveCode6);
                          }
                          var submitTotpBtn = findClickableByText([/^next$/i, /^continue$/i, /^confirm$/i, /^verify$/i]);
                          if (submitTotpBtn) {
                            queueSingleClick(submitTotpBtn.node, submitTotpBtn.label, 450, sig, null);
                            return;
                          }
                        }
                      }

                      var deviceNameInput = visibleInputs.find(function(el) {
                        var h = inputHint(el);
                        return el.type === 'text' && !/code|otp|pin|search|email|phone|mobile/i.test(h) &&
                          (/device|name/i.test(h) || /name.*device|device name/i.test(bodyText));
                      });
                      if (isAccountsCenter && deviceNameInput) {
                        var devName = d.deviceModel || 'Pixel 8 Pro';
                        if (setNativeValue(deviceNameInput, devName, false)) {
                          if (window.RajBridge) window.RajBridge.onFieldFilled('click', 'Device: ' + devName);
                        }
                        var nextDevBtn = findClickableByText([/^next$/i, /^continue$/i]);
                        if (nextDevBtn) {
                          queueSingleClick(nextDevBtn.node, nextDevBtn.label, 400, sig, null);
                          return;
                        }
                      }

                      if (isAccountsCenter && activeSecret && !totpCodeInput && /setup key|copy key|scan.*qr|authenticator|pair your/i.test(bodyText)) {
                        var copyKeyBtn = findClickableByText([/^copy key$/i]);
                        if (copyKeyBtn && !window.__rajS2KeyCopied) {
                          window.__rajS2KeyCopied = true;
                          try { dispatchClick(copyKeyBtn.node); } catch (e) {}
                        }
                        var nextKeyBtn = findClickableByText([/^next$/i, /^continue$/i]);
                        if (nextKeyBtn) {
                          queueSingleClick(nextKeyBtn.node, nextKeyBtn.label, 400, sig, null);
                          return;
                        }
                      }

                      var authAppOpt = isAccountsCenter ? findClickableByText([/authentication app/i, /authenticator app/i], 160) : null;
                      if (authAppOpt && !window.__rajS2AuthAppClicked) {
                        window.__rajS2AuthAppClicked = true;
                        queueSingleClick(authAppOpt.node, authAppOpt.label, 350, sig, function() {
                          var contAuthBtn = findClickableByText([/^continue$/i, /^next$/i]);
                          if (contAuthBtn) {
                            setTimeout(function() {
                              dispatchClick(contAuthBtn.node);
                              if (window.RajBridge) window.RajBridge.onFieldFilled('click', contAuthBtn.label);
                            }, 350);
                          }
                        });
                        return;
                      }
                      if (isAccountsCenter && window.__rajS2AuthAppClicked && /help protect your account|choose how you want to receive/i.test(bodyText)) {
                        var contAuthFallback = findClickableByText([/^continue$/i, /^next$/i]);
                        if (contAuthFallback) {
                          queueSingleClick(contAuthFallback.node, contAuthFallback.label, 300, sig, null);
                          return;
                        }
                      }

                      if (!isAccountsCenter || (currentPath.indexOf('two_factor') === -1 && !/help protect your account|set up extra protection|add an extra login step|two-factor authentication|authentication app/i.test(bodyText))) {
                        window.__rajS2Stage3WaitTs = window.__rajS2Stage3WaitTs || now;
                        if (tryClickMenuFor2FA()) return;
                        if ((now - window.__rajS2Stage3WaitTs) >= 8500) {
                          navigateS2(URL_2FA);
                        } else {
                          scheduleRetry(600);
                        }
                        return;
                      }
                      window.__rajS2Stage3WaitTs = 0;

                      // "Set up extra protection for your Meta Account" -> click "Get started"
                      if (/set up extra protection|add an extra login step/i.test(bodyText)) {
                        var getStarted2fa = findClickableByText([/^get started$/i, /get started/i], 60);
                        if (getStarted2fa) {
                          queueSingleClick(getStarted2fa.node, getStarted2fa.label, 350, sig, null);
                          return;
                        }
                      }

                      // Account selector card on /two_factor
                      var accountRow2fa = findClickableByText([/^get started$/i, /^two-factor authentication$/i, /add extra security/i, /instagram/i, /meta/i], 90);
                      if (accountRow2fa && /choose an account|select an account|two-factor authentication/i.test(bodyText)) {
                        queueSingleClick(accountRow2fa.node, accountRow2fa.label, 400, sig, null);
                        return;
                      }
                      return;
                    }

                    // --- STAGE 2: Contact Points -> "Add new contact info" -> "Add mobile number" -> Same Number -> "Next" -> Stage 3 ---
                    if (stage === 2) {
                      var hasCodeInputContact = visibleInputs.some(function(el) {
                        var h = inputHint(el);
                        return /code|otp|pin/i.test(h);
                      });
                      if (isAccountsCenter && window.__rajS2ContactPhoneSent && (hasCodeInputContact || /confirmation code|enter the code|enter code|number added|added to your account|pending|we sent/i.test(bodyText))) {
                        setS2Stage(3);
                        window.__rajS2Stage3WaitTs = now;
                        var closeContactCodeBtn = findCloseTopButton() || findBackNavButton();
                        if (closeContactCodeBtn) {
                          queueSingleClick(closeContactCodeBtn, 'Close (X)', 350, sig, null);
                        } else {
                          scheduleRetry(700);
                        }
                        return;
                      }
                      if (isAccountsCenter && window.__rajS2ContactPhoneSent && visibleInputs.length === 0) {
                        var doneContactBtn = findClickableByText([/^done$/i, /^close$/i, /^ok$/i, /^confirm$/i]);
                        if (doneContactBtn) {
                          queueSingleClick(doneContactBtn.node, doneContactBtn.label, 350, sig, function() {
                            setS2Stage(3);
                            window.__rajS2Stage3WaitTs = Date.now();
                            scheduleRetry(800);
                          });
                          return;
                        }
                      }

                      var phoneInputsB = isAccountsCenter ? visibleInputs.filter(function(el) {
                        var h = inputHint(el);
                        return el.type === 'tel' || /mobile|phone|number/i.test(h) || (visibleInputs.length === 1 && !/search|code|otp/i.test(h));
                      }) : [];
                      if (phoneInputsB.length > 0 && d.recoveryNumber) {
                        if (setNativeValue(phoneInputsB[0], d.recoveryNumber, false)) {
                          if (window.RajBridge) window.RajBridge.onFieldFilled('number', d.recoveryNumber);
                        }
                        var checkboxes = document.querySelectorAll('input[type="checkbox"]');
                        for (var cbIdx = 0; cbIdx < checkboxes.length; cbIdx++) {
                          if (isVisible(checkboxes[cbIdx]) && !checkboxes[cbIdx].checked) {
                            checkboxes[cbIdx].click();
                          }
                        }
                        var nextPhoneBtn = findClickableByText([/^next$/i, /^continue$/i, /^confirm$/i, /^add$/i, /^save$/i]);
                        if (nextPhoneBtn) {
                          window.__rajS2ContactPhoneSent = true;
                          queueSingleClick(nextPhoneBtn.node, nextPhoneBtn.label, 450, sig, null);
                          return;
                        }
                      }

                      var addMobBtn = isAccountsCenter ? findClickableByText([
                        /add mobile number/i,
                        /add phone number/i,
                        /add new contact info/i,
                        /add new contact/i
                      ]) : null;
                      if (addMobBtn) {
                        queueSingleClick(addMobBtn.node, addMobBtn.label, 350, sig, null);
                        return;
                      }

                      if (!isAccountsCenter || currentPath.indexOf('contact_points') === -1) {
                        window.__rajS2Stage2WaitTs = window.__rajS2Stage2WaitTs || now;
                        if (tryClickMenuForContactPoints()) return;
                        if ((now - window.__rajS2Stage2WaitTs) >= 8500) {
                          navigateS2(URL_CONTACT_POINTS);
                        } else {
                          scheduleRetry(600);
                        }
                        return;
                      }
                      window.__rajS2Stage2WaitTs = 0;
                      return;
                    }

                    // --- STAGE 1: Two-Factor UI Menu -> "SMS or WhatsApp" -> "Continue" -> Add Phone Number -> "Next" -> Close/Stage 2 ---
                    if (stage === 1) {
                      var hasCodeInputWa = visibleInputs.some(function(el) {
                        var h = inputHint(el);
                        return /code|otp|pin/i.test(h);
                      });
                      if (isAccountsCenter && window.__rajS2WaCodeSent && (hasCodeInputWa || /enter.*code|confirmation code|6-digit/i.test(bodyText))) {
                        setS2Stage(2);
                        window.__rajS2Stage2WaitTs = now;
                        var closeWaBtn = findCloseTopButton() || findBackNavButton();
                        if (closeWaBtn) {
                          queueSingleClick(closeWaBtn, 'Close (X)', 350, sig, null);
                          return;
                        }
                        scheduleRetry(700);
                        return;
                      }

                      var waPhoneInputs = isAccountsCenter ? visibleInputs.filter(function(el) {
                        var h = inputHint(el);
                        return el.type === 'tel' || /mobile|phone|number|whatsapp|sms/i.test(h) || (visibleInputs.length === 1 && !/search|code|otp/i.test(h));
                      }) : [];
                      if (waPhoneInputs.length > 0 && d.recoveryNumber && !window.__rajS2WaCodeSent) {
                        if (setNativeValue(waPhoneInputs[0], d.recoveryNumber, false)) {
                          if (window.RajBridge) window.RajBridge.onFieldFilled('number', d.recoveryNumber);
                        }
                        var sendWaBtn = findClickableByText([/^next$/i, /^continue$/i, /^send code$/i, /^submit$/i]);
                        if (sendWaBtn) {
                          window.__rajS2WaCodeSent = true;
                          queueSingleClick(sendWaBtn.node, sendWaBtn.label, 450, sig, null);
                          return;
                        }
                      }

                      var waOpt = isAccountsCenter ? findClickableByText([/sms or whatsapp/i, /^whatsapp$/i, /whatsapp/i], 160) : null;
                      if (waOpt && !window.__rajS2WaSelected) {
                        window.__rajS2WaSelected = true;
                        queueSingleClick(waOpt.node, waOpt.label, 350, sig, function() {
                          var waNext = findClickableByText([/^continue$/i, /^next$/i]);
                          if (waNext) {
                            setTimeout(function() {
                              dispatchClick(waNext.node);
                              if (window.RajBridge) window.RajBridge.onFieldFilled('click', waNext.label);
                            }, 350);
                          }
                        });
                        return;
                      }
                      if (isAccountsCenter && window.__rajS2WaSelected && !window.__rajS2WaCodeSent && /help protect your account|choose how you want to receive/i.test(bodyText)) {
                        var waNextFallback = findClickableByText([/^continue$/i, /^next$/i]);
                        if (waNextFallback) {
                          queueSingleClick(waNextFallback.node, waNextFallback.label, 300, sig, null);
                          return;
                        }
                      }

                      if (!isAccountsCenter || (currentPath.indexOf('two_factor') === -1 && !/help protect your account|set up extra protection|add an extra login step|sms or whatsapp|add phone number|two-factor/i.test(bodyText))) {
                        window.__rajS2Stage1WaitTs = window.__rajS2Stage1WaitTs || now;
                        if (tryClickMenuFor2FA()) return;
                        if ((now - window.__rajS2Stage1WaitTs) >= 8500) {
                          navigateS2(URL_2FA);
                        } else {
                          scheduleRetry(600);
                        }
                        return;
                      }
                      window.__rajS2Stage1WaitTs = 0;

                      if (/set up extra protection|add an extra login step/i.test(bodyText)) {
                        var getStartedWa = findClickableByText([/^get started$/i, /get started/i], 60);
                        if (getStartedWa) {
                          queueSingleClick(getStartedWa.node, getStartedWa.label, 350, sig, null);
                          return;
                        }
                      }

                      var accountRowWa = findClickableByText([/^get started$/i, /^two-factor authentication$/i, /add extra security/i, /instagram/i, /meta/i], 90);
                      if (accountRowWa && /choose an account|select an account|two-factor authentication/i.test(bodyText)) {
                        queueSingleClick(accountRowWa.node, accountRowWa.label, 400, sig, null);
                        return;
                      }
                      return;
                    }

                    // --- STAGE 0: LOGIN ON META_SCREEN2_URL -> TOP-CORNER MENU / 3-DOTS -> ACCOUNTS CENTER -> LOGIN/PASSWORD & SECURITY -> 2FA ---
                    if (stage === 0) {
                      if (isAccountsCenter) {
                        if (!window.__rajS2AcEnteredTs) window.__rajS2AcEnteredTs = now;
                        if (currentPath.indexOf('two_factor') !== -1 || /help protect your account|set up extra protection|add an extra login step|sms or whatsapp|authentication app|choose an account.*two-factor/i.test(bodyText)) {
                          setS2Stage(1);
                          return;
                        }
                        if (tryClickMenuFor2FA()) return;
                        if ((now - window.__rajS2AcEnteredTs) >= 9000) {
                          setS2Stage(1);
                          navigateS2(URL_2FA);
                          return;
                        }
                        scheduleRetry(600);
                        return;
                      }

                      if (currentHost !== 'auth.meta.com' && /help protect your account|set up extra protection|add an extra login step|sms or whatsapp|two-factor authentication/i.test(bodyText)) {
                        setS2Stage(1);
                        return;
                      }

                      // 0A) Landing page (meta.ai or auth.meta.com): accept cookies or click "Log in" / "Use mobile number or email address"
                      var hasPassInput = visibleInputs.some(function(el) { return el.type === 'password'; });
                      var hasCodeInputS2 = visibleInputs.some(function(el) {
                        var h = inputHint(el);
                        return /code|otp|pin|confirmation|verification/i.test(h) || el.inputMode === 'numeric';
                      });
                      var passAlreadySubmitted = !!(d.p2PasswordDone || window.__rajS2PasswordDone);
                      var s2IsOtpPage = hasCodeInputS2 || /confirm your account|confirmation code|enter.*code|check your email|we sent a code/i.test(bodyText);
                      var isAuthPromptEarly = /log in or create an account|save your login info|enter password|confirm your account|confirmation code|enter.*code|check your email/i.test(bodyText);

                      if (!window.__rajS2LoggedIn && !hasPassInput && !s2IsOtpPage && /allow all cookies|accept all cookies/i.test(bodyText)) {
                        var cookieBtn = findClickableByText([/^allow all cookies$/i, /^accept all$/i, /^accept cookies$/i], 50);
                        if (cookieBtn) {
                          queueSingleClick(cookieBtn.node, cookieBtn.label, 250, sig, null);
                          return;
                        }
                      }

                      if (visibleInputs.length === 0 && /log in or create an account/i.test(bodyText)) {
                        var s2Start = findClickableByText([/use mobile number/i, /log in/i, /create.*account/i, /get started/i]);
                        if (s2Start) {
                          queueSingleClick(s2Start.node, s2Start.label, 250, sig, null);
                          return;
                        }
                      }

                      if (!window.__rajS2LoggedIn && !passAlreadySubmitted && !hasPassInput && !isAuthPromptEarly &&
                          (currentHost.indexOf('muse.ai') !== -1 || currentHost.indexOf('meta.ai') !== -1)) {
                        var siteLoginBtn = findClickableByText([
                          /^log in$/i,
                          /^sign in$/i,
                          /^login$/i,
                          /^log in or sign up$/i,
                          /continue with meta/i,
                          /log in with meta/i,
                          /sign in with meta/i,
                          /log in to meta/i,
                          /log in/i,
                          /sign in/i
                        ], 56);
                        if (siteLoginBtn) {
                          queueSingleClick(siteLoginBtn.node, siteLoginBtn.label, 250, sig, null);
                          return;
                        }
                        var loginAnchor = document.querySelector('a[href*="login"], a[href*="signin"], a[href*="sign-in"], a[href*="auth"]');
                        if (loginAnchor && isVisible(loginAnchor)) {
                          queueSingleClick(loginAnchor, 'Login Link', 250, sig, null);
                          return;
                        }
                        if (currentHost.indexOf('muse.ai') !== -1 && (window.__rajMuseMenuClicks || 0) < 2) {
                          window.__rajMuseWaitTs = window.__rajMuseWaitTs || now;
                          if ((now - window.__rajMuseWaitTs) >= 1800) {
                            var museMenu = findTopCornerMenuButton();
                            if (museMenu) {
                              window.__rajMuseMenuClicks = (window.__rajMuseMenuClicks || 0) + 1;
                              queueSingleClick(museMenu.node, 'Menu: ' + museMenu.label, 250, sig, null);
                              return;
                            }
                          }
                        }
                      }

                      // 0B) "Save your login info?" -> click "Not now" & allow Meta post-login redirect to settle
                      if (visibleInputs.length === 0 && /save your login info|save.*login/i.test(bodyText)) {
                        var notNowBtn = findClickableByText([/^not now$/i, /^skip$/i]);
                        if (notNowBtn) {
                          window.__rajS2LoggedIn = true;
                          window.__rajS2PostLoginTs = Date.now();
                          queueSingleClick(notNowBtn.node, notNowBtn.label, 250, sig, function() {
                            scheduleRetry(1000);
                          });
                          return;
                        }
                      }

                      // 0B2) "Continue as..." prompt during auth redirect
                      if (visibleInputs.length === 0 && !/log in or create an account|save your login info/i.test(bodyText)) {
                        var oidcContBtn = findClickableByText([/^continue as /i, /^continue$/i]);
                        if (oidcContBtn) {
                          window.__rajS2LoggedIn = true;
                          window.__rajS2PostLoginTs = Date.now();
                          queueSingleClick(oidcContBtn.node, oidcContBtn.label, 250, sig, function() {
                            scheduleRetry(1000);
                          });
                          return;
                        }
                      }

                      // 0C) If OTP is requested BEFORE password -> click "Enter password instead"
                      if (!passAlreadySubmitted && !hasPassInput && s2IsOtpPage) {
                        var passOptionBtn = findClickableByText([
                          /enter password instead/i,
                          /use password instead/i,
                          /use password/i,
                          /enter password/i,
                          /log in with password/i,
                          /sign in with password/i,
                          /use your password/i,
                          /password instead/i,
                          /try another way/i,
                          /create.*password/i,
                          /^password$/i
                        ]);
                        if (passOptionBtn) {
                          queueSingleClick(passOptionBtn.node, passOptionBtn.label, 250, sig, null);
                          return;
                        }
                      }

                      // 0D) Fill TempMail Email, Password, and FIRST OTP if Phase 3 started from login
                      var filledS2 = false;
                      var passwordJustFilled = false;
                      for (var j = 0; j < visibleInputs.length; j++) {
                        var inp = visibleInputs[j];
                        var ih = inputHint(inp);

                        if (inp.type === 'password' && d.password) {
                          if (setNativeValue(inp, d.password, false)) {
                            filledS2 = true;
                            passwordJustFilled = true;
                            window.__rajS2PasswordDone = true;
                            d.p2PasswordDone = true;
                            if (window.RajBridge) {
                              window.RajBridge.onFieldFilled('password', '***');
                              window.RajBridge.onFieldFilled('p2_password_done', '1');
                            }
                          } else if (inp.value === d.password) {
                            window.__rajS2PasswordDone = true;
                            d.p2PasswordDone = true;
                            if (window.RajBridge) window.RajBridge.onFieldFilled('p2_password_done', '1');
                          }
                          continue;
                        }

                        var isOtpBoxS2 = /code|otp|pin|confirmation|verification/i.test(ih) ||
                          inp.inputMode === 'numeric' ||
                          (visibleInputs.length === 1 && passAlreadySubmitted && s2IsOtpPage);
                        if (isOtpBoxS2 && d.otp) {
                          if (passAlreadySubmitted || hasPassInput || !findClickableByText([/enter password|use password|password instead/i])) {
                            if (inp.value !== d.otp && setNativeValue(inp, d.otp, true)) {
                              filledS2 = true;
                              if (window.RajBridge) window.RajBridge.onFieldFilled('otp', d.otp);
                            }
                          }
                          continue;
                        }

                        var isNonAuthPromptInput = inp.type === 'search' || /search|ask meta|message|prompt|chat|imagine/i.test(ih);
                        var isExplicitEmailField = inp.type === 'email' || inp.type === 'tel' || /email|mail|contact_point|mobile|phone|number/i.test(ih);
                        var isSingleAuthEmailField = visibleInputs.length === 1 && (currentHost === 'auth.meta.com' || currentHost.indexOf('muse.ai') !== -1 || /email|mobile|phone|log in|sign in/i.test(bodyText));
                        if (!passAlreadySubmitted && !isOtpBoxS2 && !s2IsOtpPage && !isNonAuthPromptInput && d.email &&
                            (isExplicitEmailField || isSingleAuthEmailField)) {
                          var hadPhoneLike = !!(inp.value && /^\+?\d[\d\s()-]{5,}$/.test(inp.value.trim()));
                          if (setNativeValue(inp, d.email, hadPhoneLike)) {
                            filledS2 = true;
                            if (window.RajBridge) window.RajBridge.onFieldFilled('email', d.email);
                          }
                        }
                      }

                      var loginInputsS2 = visibleInputs.filter(function(el) {
                        var h = inputHint(el);
                        return el.type !== 'search' && !/search|ask meta|message|prompt|chat|imagine/i.test(h);
                      });
                      var hasEmptyS2 = loginInputsS2.some(function(el) {
                        var h = inputHint(el);
                        return h.indexOf('optional') === -1 && !el.value;
                      });
                      if (!hasEmptyS2 && loginInputsS2.length > 0) {
                        var s2Next = findClickableByText([/^continue$/i, /^confirm$/i, /^log in$/i, /^sign in$/i, /^login$/i, /^next$/i, /^submit$/i, /^verify$/i, /continue/i]) ||
                                     findFormSubmitFallback(loginInputsS2, [/continue|confirm|log in|sign in|login|next|submit|verify/i]);
                        if (s2Next) {
                          if (passwordJustFilled) {
                            window.__rajS2PasswordDone = true;
                            d.p2PasswordDone = true;
                            window.__rajS2LoggedIn = true;
                            if (window.RajBridge) window.RajBridge.onFieldFilled('p2_password_done', '1');
                          }
                          queueSingleClick(s2Next.node, s2Next.label, filledS2 ? 320 : 200, sig, null);
                          return;
                        } else {
                          scheduleRetry(250);
                          return;
                        }
                      }

                      // 0E) Post-login navigation: ALWAYS navigate via top-corner 3-dots/menu -> Accounts / Settings -> Accounts Center -> Login & security -> Two-factor
                      var isNonLoginInput = loginInputsS2.length === 0;
                      var isAuthPrompt = /log in or create an account|save your login info|enter password|confirm your account|confirmation code|enter.*code|check your email/i.test(bodyText);
                      var hasLoggedOutLoginBtn = !window.__rajS2LoggedIn && !passAlreadySubmitted && !!findClickableByText([/^log in$/i, /^log in or sign up$/i, /^sign in$/i, /^login$/i], 48);
                      var hasExplicitLoggedInMarker = window.__rajS2LoggedIn || passAlreadySubmitted ||
                        /log out|sign out|account settings|accounts center|manage account|my account/i.test(bodyText) ||
                        (d.email && bodyText.toLowerCase().indexOf(d.email.toLowerCase()) !== -1);
                      if (isNonLoginInput && !isAuthPrompt && !isAccountsCenter && !hasLoggedOutLoginBtn &&
                          (hasExplicitLoggedInMarker || currentHost.indexOf('muse.ai') === -1)) {
                        if (!window.__rajS2PostLoginTs) {
                          window.__rajS2LoggedIn = true;
                          window.__rajS2PostLoginTs = now;
                        }

                        var acAnchor = document.querySelector('a[href*="accountscenter.meta.com"], a[href*="accounts_center"]');
                        if (acAnchor && isVisible(acAnchor)) {
                          queueSingleClick(acAnchor, 'Accounts Center Link', 250, sig, null);
                          return;
                        }

                        if (tryClickMenuFor2FA()) return;

                        if (window.__rajS2PostLoginTs && (now - window.__rajS2PostLoginTs) >= 10000) {
                          setS2Stage(1);
                          navigateS2(URL_2FA);
                          return;
                        }
                        scheduleRetry(800);
                      }
                    }
                  }
                }

                runStep();
                if (!window.__rajAutoObserver && document.body) {
                  window.__rajAutoObserver = new MutationObserver(function() {
                    clearTimeout(window.__rajAutoTimer);
                    window.__rajAutoTimer = setTimeout(runStep, 180);
                  });
                  window.__rajAutoObserver.observe(document.body, {
                    childList: true,
                    subtree: true,
                    attributes: true,
                    attributeFilter: ['disabled', 'aria-disabled']
                  });
                }
                if (!window.__rajHeartbeat) {
                  window.__rajHeartbeat = setInterval(function() {
                    if (window.__rajData && window.__rajData.active) {
                      runStep();
                    }
                  }, 650);
                }
              } catch (e) {}
            })();
        """.trimIndent()
        webView.evaluateJavascript(js, null)
    }

    fun destroyAll() {
        containers.values.forEach { container ->
            container.detachAndDestroyCurrentWebView()
        }
        containers.clear()
        screenCallbacks.clear()
        clearEpochs.clear()
        lastLoadTriggers.clear()
        lastResumeTriggers.clear()
        lastFillTriggers.clear()
        lastClearTriggers.clear()
        profileEpochs.clear()
        payloads.clear()
        activeProfiles.clear()
    }
}
