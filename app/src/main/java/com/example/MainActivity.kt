package com.example

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.AccountRepository
import com.example.data.AppConstants
import com.example.data.local.AppDatabase
import com.example.data.local.PreferencesRepository
import com.example.ui.ActiveModal
import com.example.ui.MainViewModel
import com.example.ui.UiEffect
import com.example.ui.components.MultiScreenWorkspace
import com.example.ui.components.TopWorkspaceBar
import com.example.ui.components.WorkspaceDrawerOverlay
import com.example.ui.components.WorkspaceModalHost
import com.example.ui.components.rememberWebViewPool
import com.example.ui.theme.NotoSansBengaliFontFamily
import com.example.ui.theme.RajInstaToolsTheme
import com.example.util.XlsxExporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val db = AppDatabase.getInstance(applicationContext)
        val prefs = PreferencesRepository(applicationContext)
        val repository = AccountRepository(db.savedAccountDao(), prefs)
        val factory = MainViewModel.Factory(repository)

        setContent {
            val viewModel: MainViewModel = viewModel(factory = factory)
            RajInstaToolsApp(viewModel = viewModel)
        }
    }
}

@Composable
fun RajInstaToolsApp(viewModel: MainViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val webViewPool = rememberWebViewPool()

    var toastMessage by remember { mutableStateOf<String?>(null) }
    var toastTrigger by remember { mutableStateOf(0L) }

    LaunchedEffect(uiState.isDarkTheme) {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            val uiModeManager = context.getSystemService(android.app.UiModeManager::class.java)
            uiModeManager?.setApplicationNightMode(
                if (uiState.isDarkTheme) android.app.UiModeManager.MODE_NIGHT_YES
                else android.app.UiModeManager.MODE_NIGHT_NO
            )
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        )
    ) { uri ->
        if (uri != null) {
            val snapshotAccounts = uiState.savedAccounts
            val snapshotFormat = uiState.sheetFormat
            scope.launch {
                val result = runCatching {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            XlsxExporter.writeXlsx(out, snapshotAccounts, snapshotFormat)
                        } ?: error("Output stream unavailable")
                    }
                }
                if (result.isSuccess) {
                    viewModel.notifyExportSuccess()
                } else {
                    viewModel.notifyExportError(result.exceptionOrNull()?.localizedMessage ?: "Error")
                }
            }
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is UiEffect.ShowToast -> {
                    toastMessage = effect.message
                    toastTrigger = System.nanoTime()
                }
                is UiEffect.LaunchXlsxExport -> {
                    exportLauncher.launch(effect.suggestedName)
                }
                is UiEffect.CopyToClipboard -> {
                    val clipboard =
                        context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    clipboard?.setPrimaryClip(ClipData.newPlainText(effect.label, effect.text))
                }
                is UiEffect.ClearAllWebViewCookies -> {
                    webViewPool.clearAllIsolatedProfiles(effect.inactiveOnlyAbove)
                }
                is UiEffect.AutoSaveCompletedAccount -> {
                    viewModel.autoSaveCompletedAccount(effect.screenIndex) { idx ->
                        webViewPool.getCookiesForScreen(idx)
                    }
                }
                UiEffect.OpenTelegram -> {
                    runCatching {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(AppConstants.TELEGRAM_URL))
                        context.startActivity(intent)
                    }
                }
            }
        }
    }

    LaunchedEffect(toastTrigger) {
        if (toastMessage != null) {
            delay(2_200L)
            toastMessage = null
        }
    }

    BackHandler(
        enabled = uiState.isDrawerOpen || uiState.activeModal != ActiveModal.NONE
    ) {
        if (uiState.isDrawerOpen) {
            viewModel.setDrawerOpen(false)
        } else if (uiState.activeModal != ActiveModal.NONE) {
            viewModel.closeModal()
        }
    }

    RajInstaToolsTheme(darkTheme = uiState.isDarkTheme) {
        Box(modifier = Modifier.fillMaxSize()) {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    TopWorkspaceBar(
                        uiState = uiState,
                        onToggleTheme = viewModel::toggleTheme,
                        onOpenCountry = { viewModel.openModal(ActiveModal.COUNTRY) },
                        onRegenerateNumber = viewModel::regenerateRandomNumber,
                        onOpenPassword = { viewModel.openModal(ActiveModal.PASSWORD) },
                        onOpenMenu = { viewModel.setDrawerOpen(true) },
                        onToggleProxy = viewModel::toggleProxy,
                        onOpenProxySetup = { viewModel.openModal(ActiveModal.PROXY) },
                        onClearAll = viewModel::clearAllScreens,
                        onSaveAccount = {
                            viewModel.saveCurrentAccount { screenIdx ->
                                webViewPool.getCookiesForScreen(screenIdx)
                            }
                        },
                        onViewAccounts = { viewModel.openModal(ActiveModal.VIEW_ACCOUNTS) },
                        onDownload = viewModel::requestDownload,
                        onAccountCountChanged = viewModel::updateAccountCountInput,
                        onStepAccountCount = viewModel::stepAccountCount,
                        onSelectScreenCount = viewModel::selectScreenCount,
                        onStartAll = viewModel::startAllScreens
                    )

                    MultiScreenWorkspace(
                        uiState = uiState,
                        webViewPool = webViewPool,
                        onSelectActiveScreen = viewModel::setActiveScreen,
                        onClearSingleScreen = viewModel::clearSingleScreen,
                        onReloadScreen = viewModel::reloadScreen,
                        onResumeOrStartScreen = viewModel::resumeOrStartScreen,
                        onScreenProgress = viewModel::updateScreenProgress,
                        onWebPageLoaded = viewModel::onWebPageLoaded,
                        onWebFieldFilled = viewModel::onWebFieldFilled,
                        onTwoFaDetected = viewModel::onTwoFaDetected,
                        onCheckOtp = { viewModel.checkOtpNow(silentIfEmpty = false) },
                        onToggleAutoPoll = viewModel::toggleAutoPollOtp,
                        onNewTempMail = viewModel::generateNewTempMail,
                        onOpenTempMailConfig = { viewModel.openModal(ActiveModal.TEMP_MAIL) },
                        onCopyText = viewModel::copyText,
                        onClearLogs = viewModel::clearLogs,
                        modifier = Modifier
                            .fillMaxSize()
                            .weight(1f)
                    )
                }
            }

            WorkspaceModalHost(
                uiState = uiState,
                onDismiss = viewModel::closeModal,
                onCountryQueryChange = viewModel::updateCountryQuery,
                onSelectCountry = viewModel::selectCountry,
                onSavePasswordAndTwoFa = viewModel::savePasswordAndTwoFa,
                onSaveProxy = viewModel::saveProxyConfig,
                onSaveTempMail = viewModel::saveTempMailConfig,
                onSelectSheetFormat = viewModel::selectSheetFormat,
                onSelectActiveScreen = viewModel::setActiveScreen,
                onSelectUserAgent = viewModel::selectUserAgentProfile,
                onToggleAutoRotateUa = viewModel::toggleAutoRotateUserAgent,
                onRotateDevicesNow = viewModel::rotateAllDeviceProfiles,
                onClearBrowserCookies = viewModel::clearBrowserCookiesOnly,
                onDeleteAccount = viewModel::deleteAccount,
                onClearAllAccounts = viewModel::clearAllSavedAccounts,
                onCopyText = viewModel::copyText,
                onDownload = viewModel::requestDownload
            )

            WorkspaceDrawerOverlay(
                isOpen = uiState.isDrawerOpen,
                onClose = { viewModel.setDrawerOpen(false) },
                onOpenSheetFormat = { viewModel.openModal(ActiveModal.SHEET_FORMAT) },
                onOpenRecoverySheet = { viewModel.openModal(ActiveModal.VIEW_ACCOUNTS) },
                onOpenBrowserSettings = { viewModel.openModal(ActiveModal.BROWSER_SETTINGS) },
                onOpenTelegram = viewModel::openTelegram
            )

            // Floating Toast Pill
            AnimatedVisibility(
                visible = toastMessage != null,
                enter = fadeIn() + slideInVertically(initialOffsetY = { it / 2 }),
                exit = fadeOut() + slideOutVertically(targetOffsetY = { it / 2 }),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 24.dp, start = 20.dp, end = 20.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shadowElevation = 10.dp,
                    modifier = Modifier
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                ) {
                    Text(
                        text = toastMessage.orEmpty(),
                        fontFamily = NotoSansBengaliFontFamily,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(horizontal = 18.dp, vertical = 11.dp)
                    )
                }
            }
        }
    }
}
