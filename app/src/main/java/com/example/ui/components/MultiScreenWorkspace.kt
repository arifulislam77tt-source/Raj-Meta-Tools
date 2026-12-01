package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.MarkEmailRead
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.data.AppConstants
import com.example.ui.LogEntry
import com.example.ui.LogLevel
import com.example.ui.MainUiState
import com.example.ui.ScreenRuntimeState
import com.example.ui.theme.AccentCyan
import com.example.ui.theme.DarkBg
import com.example.ui.theme.DarkLine
import com.example.ui.theme.DarkMuted
import com.example.ui.theme.DarkPanel
import com.example.ui.theme.DarkPanelElevated
import com.example.ui.theme.DarkText
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StartGreenBottom
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StatusGreenBright
import com.example.ui.theme.StatusRed

@Composable
fun rememberWebViewPool(): WebViewPool {
    val context = LocalContext.current
    val pool = remember { WebViewPool(context) }
    DisposableEffect(pool) {
        onDispose {
            pool.destroyAll()
        }
    }
    return pool
}

@Composable
fun MultiScreenWorkspace(
    uiState: MainUiState,
    webViewPool: WebViewPool,
    onSelectActiveScreen: (Int) -> Unit,
    onClearSingleScreen: (Int) -> Unit,
    onReloadScreen: (Int) -> Unit,
    onResumeOrStartScreen: (Int) -> Unit,
    onScreenProgress: (Int, Int) -> Unit,
    onWebPageLoaded: (Int, String) -> Unit,
    onWebFieldFilled: (Int, String, String) -> Unit,
    onTwoFaDetected: (Int, String) -> Unit,
    onCheckOtp: () -> Unit,
    onToggleAutoPoll: () -> Unit,
    onNewTempMail: () -> Unit,
    onOpenTempMailConfig: () -> Unit,
    onCopyText: (String, String) -> Unit,
    onClearLogs: () -> Unit,
    modifier: Modifier = Modifier
) {
    LaunchedEffect(uiState.proxyOn, uiState.proxyConfig) {
        webViewPool.syncProxy(uiState.proxyOn, uiState.proxyConfig)
    }

    fun buildPayload(index: Int): AutofillPayload {
        val s = uiState.screenAt(index)
        return AutofillPayload(
            number = s.generatedNumber,
            recoveryNumber = s.generatedNumber,
            birthDay = s.birthDay,
            birthMonth = s.birthMonth,
            birthYear = s.birthYear,
            email = s.tempMailAddress.ifBlank { uiState.tempMailUser },
            password = uiState.masterPassword,
            latestOtp = s.firstOtp,
            twoFaSecret = s.capturedTwoFa.ifBlank { uiState.twoFaSecret },
            phase = s.phase,
            s2Stage = s.s2Stage,
            p2PasswordDone = s.p2PasswordDone,
            isAutomationActive = s.isAutomationActive,
            deviceProfile = s.deviceProfile
        )
    }

    val screenCount = uiState.activeScreenCount.coerceIn(1, 4)

    @Composable
    fun ScreenCard(index: Int, cardModifier: Modifier) {
        ScreenViewportCard(
            screenIndex = index,
            isSelectedActive = uiState.activeScreenIndex == index,
            state = uiState.screenAt(index),
            payload = buildPayload(index),
            webViewPool = webViewPool,
            onClearThisScreen = {
                onSelectActiveScreen(index)
                onClearSingleScreen(index)
            },
            onReload = {
                onSelectActiveScreen(index)
                onReloadScreen(index)
            },
            onResumeOrStart = {
                onSelectActiveScreen(index)
                onResumeOrStartScreen(index)
            },
            onProgress = { onScreenProgress(index, it) },
            onPageLoaded = onWebPageLoaded,
            onFieldFilled = onWebFieldFilled,
            onTwoFaDetected = onTwoFaDetected,
            modifier = cardModifier.testTag("screen_${index}_card")
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Dynamic 1 / 2 / 3 / 4 Screen Workspace
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(5.4f)
        ) {
            when (screenCount) {
                1 -> {
                    ScreenCard(
                        index = 1,
                        cardModifier = Modifier.fillMaxSize()
                    )
                }
                2 -> {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ScreenCard(
                            index = 1,
                            cardModifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                        ScreenCard(
                            index = 2,
                            cardModifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                }
                3 -> {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ScreenCard(
                                index = 1,
                                cardModifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                            ScreenCard(
                                index = 2,
                                cardModifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }
                        ScreenCard(
                            index = 3,
                            cardModifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        )
                    }
                }
                else -> {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ScreenCard(
                                index = 1,
                                cardModifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                            ScreenCard(
                                index = 2,
                                cardModifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ScreenCard(
                                index = 3,
                                cardModifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                            ScreenCard(
                                index = 4,
                                cardModifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }
                    }
                }
            }
        }

        // Bottom Console: Live OTP & Activity Log
        LogConsoleScreen3(
            uiState = uiState,
            onCycleActiveScreen = {
                val next = if (uiState.activeScreenIndex >= screenCount) 1 else uiState.activeScreenIndex + 1
                onSelectActiveScreen(next)
            },
            onCheckOtp = onCheckOtp,
            onToggleAutoPoll = onToggleAutoPoll,
            onNewTempMail = onNewTempMail,
            onOpenTempMailConfig = onOpenTempMailConfig,
            onCopyText = onCopyText,
            onClearLogs = onClearLogs,
            modifier = Modifier
                .fillMaxWidth()
                .weight(2.0f)
                .testTag("log_console_card")
        )
    }
}

@Composable
private fun ScreenViewportCard(
    screenIndex: Int,
    isSelectedActive: Boolean,
    state: ScreenRuntimeState,
    payload: AutofillPayload,
    webViewPool: WebViewPool,
    onClearThisScreen: () -> Unit,
    onReload: () -> Unit,
    onResumeOrStart: () -> Unit,
    onProgress: (Int) -> Unit,
    onPageLoaded: (Int, String) -> Unit,
    onFieldFilled: (Int, String, String) -> Unit,
    onTwoFaDetected: (Int, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(8.dp)
    val borderColor = when {
        state.isAutomationActive -> StatusGreenBright
        isSelectedActive -> AccentCyan
        state.isRunning -> StatusGreen
        else -> DarkLine
    }
    val density = LocalDensity.current.density

    LaunchedEffect(
        state.loadTrigger,
        state.resumeTrigger,
        state.autofillTrigger,
        state.clearSessionTrigger,
        state.url,
        payload
    ) {
        webViewPool.syncState(
            screenIndex = screenIndex,
            state = state,
            payload = payload,
            onProgress = onProgress,
            onPageLoaded = onPageLoaded,
            onFieldFilled = onFieldFilled,
            onTwoFaDetected = onTwoFaDetected
        )
    }

    Column(
        modifier = modifier
            .clip(shape)
            .background(DarkPanel)
            .border(if (isSelectedActive) 1.5.dp else 1.dp, borderColor, shape)
    ) {
        // Slim full-width 3-button control bar: [Red Clear Web] [Blue Refresh] [Green Start/Resume]
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(DarkPanelElevated)
                .padding(horizontal = 3.dp, vertical = 3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left: Red Clear Web (ONLY this screen)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(24.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(Color(0xFFDC2626))
                    .clickable(onClick = onClearThisScreen)
                    .testTag("screen_${screenIndex}_clear_btn"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Clear Web Screen $screenIndex",
                    tint = Color.White,
                    modifier = Modifier.size(14.dp)
                )
            }

            // Middle: Blue Refresh
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(24.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(Color(0xFF2563EB))
                    .clickable(onClick = onReload)
                    .testTag("screen_${screenIndex}_reload_btn"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "Refresh Screen $screenIndex",
                    tint = Color.White,
                    modifier = Modifier.size(14.dp)
                )
            }

            // Right: Green Start / Resume
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(24.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(if (state.isAutomationActive) Color(0xFF22C55E) else Color(0xFF16A34A))
                    .clickable(onClick = onResumeOrStart)
                    .testTag("screen_${screenIndex}_resume_btn"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Start Screen $screenIndex",
                    tint = Color.White,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
        HorizontalDivider(color = DarkLine, thickness = 1.dp)

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(DarkBg)
        ) {
            val containerWidthPx = constraints.maxWidth
            val containerHeightPx = constraints.maxHeight
            val isBlank = state.url == AppConstants.ABOUT_BLANK
            if (!isBlank) {
                AndroidView(
                    factory = {
                        webViewPool.getOrCreateContainer(
                            screenIndex = screenIndex,
                            onProgress = onProgress,
                            onPageLoaded = onPageLoaded,
                            onFieldFilled = onFieldFilled,
                            onTwoFaDetected = onTwoFaDetected
                        ).apply {
                            updateViewportDimensions(containerWidthPx, containerHeightPx, density)
                        }
                    },
                    update = { container ->
                        container.updateViewportDimensions(containerWidthPx, containerHeightPx, density)
                    },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(DarkBg),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "S$screenIndex",
                        color = DarkMuted,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            if (state.isRunning && state.progress in 1..99) {
                LinearProgressIndicator(
                    progress = { state.progress / 100f },
                    color = AccentCyan,
                    trackColor = Color.Transparent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .align(Alignment.TopCenter)
                )
            }
        }
    }
}

@Composable
private fun LogConsoleScreen3(
    uiState: MainUiState,
    onCycleActiveScreen: () -> Unit,
    onCheckOtp: () -> Unit,
    onToggleAutoPoll: () -> Unit,
    onNewTempMail: () -> Unit,
    onOpenTempMailConfig: () -> Unit,
    onCopyText: (String, String) -> Unit,
    onClearLogs: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(10.dp)
    val borderColor = if (uiState.latestOtp != null) StatusGreen else DarkLine

    Column(
        modifier = modifier
            .clip(shape)
            .background(DarkPanel)
            .border(1.dp, borderColor, shape)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(DarkPanelElevated)
                .padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Terminal,
                contentDescription = null,
                tint = AccentCyan,
                modifier = Modifier.size(14.dp)
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(5.dp))
                    .background(DarkBg)
                    .border(1.dp, AccentCyan.copy(alpha = 0.6f), RoundedCornerShape(5.dp))
                    .clickable(onClick = onCycleActiveScreen)
                    .padding(horizontal = 5.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "S${uiState.activeScreenIndex}",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = AccentCyan
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(6.dp))
                    .background(DarkBg)
                    .border(1.dp, DarkLine, RoundedCornerShape(6.dp))
                    .clickable(onClick = onOpenTempMailConfig)
                    .padding(horizontal = 7.dp, vertical = 4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.MarkEmailRead,
                    contentDescription = "TempMail",
                    tint = StatusGreenBright,
                    modifier = Modifier.size(12.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = uiState.tempMailUser,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.5.sp,
                    color = DarkText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }

            ConsoleMiniIconBtn(
                icon = Icons.Rounded.ContentCopy,
                contentDescription = "Copy TempMail",
                tint = AccentCyan,
                onClick = { onCopyText("TempMail", uiState.tempMailUser) }
            )

            ConsoleChipButton(
                label = "New",
                bg = DarkBg,
                border = DarkLine,
                textColor = DarkText,
                onClick = onNewTempMail
            )

            ConsoleChipButton(
                label = if (uiState.autoPollOtp) "Auto ON" else "Auto",
                bg = if (uiState.autoPollOtp) Color(0xFF123B26) else DarkBg,
                border = if (uiState.autoPollOtp) StatusGreen else DarkLine,
                textColor = if (uiState.autoPollOtp) StatusGreenBright else DarkMuted,
                onClick = onToggleAutoPoll
            )

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFF143A5E))
                    .border(1.dp, AccentCyan, RoundedCornerShape(6.dp))
                    .clickable(enabled = !uiState.isCheckingOtp, onClick = onCheckOtp)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
                    .testTag("btn_check_otp"),
                contentAlignment = Alignment.Center
            ) {
                if (uiState.isCheckingOtp) {
                    CircularProgressIndicator(
                        color = AccentCyan,
                        strokeWidth = 1.8.dp,
                        modifier = Modifier.size(13.dp)
                    )
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Autorenew,
                            contentDescription = "Check OTP",
                            tint = AccentCyan,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "OTP",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            }

            ConsoleMiniIconBtn(
                icon = Icons.Rounded.DeleteOutline,
                contentDescription = "Clear Log",
                tint = DarkMuted,
                onClick = onClearLogs
            )
        }

        HorizontalDivider(color = DarkLine, thickness = 1.dp)

        if (!uiState.latestOtp.isNullOrBlank()) {
            Surface(
                color = Color(0xFF103320),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onCopyText("OTP", uiState.latestOtp) }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "OTP CODE: ${uiState.latestOtp}",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = StatusGreenBright
                    )
                    Text(
                        text = "Tap to copy",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.sp,
                        color = Color(0xFFA7F3D0)
                    )
                }
            }
            HorizontalDivider(color = StatusGreen.copy(alpha = 0.4f), thickness = 1.dp)
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(DarkBg)
                .padding(horizontal = 8.dp, vertical = 5.dp)
        ) {
            if (uiState.logs.isEmpty()) {
                Text(
                    text = "Screen 3 • Live Activity & OTP Log",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 11.5.sp,
                    color = DarkMuted,
                    modifier = Modifier.align(Alignment.Center)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    items(uiState.logs, key = { it.id }) { entry ->
                        LogRowItem(
                            entry = entry,
                            onCopyHighlight = { value -> onCopyText(entry.source, value) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LogRowItem(
    entry: LogEntry,
    onCopyHighlight: (String) -> Unit
) {
    val badgeColor = when (entry.level) {
        LogLevel.INFO -> AccentCyan
        LogLevel.SUCCESS -> StatusGreenBright
        LogLevel.OTP -> Color(0xFF34D399)
        LogLevel.WARN -> StatusAmber
        LogLevel.ERROR -> StatusRed
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (entry.highlightValue != null) {
                    Modifier.clickable { onCopyHighlight(entry.highlightValue) }
                } else {
                    Modifier
                }
            ),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = entry.timestamp,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 10.sp,
            color = DarkMuted
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = "[${entry.source}]",
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = badgeColor
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = entry.message,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 10.5.sp,
            color = if (entry.level == LogLevel.OTP) StatusGreenBright else DarkText,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun ConsoleChipButton(
    label: String,
    bg: Color,
    border: Color,
    textColor: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 7.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = textColor
        )
    }
}

@Composable
private fun ConsoleMiniIconBtn(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(24.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(DarkBg)
            .border(1.dp, DarkLine, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(13.dp)
        )
    }
}
