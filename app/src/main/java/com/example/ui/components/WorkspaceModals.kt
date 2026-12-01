package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cookie
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MarkEmailRead
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.SheetFormat
import com.example.data.UserAgentProfile
import com.example.data.local.SavedAccountEntity
import com.example.ui.ActiveModal
import com.example.ui.MainUiState
import com.example.ui.theme.AccentCyan
import com.example.ui.theme.DeleteBg
import com.example.ui.theme.DeleteBorder
import com.example.ui.theme.DeleteText
import com.example.ui.theme.FullBadgeBg
import com.example.ui.theme.FullBadgeText
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NotoSansBengaliFontFamily
import com.example.ui.theme.SelectedBlueBg
import com.example.ui.theme.SelectedBlueBorder
import com.example.ui.theme.SimpleBadgeBg
import com.example.ui.theme.SimpleBadgeText
import com.example.ui.theme.StatusGreen

@Composable
fun WorkspaceModalHost(
    uiState: MainUiState,
    onDismiss: () -> Unit,
    onCountryQueryChange: (String) -> Unit,
    onSelectCountry: (String) -> Unit,
    onSavePasswordAndTwoFa: (String, String) -> Unit,
    onSaveProxy: (String, String, String, String) -> Unit,
    onSaveTempMail: (String, String) -> Unit,
    onSelectSheetFormat: (SheetFormat) -> Unit,
    onSelectActiveScreen: (Int) -> Unit,
    onSelectUserAgent: (UserAgentProfile) -> Unit,
    onToggleAutoRotateUa: () -> Unit,
    onRotateDevicesNow: () -> Unit,
    onClearBrowserCookies: () -> Unit,
    onDeleteAccount: (Long) -> Unit,
    onClearAllAccounts: () -> Unit,
    onCopyText: (String, String) -> Unit,
    onDownload: () -> Unit
) {
    when (uiState.activeModal) {
        ActiveModal.NONE -> Unit
        ActiveModal.COUNTRY -> CountrySelectorDialog(
            uiState = uiState,
            onQueryChange = onCountryQueryChange,
            onSelectCountry = onSelectCountry,
            onDismiss = onDismiss
        )
        ActiveModal.PASSWORD -> PasswordAndTwoFaDialog(
            initialPassword = uiState.masterPassword,
            initialTwoFa = uiState.twoFaSecret,
            onSave = onSavePasswordAndTwoFa,
            onDismiss = onDismiss
        )
        ActiveModal.PROXY -> ProxySetupDialog(
            uiState = uiState,
            onSave = onSaveProxy,
            onDismiss = onDismiss
        )
        ActiveModal.TEMP_MAIL -> TempMailConfigDialog(
            initialEmail = uiState.tempMailUser,
            initialKey = uiState.tempMailInboxKey,
            onSave = onSaveTempMail,
            onDismiss = onDismiss
        )
        ActiveModal.SHEET_FORMAT -> SheetFormatDialog(
            currentFormat = uiState.sheetFormat,
            onSelect = onSelectSheetFormat,
            onDismiss = onDismiss
        )
        ActiveModal.BROWSER_SETTINGS -> BrowserSettingsDialog(
            activeScreenIndex = uiState.activeScreenIndex,
            currentProfile = uiState.screenAt(uiState.activeScreenIndex).deviceProfile,
            autoRotateEnabled = uiState.autoRotateUserAgent,
            onSelectActiveScreen = onSelectActiveScreen,
            onSelectProfile = onSelectUserAgent,
            onToggleAutoRotate = onToggleAutoRotateUa,
            onRotateNow = onRotateDevicesNow,
            onClearCookies = onClearBrowserCookies,
            onDismiss = onDismiss
        )
        ActiveModal.VIEW_ACCOUNTS -> SavedAccountsDialog(
            accounts = uiState.savedAccounts,
            onDelete = onDeleteAccount,
            onClearAll = onClearAllAccounts,
            onCopyText = onCopyText,
            onDownload = onDownload,
            onDismiss = onDismiss
        )
    }
}

