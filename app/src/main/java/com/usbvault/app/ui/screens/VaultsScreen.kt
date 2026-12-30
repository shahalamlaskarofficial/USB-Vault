package com.usbvault.app.ui.screens

import android.net.Uri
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.usbvault.app.core.crypto.VerificationOutcome
import com.usbvault.app.core.util.Formatters
import com.usbvault.app.data.local.VaultRecordEntity
import com.usbvault.app.ui.components.GlassCard
import com.usbvault.app.ui.components.StatusPill
import com.usbvault.app.ui.state.VaultInspectionResult
import com.usbvault.app.ui.theme.AmberWarn
import com.usbvault.app.ui.theme.CrispWhite
import com.usbvault.app.ui.theme.CrimsonDanger
import com.usbvault.app.ui.theme.ElectricBlue
import com.usbvault.app.ui.theme.ElectricCyan
import com.usbvault.app.ui.theme.EmeraldSafe
import com.usbvault.app.ui.theme.NavyCardSurface
import com.usbvault.app.ui.theme.SlateMuted
import com.usbvault.app.ui.theme.SlateSecondary

private enum class VaultPromptAction { VERIFY, INSPECT }

@Composable
fun VaultsScreen(
    vaults: List<VaultRecordEntity>,
    verificationResult: Pair<String, VerificationOutcome>?,
    inspectionResult: VaultInspectionResult?,
    onScanDrive: () -> Unit,
    onOpenDecrypt: (VaultRecordEntity) -> Unit,
    onVerifyVault: (Uri, String, CharArray, Long) -> Unit,
    onInspectVault: (Uri, String, CharArray) -> Unit,
    onRemoveRecord: (Long) -> Unit,
    onDismissVerification: () -> Unit,
    onDismissInspection: () -> Unit
) {
    var promptVault by remember { mutableStateOf<VaultRecordEntity?>(null) }
    var promptAction by remember { mutableStateOf(VaultPromptAction.VERIFY) }
    var promptPassword by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Encrypted Vaults", style = MaterialTheme.typography.headlineMedium, color = CrispWhite)
                    Text("${vaults.size} indexed .7z container(s)", style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
                }
                OutlinedButton(onClick = onScanDrive, shape = RoundedCornerShape(12.dp)) {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("Scan USB", color = CrispWhite)
                }
            }
        }

        if (vaults.isEmpty()) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), highlightBorder = true) {
                    Icon(Icons.Rounded.Inventory2, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(34.dp))
                    Spacer(Modifier.height(10.dp))
                    Text("No .7z vaults indexed yet", style = MaterialTheme.typography.titleLarge, color = CrispWhite)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Encrypt files from Crypto Studio or tap 'Scan USB' to index existing AES-256 .7z archives on your mounted drive.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SlateSecondary
                    )
                }
            }
        } else {
            items(vaults, key = { it.id }) { vault ->
                val statusColor = when (vault.verificationStatus) {
                    "VERIFIED" -> EmeraldSafe
                    "FAILED" -> CrimsonDanger
                    else -> AmberWarn
                }
                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(vault.archiveName, style = MaterialTheme.typography.titleMedium, color = CrispWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                text = "${vault.driveDisplayName} • ${Formatters.formatBytes(vault.sizeBytes)} • Lv.${vault.compressionLevel}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = SlateSecondary
                            )
                        }
                        StatusPill(vault.verificationStatus, statusColor)
                    }

                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (vault.headerEncrypted) StatusPill("Header Enc (-mhe)", ElectricBlue)
                        if (vault.hasRecoveryKey) StatusPill("Recovery Key", EmeraldSafe, Icons.Rounded.VpnKey)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "SHA-256: ${Formatters.formatShortHash(vault.sha256)} • Created ${Formatters.formatTimestamp(vault.createdAtMs)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = SlateMuted
                    )

                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(onClick = { onOpenDecrypt(vault) }) {
                                Icon(Icons.Rounded.LockOpen, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.size(4.dp))
                                Text("Decrypt", color = ElectricCyan)
                            }
                            TextButton(onClick = {
                                promptVault = vault
                                promptAction = VaultPromptAction.VERIFY
                                promptPassword = ""
                            }) {
                                Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = EmeraldSafe, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.size(4.dp))
                                Text("Verify", color = EmeraldSafe)
                            }
                            TextButton(onClick = {
                                promptVault = vault
                                promptAction = VaultPromptAction.INSPECT
                                promptPassword = ""
                            }) {
                                Icon(Icons.Rounded.Visibility, contentDescription = null, tint = SlateSecondary, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.size(4.dp))
                                Text("Inspect", color = SlateSecondary)
                            }
                        }
                        IconButton(onClick = { onRemoveRecord(vault.id) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Unregister", tint = SlateMuted, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }

    // Password prompt for Verify / Inspect
    promptVault?.let { vault ->
        AlertDialog(
            onDismissRequest = { promptVault = null },
            containerColor = NavyCardSurface,
            title = {
                Text(
                    text = if (promptAction == VaultPromptAction.VERIFY) "Verify ${vault.archiveName}" else "Inspect ${vault.archiveName}",
                    color = CrispWhite
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (promptAction == VaultPromptAction.VERIFY) {
                            "Decrypts in RAM only (zero disk writes) and checks every entry CRC-32 checksum."
                        } else {
                            "Decrypts encrypted 7z archive headers in RAM to preview contained paths and sizes."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = SlateSecondary
                    )
                    OutlinedTextField(
                        value = promptPassword,
                        onValueChange = { promptPassword = it },
                        label = { Text("Archive Password") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = promptPassword.isNotEmpty(),
                    onClick = {
                        val chars = promptPassword.toCharArray()
                        promptPassword = ""
                        val target = vault
                        promptVault = null
                        if (promptAction == VaultPromptAction.VERIFY) {
                            onVerifyVault(Uri.parse(target.archiveUri), target.archiveName, chars, target.id)
                        } else {
                            onInspectVault(Uri.parse(target.archiveUri), target.archiveName, chars)
                        }
                    }
                ) { Text("Continue", color = ElectricCyan) }
            },
            dismissButton = {
                TextButton(onClick = { promptVault = null }) { Text("Cancel", color = SlateSecondary) }
            }
        )
    }

    // Verification Result Dialog
    verificationResult?.let { (name, outcome) ->
        AlertDialog(
            onDismissRequest = onDismissVerification,
            containerColor = NavyCardSurface,
            title = {
                Text(
                    text = if (outcome.valid) "Archive Integrity Verified" else "Verification Failed",
                    color = if (outcome.valid) EmeraldSafe else CrimsonDanger
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(name, style = MaterialTheme.typography.titleMedium, color = CrispWhite)
                    if (outcome.valid) {
                        Text(
                            text = "All ${outcome.entriesChecked} entry CRC-32 checksums passed AES-256 verification in ${Formatters.formatDuration(outcome.durationMs)}.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SlateSecondary
                        )
                    } else {
                        Text(
                            text = outcome.errorSummary ?: "Incorrect password or corrupted archive stream.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = CrimsonDanger
                        )
                    }
                    Text("SHA-256: ${Formatters.formatShortHash(outcome.archiveSha256)}", style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
                }
            },
            confirmButton = {
                TextButton(onClick = onDismissVerification) { Text("OK", color = ElectricCyan) }
            }
        )
    }

    // Inspection Entries Dialog
    inspectionResult?.let { insp ->
        AlertDialog(
            onDismissRequest = onDismissInspection,
            containerColor = NavyCardSurface,
            title = { Text("Contents: ${insp.archiveName}", color = CrispWhite) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusPill(
                        label = if (insp.probe.headersEncrypted) "Headers Encrypted (-mhe=on)" else "Headers Unencrypted",
                        color = if (insp.probe.headersEncrypted) EmeraldSafe else AmberWarn
                    )
                    Text("${insp.entries.size} entries found:", style = MaterialTheme.typography.labelMedium, color = SlateSecondary)
                    insp.entries.take(15).forEach { e ->
                        Text(
                            text = (if (e.isDirectory) "[DIR] " else "") + "${e.path} (${Formatters.formatBytes(e.sizeBytes)})",
                            style = MaterialTheme.typography.labelMedium,
                            color = CrispWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (insp.entries.size > 15) {
                        Text("...and ${insp.entries.size - 15} more entries", style = MaterialTheme.typography.labelMedium, color = SlateMuted)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = onDismissInspection) { Text("Close", color = ElectricCyan) }
            }
        )
    }
}
