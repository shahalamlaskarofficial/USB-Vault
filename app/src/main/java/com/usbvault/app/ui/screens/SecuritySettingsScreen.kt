package com.usbvault.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.usbvault.app.core.util.Formatters
import com.usbvault.app.data.local.SecuritySettingsState
import com.usbvault.app.ui.components.HairlineDivider
import com.usbvault.app.ui.components.SectionLabel
import com.usbvault.app.ui.components.UtilitySurface
import com.usbvault.app.ui.components.utilityTextFieldColors
import com.usbvault.app.ui.theme.CarbonSurface
import com.usbvault.app.ui.theme.InkMuted
import com.usbvault.app.ui.theme.InkPrimary
import com.usbvault.app.ui.theme.InkSecondary

@Composable
fun SecuritySettingsScreen(
    settings: SecuritySettingsState,
    stagingBytes: Long,
    engineVersion: String,
    onTimeoutChange: (Int) -> Unit,
    onLockOnBackgroundChange: (Boolean) -> Unit,
    onLockOnUsbDetachChange: (Boolean) -> Unit,
    onBiometricChange: (Boolean) -> Unit,
    onScreenshotBlockingChange: (Boolean) -> Unit,
    onClipboardTimeoutChange: (Int) -> Unit,
    onChangeMasterPassphrase: (CharArray, CharArray, (String) -> Unit) -> Unit,
    onScrubTemp: () -> Unit,
    onOpenHistory: () -> Unit,
    onLockNow: () -> Unit
) {
    var showChangePassDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var currentPass by remember { mutableStateOf("") }
    var nextPass by remember { mutableStateOf("") }
    var changeFeedback by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Text("Settings", style = MaterialTheme.typography.headlineMedium, color = InkPrimary)
        }

        // Lock Group
        item {
            Column {
                SectionLabel("Lock")
                UtilitySurface(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(0.dp)) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        Text("Auto-lock timeout", style = MaterialTheme.typography.bodyLarge, color = InkPrimary)
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(60 to "1 min", 180 to "3 min", 300 to "5 min", 900 to "15 min").forEach { (sec, label) ->
                                FilterChip(
                                    selected = settings.autoLockTimeoutSeconds == sec,
                                    onClick = { onTimeoutChange(sec) },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }
                    HairlineDivider()
                    SettingSwitchRow("Lock in background", settings.lockOnBackground, onLockOnBackgroundChange)
                    HairlineDivider()
                    SettingSwitchRow("Lock on USB unplug", settings.lockOnUsbDetach, onLockOnUsbDetachChange)
                    HairlineDivider()
                    SettingSwitchRow("Biometric unlock", settings.biometricEnabled, onBiometricChange)
                    HairlineDivider()
                    SettingNavRow("Change master password", null) {
                        changeFeedback = null
                        showChangePassDialog = true
                    }
                    HairlineDivider()
                    SettingNavRow("Lock now", null, onClick = onLockNow)
                }
            }
        }

        // Privacy Group
        item {
            Column {
                SectionLabel("Privacy")
                UtilitySurface(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(0.dp)) {
                    SettingSwitchRow("Block screenshots", settings.screenshotBlocking, onScreenshotBlockingChange)
                    HairlineDivider()
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        Text("Clear clipboard after", style = MaterialTheme.typography.bodyLarge, color = InkPrimary)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(15, 30, 60).forEach { sec ->
                                FilterChip(
                                    selected = settings.clipboardClearSeconds == sec,
                                    onClick = { onClipboardTimeoutChange(sec) },
                                    label = { Text("${sec}s") }
                                )
                            }
                        }
                    }
                    HairlineDivider()
                    SettingNavRow("Clear temp cache", Formatters.formatBytes(stagingBytes), onClick = onScrubTemp)
                }
            }
        }

        // General Group
        item {
            Column {
                SectionLabel("General")
                UtilitySurface(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(0.dp)) {
                    SettingNavRow("Activity log", null, onClick = onOpenHistory)
                    HairlineDivider()
                    SettingNavRow("About & Licenses", "v1.0.0") { showAboutDialog = true }
                }
            }
        }
    }

    if (showChangePassDialog) {
        AlertDialog(
            onDismissRequest = { showChangePassDialog = false },
            containerColor = CarbonSurface,
            title = { Text("Change Master Password", color = InkPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = currentPass,
                        onValueChange = { currentPass = it },
                        label = { Text("Current password") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        colors = utilityTextFieldColors()
                    )
                    OutlinedTextField(
                        value = nextPass,
                        onValueChange = { nextPass = it },
                        label = { Text("New password (min 6 chars)") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        colors = utilityTextFieldColors()
                    )
                    changeFeedback?.let { msg ->
                        Text(msg, style = MaterialTheme.typography.bodyMedium, color = InkSecondary)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = currentPass.isNotEmpty() && nextPass.length >= 6,
                    onClick = {
                        val c = currentPass.toCharArray()
                        val n = nextPass.toCharArray()
                        currentPass = ""
                        nextPass = ""
                        onChangeMasterPassphrase(c, n) { feedback ->
                            changeFeedback = feedback
                            if (feedback.contains("updated", ignoreCase = true)) {
                                showChangePassDialog = false
                            }
                        }
                    }
                ) { Text("Save", color = InkPrimary) }
            },
            dismissButton = {
                TextButton(onClick = { showChangePassDialog = false }) { Text("Cancel", color = InkSecondary) }
            }
        )
    }

    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            containerColor = CarbonSurface,
            title = { Text("USB Vault", color = InkPrimary) },
            text = {
                Text(
                    text = listOf(
                        "Engine: $engineVersion (AES-256 standard .7z)",
                        "Offline only — no internet permission.",
                        "Original files are never automatically deleted.",
                        "USB Vault: MIT License",
                        "7-Zip / 7-Zip-JBinding-4Android: GNU LGPL v2.1",
                        "AndroidX & Kotlin: Apache License 2.0"
                    ).joinToString(separator = "\n"),
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = { showAboutDialog = false }) { Text("Close", color = InkPrimary) }
            }
        )
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge, color = InkPrimary, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SettingNavRow(
    title: String,
    value: String?,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge, color = InkPrimary)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (value != null) {
                Text(value, style = MaterialTheme.typography.bodyMedium, color = InkSecondary)
            }
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = InkMuted)
        }
    }
}
