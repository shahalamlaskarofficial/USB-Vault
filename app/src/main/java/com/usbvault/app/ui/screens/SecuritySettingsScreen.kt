package com.usbvault.app.ui.screens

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.usbvault.app.ui.components.GlassCard
import com.usbvault.app.ui.components.StatusPill
import com.usbvault.app.ui.theme.CrispWhite
import com.usbvault.app.ui.theme.ElectricBlue
import com.usbvault.app.ui.theme.ElectricCyan
import com.usbvault.app.ui.theme.EmeraldSafe
import com.usbvault.app.ui.theme.NavyCardSurface
import com.usbvault.app.ui.theme.SlateMuted
import com.usbvault.app.ui.theme.SlateSecondary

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
    var currentPass by remember { mutableStateOf("") }
    var nextPass by remember { mutableStateOf("") }
    var changeFeedback by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Security & Vault Controls", style = MaterialTheme.typography.headlineMedium, color = CrispWhite)
            Text("Practical offline hardening • Zero telemetry", style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
        }

        // Auto-Lock Policy
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), highlightBorder = true) {
                Text("Automatic Vault Locking", style = MaterialTheme.typography.titleMedium, color = CrispWhite)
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
                Spacer(Modifier.height(8.dp))
                SettingToggle("Lock When Backgrounded", "Immediately lock app when switching away", settings.lockOnBackground, onLockOnBackgroundChange)
                SettingToggle("Lock on USB Detach", "Lock workspace and scrub staging when drive unplugs", settings.lockOnUsbDetach, onLockOnUsbDetachChange)
                SettingToggle("Biometric Unlock", "Allow fingerprint / device biometric after Master setup", settings.biometricEnabled, onBiometricChange)
            }
        }

        // Anti-Exposure Controls
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Data Exposure Protection", style = MaterialTheme.typography.titleMedium, color = CrispWhite)
                Spacer(Modifier.height(6.dp))
                SettingToggle("Block Screenshots & Recents Preview", "Enforces Android FLAG_SECURE on all screens", settings.screenshotBlocking, onScreenshotBlockingChange)
                Spacer(Modifier.height(8.dp))
                Text("Auto-Clear Sensitive Clipboard", style = MaterialTheme.typography.bodyMedium, color = SlateSecondary)
                Spacer(Modifier.height(6.dp))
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
        }

        // Master Key & Hygiene Actions
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Key Management & Maintenance", style = MaterialTheme.typography.titleMedium, color = CrispWhite)
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            changeFeedback = null
                            showChangePassDialog = true
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.Key, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Change Master", color = CrispWhite, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onLockNow,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Lock Now", color = CrispWhite, maxLines = 1)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onScrubTemp,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = null, tint = EmeraldSafe, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Wipe Temp (${Formatters.formatBytes(stagingBytes)})", color = CrispWhite, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onOpenHistory,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.History, contentDescription = null, tint = SlateSecondary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Audit Log", color = CrispWhite, maxLines = 1)
                    }
                }
            }
        }

        // Honest Security Model & Licenses
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Security Model & Licenses", style = MaterialTheme.typography.titleMedium, color = CrispWhite)
                    StatusPill("Transparent", EmeraldSafe)
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = listOf(
                        "• Engine: $engineVersion (AES-256-CBC + SHA-256 2^19 KDF, standard .7z format).",
                        "• Offline-only: No INTERNET permission; cloud backup disabled.",
                        "• Non-destructive: Original USB files are never automatically deleted.",
                        "• Practical Limits: Strong passphrases (70+ bits) remain essential against offline GPU cracking on stolen drives. Overwriting temp files on flash/UFS is best-effort defense-in-depth alongside Android FBE.",
                        "• Licenses: USB Vault (MIT) • 7-Zip / 7-Zip-JBinding-4Android (GNU LGPL v2.1) • AndroidX & Kotlin (Apache 2.0)."
                    ).joinToString(separator = "\n"),
                    style = MaterialTheme.typography.bodyMedium,
                    color = SlateSecondary
                )
            }
        }
    }

    if (showChangePassDialog) {
        AlertDialog(
            onDismissRequest = { showChangePassDialog = false },
            containerColor = NavyCardSurface,
            title = { Text("Rotate Master Passphrase", color = CrispWhite) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = currentPass,
                        onValueChange = { currentPass = it },
                        label = { Text("Current Passphrase") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation()
                    )
                    OutlinedTextField(
                        value = nextPass,
                        onValueChange = { nextPass = it },
                        label = { Text("New Passphrase (min 6 chars)") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation()
                    )
                    changeFeedback?.let { msg ->
                        Text(msg, style = MaterialTheme.typography.bodyMedium, color = ElectricCyan)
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
                ) { Text("Update", color = ElectricCyan) }
            },
            dismissButton = {
                TextButton(onClick = { showChangePassDialog = false }) { Text("Close", color = SlateSecondary) }
            }
        )
    }
}

@Composable
private fun SettingToggle(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = CrispWhite)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = SlateMuted)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
