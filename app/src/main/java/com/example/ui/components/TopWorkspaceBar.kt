package com.example.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.MainUiState
import com.example.ui.theme.AccentCyan
import com.example.ui.theme.AmberBottom
import com.example.ui.theme.AmberTop
import com.example.ui.theme.BlueBottom
import com.example.ui.theme.BlueTop
import com.example.ui.theme.DarkTeamBg
import com.example.ui.theme.EmeraldBottom
import com.example.ui.theme.EmeraldTop
import com.example.ui.theme.IndigoBottom
import com.example.ui.theme.IndigoTop
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LightTeamBg
import com.example.ui.theme.NotoSansBengaliFontFamily
import com.example.ui.theme.ProxyOffBottom
import com.example.ui.theme.ProxyOffTop
import com.example.ui.theme.ProxyOnBottom
import com.example.ui.theme.ProxyOnTop
import com.example.ui.theme.PurpleBottom
import com.example.ui.theme.PurpleTop
import com.example.ui.theme.RedBottom
import com.example.ui.theme.RedTop
import com.example.ui.theme.StartGreenBottom
import com.example.ui.theme.StartGreenTop
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StatusGreenBright
import com.example.ui.theme.TealBottom
import com.example.ui.theme.TealTop

@Composable
fun TopWorkspaceBar(
    uiState: MainUiState,
    onToggleTheme: () -> Unit,
    onOpenCountry: () -> Unit,
    onRegenerateNumber: () -> Unit,
    onOpenPassword: () -> Unit,
    onOpenMenu: () -> Unit,
    onToggleProxy: () -> Unit,
    onOpenProxySetup: () -> Unit,
    onClearAll: () -> Unit,
    onSaveAccount: () -> Unit,
    onViewAccounts: () -> Unit,
    onDownload: () -> Unit,
    onAccountCountChanged: (String) -> Unit,
    onStepAccountCount: (Int) -> Unit,
    onSelectScreenCount: (Int) -> Unit,
    onStartAll: () -> Unit
) {
    val headerBg = if (uiState.isDarkTheme) DarkTeamBg else LightTeamBg

    Column(modifier = Modifier.fillMaxWidth()) {
        // Header 1: Brand Bar, Active Number Pill, & Theme Star
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(headerBg)
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(
                            if (uiState.anyScreenRunning) {
                                StatusGreen
                            } else {
                                AccentCyan
                            }
                        )
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.brand_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontSize = 16.sp,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                if (uiState.generatedNumber.isNotBlank()) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .border(
                                1.dp,
                                AccentCyan.copy(alpha = 0.6f),
                                RoundedCornerShape(20.dp)
                            )
                            .clickable(onClick = onRegenerateNumber)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Casino,
                                contentDescription = "New random number",
                                tint = StatusGreenBright,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = uiState.generatedNumber,
                                style = MaterialTheme.typography.bodySmall,
                                fontSize = 11.sp,
                                color = AccentCyan,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                } else if (!uiState.selectedCountry.isNullOrBlank()) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.border(
                            1.dp,
                            MaterialTheme.colorScheme.outline,
                            RoundedCornerShape(20.dp)
                        )
                    ) {
                        Text(
                            text = uiState.selectedCountry,
                            style = MaterialTheme.typography.bodySmall,
                            color = AccentCyan,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            IconButton(
                onClick = onToggleTheme,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("theme_toggle_button")
            ) {
                Icon(
                    imageVector = if (uiState.isDarkTheme) Icons.Rounded.Star else Icons.Rounded.NightsStay,
                    contentDescription = stringResource(R.string.cd_toggle_theme),
                    tint = if (uiState.isDarkTheme) Color(0xFFFFD54F) else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline, thickness = 1.dp)

        // Header 2: 8 Action Buttons
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(horizontal = 10.dp, vertical = 7.dp)
        ) {
            val useSingleRow = maxWidth >= 680.dp
            if (useSingleRow) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    ActionButtonsList(
                        uiState = uiState,
                        modifier = Modifier.weight(1f),
                        onOpenCountry = onOpenCountry,
                        onOpenPassword = onOpenPassword,
                        onOpenMenu = onOpenMenu,
                        onToggleProxy = onToggleProxy,
                        onOpenProxySetup = onOpenProxySetup,
                        onClearAll = onClearAll,
                        onSaveAccount = onSaveAccount,
                        onViewAccounts = onViewAccounts,
                        onDownload = onDownload
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        GradientActionButton(
                            label = stringResource(R.string.btn_country),
                            icon = Icons.Rounded.Public,
                            topColor = BlueTop,
                            bottomColor = BlueBottom,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("btn_country"),
                            onClick = onOpenCountry
                        )
                        GradientActionButton(
                            label = stringResource(R.string.btn_password),
                            icon = Icons.Rounded.Lock,
                            topColor = PurpleTop,
                            bottomColor = PurpleBottom,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("btn_password"),
                            onClick = onOpenPassword
                        )
                        GradientActionButton(
                            label = stringResource(R.string.btn_menu),
                            icon = Icons.Rounded.Menu,
                            topColor = IndigoTop,
                            bottomColor = IndigoBottom,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("btn_menu"),
                            onClick = onOpenMenu
                        )
                        ProxyActionButton(
                            proxyOn = uiState.proxyOn,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("btn_proxy"),
                            onClick = onToggleProxy,
                            onLongClick = onOpenProxySetup
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        GradientActionButton(
                            label = stringResource(R.string.btn_clear_all),
                            icon = Icons.Rounded.DeleteSweep,
                            topColor = RedTop,
                            bottomColor = RedBottom,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("btn_clear_all"),
                            onClick = onClearAll
                        )
                        GradientActionButton(
                            label = stringResource(R.string.btn_save),
                            icon = Icons.Rounded.Save,
                            topColor = TealTop,
                            bottomColor = TealBottom,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("btn_save"),
                            onClick = onSaveAccount
                        )
                        GradientActionButton(
                            label = if (uiState.savedAccounts.isNotEmpty()) {
                                "${stringResource(R.string.btn_view)} (${uiState.savedAccounts.size})"
                            } else {
                                stringResource(R.string.btn_view)
                            },
                            icon = Icons.Rounded.Visibility,
                            topColor = AmberTop,
                            bottomColor = AmberBottom,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("btn_view"),
                            onClick = onViewAccounts
                        )
                        GradientActionButton(
                            label = stringResource(R.string.btn_download),
                            icon = Icons.Rounded.Download,
                            topColor = EmeraldTop,
                            bottomColor = EmeraldBottom,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("btn_download"),
                            onClick = onDownload
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline, thickness = 1.dp)

        // Header 3: Control Row (1-4 Screen selector + Start button)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(9.dp))
                    .background(MaterialTheme.colorScheme.background)
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.outline,
                        RoundedCornerShape(9.dp)
                    )
                    .padding(horizontal = 9.dp, vertical = 4.dp)
            ) {
                Text(
                    text = stringResource(R.string.screen_count_label),
                    fontFamily = NotoSansBengaliFontFamily,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                for (countOption in 1..4) {
                    val isSelected = uiState.activeScreenCount == countOption
                    Box(
                        modifier = Modifier
                            .size(width = 34.dp, height = 34.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(
                                if (isSelected) AccentCyan.copy(alpha = 0.22f)
                                else MaterialTheme.colorScheme.surfaceVariant
                            )
                            .border(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) AccentCyan else MaterialTheme.colorScheme.outline,
                                shape = RoundedCornerShape(7.dp)
                            )
                            .clickable { onSelectScreenCount(countOption) }
                            .testTag("screen_count_btn_$countOption"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = countOption.toString(),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isSelected) AccentCyan else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            StartActionButton(
                onClick = onStartAll,
                modifier = Modifier.testTag("btn_start")
            )
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline, thickness = 1.dp)
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.ActionButtonsList(
    uiState: MainUiState,
    modifier: Modifier,
    onOpenCountry: () -> Unit,
    onOpenPassword: () -> Unit,
    onOpenMenu: () -> Unit,
    onToggleProxy: () -> Unit,
    onOpenProxySetup: () -> Unit,
    onClearAll: () -> Unit,
    onSaveAccount: () -> Unit,
    onViewAccounts: () -> Unit,
    onDownload: () -> Unit
) {
    GradientActionButton(
        label = stringResource(R.string.btn_country),
        icon = Icons.Rounded.Public,
        topColor = BlueTop,
        bottomColor = BlueBottom,
        modifier = modifier.testTag("btn_country"),
        onClick = onOpenCountry
    )
    GradientActionButton(
        label = stringResource(R.string.btn_password),
        icon = Icons.Rounded.Lock,
        topColor = PurpleTop,
        bottomColor = PurpleBottom,
        modifier = modifier.testTag("btn_password"),
        onClick = onOpenPassword
    )
    GradientActionButton(
        label = stringResource(R.string.btn_menu),
        icon = Icons.Rounded.Menu,
        topColor = IndigoTop,
        bottomColor = IndigoBottom,
        modifier = modifier.testTag("btn_menu"),
        onClick = onOpenMenu
    )
    ProxyActionButton(
        proxyOn = uiState.proxyOn,
        modifier = modifier.testTag("btn_proxy"),
        onClick = onToggleProxy,
        onLongClick = onOpenProxySetup
    )
    GradientActionButton(
        label = stringResource(R.string.btn_clear_all),
        icon = Icons.Rounded.DeleteSweep,
        topColor = RedTop,
        bottomColor = RedBottom,
        modifier = modifier.testTag("btn_clear_all"),
        onClick = onClearAll
    )
    GradientActionButton(
        label = stringResource(R.string.btn_save),
        icon = Icons.Rounded.Save,
        topColor = TealTop,
        bottomColor = TealBottom,
        modifier = modifier.testTag("btn_save"),
        onClick = onSaveAccount
    )
    GradientActionButton(
        label = if (uiState.savedAccounts.isNotEmpty()) {
            "${stringResource(R.string.btn_view)} (${uiState.savedAccounts.size})"
        } else {
            stringResource(R.string.btn_view)
        },
        icon = Icons.Rounded.Visibility,
        topColor = AmberTop,
        bottomColor = AmberBottom,
        modifier = modifier.testTag("btn_view"),
        onClick = onViewAccounts
    )
    GradientActionButton(
        label = stringResource(R.string.btn_download),
        icon = Icons.Rounded.Download,
        topColor = EmeraldTop,
        bottomColor = EmeraldBottom,
        modifier = modifier.testTag("btn_download"),
        onClick = onDownload
    )
}

@Composable
private fun GradientActionButton(
    label: String,
    icon: ImageVector,
    topColor: Color,
    bottomColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(9.dp)
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .shadow(4.dp, shape)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(topColor, bottomColor)))
            .border(1.dp, Color.White.copy(alpha = 0.14f), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ProxyActionButton(
    proxyOn: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val shape = RoundedCornerShape(9.dp)
    val gradient = if (proxyOn) {
        Brush.verticalGradient(listOf(ProxyOnTop, ProxyOnBottom))
    } else {
        Brush.verticalGradient(listOf(ProxyOffTop, ProxyOffBottom))
    }
    val borderColor = if (proxyOn) StatusGreenBright else Color(0xFF64748B)

    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .shadow(4.dp, shape)
            .clip(shape)
            .background(gradient)
            .border(1.dp, borderColor, shape)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(horizontal = 4.dp)
    ) {
        if (proxyOn) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 5.dp, end = 6.dp)
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFD9FFE8))
            )
        }
        Row(
            modifier = Modifier.align(Alignment.Center),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Security,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = if (proxyOn) {
                    stringResource(R.string.btn_proxy_on)
                } else {
                    stringResource(R.string.btn_proxy_off)
                },
                style = MaterialTheme.typography.labelMedium,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun StepperMiniButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(15.dp)
        )
    }
}

@Composable
private fun StartActionButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(9.dp)
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .shadow(6.dp, shape)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(StartGreenTop, StartGreenBottom)))
            .border(1.dp, StatusGreenBright.copy(alpha = 0.7f), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = stringResource(R.string.btn_start),
                style = MaterialTheme.typography.labelLarge,
                color = Color.White,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}