@Composable
private fun BaseModalCard(
    title: String,
    icon: ImageVector,
    maxWidthDp: Int = 540,
    onDismiss: () -> Unit,
    footer: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .widthIn(max = maxWidthDp.dp)
                .heightIn(max = 620.dp)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = AccentCyan,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.background)
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cd_close),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .padding(16.dp)
                ) {
                    content()
                }

                if (footer != null) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        footer()
                    }
                }
            }
        }
    }
}

@Composable
private fun CountrySelectorDialog(
    uiState: MainUiState,
    onQueryChange: (String) -> Unit,
    onSelectCountry: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val countries = uiState.filteredCountries

    BaseModalCard(
        title = "Select Country",
        icon = Icons.Rounded.Public,
        onDismiss = onDismiss
    ) {
        Column {
            OutlinedTextField(
                value = uiState.countryQuery,
                onValueChange = onQueryChange,
                singleLine = true,
                placeholder = {
                    Text(
                        text = "দেশ বা কোড খুঁজুন… (+880 / Bangladesh)",
                        fontFamily = NotoSansBengaliFontFamily,
                        fontSize = 13.sp
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.background,
                    unfocusedContainerColor = MaterialTheme.colorScheme.background,
                    focusedBorderColor = AccentCyan,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("country_search_input")
            )
            Spacer(modifier = Modifier.height(10.dp))

            if (countries.isEmpty()) {
                Text(
                    text = "কোনো দেশ পাওয়া যায়নি।",
                    fontFamily = NotoSansBengaliFontFamily,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 24.dp, horizontal = 8.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(countries, key = { it.second.english }) { (serial, item) ->
                        val isSelected = uiState.selectedCountry == item.english
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(9.dp))
                                .background(
                                    if (isSelected) SelectedBlueBg else Color.Transparent
                                )
                                .border(
                                    1.dp,
                                    if (isSelected) SelectedBlueBorder else Color.Transparent,
                                    RoundedCornerShape(9.dp)
                                )
                                .clickable { onSelectCountry(item.english) }
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "$serial.",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isSelected) FullBadgeText else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.width(32.dp),
                                textAlign = TextAlign.End
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = item.dialCode,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = AccentCyan,
                                modifier = Modifier.width(44.dp)
                            )
                            Text(
                                text = item.english,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = item.bengali,
                                fontFamily = NotoSansBengaliFontFamily,
                                fontSize = 12.sp,
                                color = if (isSelected) FullBadgeText else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PasswordAndTwoFaDialog(
    initialPassword: String,
    initialTwoFa: String,
    onSave: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var password by remember(initialPassword) { mutableStateOf(initialPassword) }
    var twoFa by remember(initialTwoFa) { mutableStateOf(initialTwoFa) }
    var visible by remember { mutableStateOf(false) }

    BaseModalCard(
        title = "Password & 2FA",
        icon = Icons.Rounded.Lock,
        maxWidthDp = 430,
        onDismiss = onDismiss,
        footer = {
            OutlinedButton(onClick = onDismiss) {
                Text("Cancel")
            }
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = { onSave(password, twoFa) },
                colors = ButtonDefaults.buttonColors(containerColor = SelectedBlueBorder),
                modifier = Modifier.testTag("password_save_btn")
            ) {
                Text("Save", color = Color.White)
            }
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column {
                Text(
                    text = "Master Password",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    singleLine = true,
                    placeholder = {
                        Text(
                            text = "পাসওয়ার্ড লিখুন",
                            fontFamily = NotoSansBengaliFontFamily
                        )
                    },
                    visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { visible = !visible }) {
                            Icon(
                                imageVector = if (visible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = "Toggle password visibility"
                            )
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.background,
                        unfocusedContainerColor = MaterialTheme.colorScheme.background,
                        focusedBorderColor = AccentCyan,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("password_input")
                )
            }

            Column {
                Text(
                    text = "2FA Secret Key (optional / auto-captured)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = twoFa,
                    onValueChange = { twoFa = it },
                    singleLine = true,
                    placeholder = { Text("ABCD EFGH IJKL MNOP...") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.background,
                        unfocusedContainerColor = MaterialTheme.colorScheme.background,
                        focusedBorderColor = AccentCyan,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun TempMailConfigDialog(
    initialEmail: String,
    initialKey: String,
    onSave: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var email by remember(initialEmail) { mutableStateOf(initialEmail) }
    var inboxKey by remember(initialKey) { mutableStateOf(initialKey) }

    BaseModalCard(
        title = "TempMail Config (email.yamin.bd)",
        icon = Icons.Rounded.MarkEmailRead,
        maxWidthDp = 460,
        onDismiss = onDismiss,
        footer = {
            OutlinedButton(onClick = onDismiss) {
                Text("Cancel")
            }
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = { onSave(email, inboxKey) },
                colors = ButtonDefaults.buttonColors(containerColor = SelectedBlueBorder)
            ) {
                Text("Save", color = Color.White)
            }
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ProxyField(
                label = "TempMail User Email",
                value = email,
                placeholder = "user@llsz.xyz",
                onValueChange = { email = it }
            )
            ProxyField(
                label = "x-inbox-key Header",
                value = inboxKey,
                placeholder = "874ebbefe44d69a767990f5746d9d123",
                onValueChange = { inboxKey = it }
            )
        }
    }
}

@Composable
private fun ProxySetupDialog(
    uiState: MainUiState,
    onSave: (String, String, String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var host by remember(uiState.proxyConfig) { mutableStateOf(uiState.proxyConfig.host) }
    var port by remember(uiState.proxyConfig) { mutableStateOf(uiState.proxyConfig.port) }
    var username by remember(uiState.proxyConfig) { mutableStateOf(uiState.proxyConfig.username) }
    var password by remember(uiState.proxyConfig) { mutableStateOf(uiState.proxyConfig.password) }

    BaseModalCard(
        title = "Proxy Setup",
        icon = Icons.Rounded.Security,
        maxWidthDp = 460,
        onDismiss = onDismiss,
        footer = {
            OutlinedButton(onClick = onDismiss) {
                Text("Cancel")
            }
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = { onSave(host, port, username, password) },
                colors = ButtonDefaults.buttonColors(containerColor = SelectedBlueBorder),
                modifier = Modifier.testTag("proxy_save_btn")
            ) {
                Text("Save", color = Color.White)
            }
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ProxyField(
                label = "Host",
                value = host,
                placeholder = "127.0.0.1",
                onValueChange = { host = it }
            )
            ProxyField(
                label = "Port",
                value = port,
                placeholder = "8080",
                keyboardType = KeyboardType.Number,
                onValueChange = { port = it }
            )
            ProxyField(
                label = "Username",
                value = username,
                placeholder = "optional",
                onValueChange = { username = it }
            )
            ProxyField(
                label = "Password",
                value = password,
                placeholder = "optional",
                isPassword = true,
                onValueChange = { password = it }
            )
        }
    }
}

@Composable
private fun ProxyField(
    label: String,
    value: String,
    placeholder: String,
    keyboardType: KeyboardType = KeyboardType.Text,
    isPassword: Boolean = false,
    onValueChange: (String) -> Unit
) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(4.dp))
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            placeholder = { Text(placeholder) },
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            visualTransformation = if (isPassword) PasswordVisualTransformation() else VisualTransformation.None,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.background,
                unfocusedContainerColor = MaterialTheme.colorScheme.background,
                focusedBorderColor = AccentCyan,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline
            ),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun SheetFormatDialog(
    currentFormat: SheetFormat,
    onSelect: (SheetFormat) -> Unit,
    onDismiss: () -> Unit
) {
    BaseModalCard(
        title = "Sheet Format",
        icon = Icons.Rounded.TableChart,
        maxWidthDp = 480,
        onDismiss = onDismiss,
        footer = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = SelectedBlueBorder)
            ) {
                Text("Done", color = Color.White)
            }
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "নিচের দুইটা ফরমেট থেকে একটা সিলেক্ট করুন। Save, View এবং Download এই ফরমেট অনুযায়ী কাজ করবে।",
                fontFamily = NotoSansBengaliFontFamily,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            SheetFormat.entries.forEach { format ->
                val isSelected = currentFormat == format
                val shape = RoundedCornerShape(12.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(shape)
                        .background(
                            if (isSelected) SelectedBlueBg else MaterialTheme.colorScheme.surfaceVariant
                        )
                        .border(
                            1.dp,
                            if (isSelected) SelectedBlueBorder else MaterialTheme.colorScheme.outline,
                            shape
                        )
                        .clickable { onSelect(format) }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(
                                if (isSelected) Color(0xFF1A3A5C) else MaterialTheme.colorScheme.background
                            )
                            .border(
                                1.dp,
                                if (isSelected) SelectedBlueBorder else MaterialTheme.colorScheme.outline,
                                RoundedCornerShape(11.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (format == SheetFormat.NUMBER_PASSWORD_COOKIES) {
                                Icons.Rounded.Cookie
                            } else {
                                Icons.Rounded.Key
                            },
                            contentDescription = null,
                            tint = if (isSelected) FullBadgeText else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = format.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontSize = 14.sp,
                            color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = format.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isSelected) FullBadgeText else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (isSelected) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(StatusGreen),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Selected",
                                tint = Color.White,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BrowserSettingsDialog(
    activeScreenIndex: Int,
    currentProfile: UserAgentProfile,
    autoRotateEnabled: Boolean,
    onSelectActiveScreen: (Int) -> Unit,
    onSelectProfile: (UserAgentProfile) -> Unit,
    onToggleAutoRotate: () -> Unit,
    onRotateNow: () -> Unit,
    onClearCookies: () -> Unit,
    onDismiss: () -> Unit
) {
    BaseModalCard(
        title = "Android Devices & User-Agent",
        icon = Icons.Rounded.PhoneAndroid,
        maxWidthDp = 500,
        onDismiss = onDismiss,
        footer = {
            OutlinedButton(
                onClick = onClearCookies,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = DeleteText),
                modifier = Modifier.testTag("clear_cookies_cache_btn")
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("Clear Cookies")
            }
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = SelectedBlueBorder)
            ) {
                Text("Done", color = Color.White)
            }
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Access Denied কমাতে রিয়েল Android ডিভাইস প্রোফাইল ও Auto-Rotate ব্যবহার করুন। ৪টি স্ক্রিন আলাদা প্রোফাইলে চলে; প্রয়োজনে Proxy ON করুন।",
                fontFamily = NotoSansBengaliFontFamily,
                fontSize = 11.5.sp,
                lineHeight = 17.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Auto-Rotate + Rotate Now Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Auto-Rotate Android Devices",
                        style = MaterialTheme.typography.titleMedium,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Clear/Start করলেই নতুন ডিভাইস সেট হবে",
                        fontFamily = NotoSansBengaliFontFamily,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = autoRotateEnabled,
                    onCheckedChange = { onToggleAutoRotate() },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = StatusGreen
                    )
                )
            }

            // Target Screen Switch + Rotate Now button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(1, 2, 3, 4).forEach { idx ->
                    val selected = activeScreenIndex == idx
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (selected) SelectedBlueBg else MaterialTheme.colorScheme.background)
                            .border(
                                1.dp,
                                if (selected) SelectedBlueBorder else MaterialTheme.colorScheme.outline,
                                RoundedCornerShape(9.dp)
                            )
                            .clickable { onSelectActiveScreen(idx) }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "S$idx",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                OutlinedButton(
                    onClick = onRotateNow,
                    modifier = Modifier.testTag("rotate_devices_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Random", fontSize = 12.sp)
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 310.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(UserAgentProfile.entries, key = { it.storageKey }) { profile ->
                    val isSelected = currentProfile == profile
                    val shape = RoundedCornerShape(12.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .background(
                                if (isSelected) SelectedBlueBg else MaterialTheme.colorScheme.surfaceVariant
                            )
                            .border(
                                1.dp,
                                if (isSelected) SelectedBlueBorder else MaterialTheme.colorScheme.outline,
                                shape
                            )
                            .clickable { onSelectProfile(profile) }
                            .padding(11.dp)
                            .testTag("ua_option_${profile.storageKey}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(
                                    if (isSelected) Color(0xFF1A3A5C) else MaterialTheme.colorScheme.background
                                )
                                .border(
                                    1.dp,
                                    if (isSelected) SelectedBlueBorder else MaterialTheme.colorScheme.outline,
                                    RoundedCornerShape(9.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Public,
                                contentDescription = null,
                                tint = if (isSelected) FullBadgeText else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = profile.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontSize = 13.sp,
                                color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = profile.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isSelected) FullBadgeText else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (isSelected) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(StatusGreen),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Selected",
                                    tint = Color.White,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SavedAccountsDialog(
    accounts: List<SavedAccountEntity>,
    onDelete: (Long) -> Unit,
    onClearAll: () -> Unit,
    onCopyText: (String, String) -> Unit,
    onDownload: () -> Unit,
    onDismiss: () -> Unit
) {
    BaseModalCard(
        title = "Saved Accounts (${accounts.size})",
        icon = Icons.Rounded.Visibility,
        onDismiss = onDismiss,
        footer = {
            if (accounts.isNotEmpty()) {
                OutlinedButton(
                    onClick = onClearAll,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = DeleteText)
                ) {
                    Text(
                        text = "সব মুছুন",
                        fontFamily = NotoSansBengaliFontFamily
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                OutlinedButton(onClick = onDownload) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("XLSX")
                }
                Spacer(modifier = Modifier.width(8.dp))
            }
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = SelectedBlueBorder)
            ) {
                Text("Close", color = Color.White)
            }
        }
    ) {
        if (accounts.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 32.dp, horizontal = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Rounded.TableChart,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(40.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "কোনো সেভ করা একাউন্ট নেই।\nSave বাটনে চাপ দিয়ে একাউন্ট যোগ করুন।",
                    fontFamily = NotoSansBengaliFontFamily,
                    fontSize = 13.sp,
                    lineHeight = 20.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                itemsIndexed(accounts, key = { _, item -> item.id }) { index, acc ->
                    val isCookiesFormat =
                        acc.format != SheetFormat.NUMBER_PASSWORD_2FA.storageKey
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.outline,
                                RoundedCornerShape(12.dp)
                            )
                            .padding(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Surface(
                                color = AccentCyan,
                                shape = RoundedCornerShape(20.dp)
                            ) {
                                Text(
                                    text = "#${(index + 1).toString().padStart(2, '0')}",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = acc.country.ifBlank { "—" },
                                style = MaterialTheme.typography.titleMedium,
                                fontSize = 13.5.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                color = if (isCookiesFormat) FullBadgeBg else SimpleBadgeBg,
                                shape = RoundedCornerShape(20.dp)
                            ) {
                                Text(
                                    text = if (isCookiesFormat) "COOKIES" else "2FA",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isCookiesFormat) FullBadgeText else SimpleBadgeText,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(DeleteBg)
                                    .border(1.dp, DeleteBorder, RoundedCornerShape(7.dp))
                                    .clickable { onDelete(acc.id) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.cd_delete_account),
                                    tint = DeleteText,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        AccountDetailRow(
                            label = "Number",
                            value = acc.number.ifBlank { "—" },
                            onClick = { onCopyText("Number", acc.number) }
                        )
                        AccountDetailRow(
                            label = "Password",
                            value = acc.password.ifBlank { "—" },
                            onClick = { onCopyText("Password", acc.password) }
                        )
                        if (isCookiesFormat) {
                            AccountDetailRow(
                                label = "Cookies",
                                value = acc.cookies.ifBlank { "—" },
                                showDivider = false,
                                maxLines = 2,
                                onClick = { onCopyText("Cookies", acc.cookies) }
                            )
                        } else {
                            AccountDetailRow(
                                label = "2FA",
                                value = acc.twoFa.ifBlank { "—" },
                                showDivider = false,
                                onClick = { onCopyText("2FA", acc.twoFa) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AccountDetailRow(
    label: String,
    value: String,
    showDivider: Boolean = true,
    maxLines: Int = 1,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier.clickable(enabled = value != "—", onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = value,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.End,
                maxLines = maxLines,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
        }
        if (showDivider) {
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
                thickness = 0.5.dp
            )
        }
    }
}
