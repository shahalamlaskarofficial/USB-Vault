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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import com.usbvault.app.ui.components.HairlineDivider
import com.usbvault.app.ui.components.StatusDot
import com.usbvault.app.ui.components.UtilitySurface
import com.usbvault.app.ui.components.utilityTextFieldColors
import com.usbvault.app.ui.state.VaultInspectionResult
import com.usbvault.app.ui.theme.CarbonSurface
import com.usbvault.app.ui.theme.InkMuted
import com.usbvault.app.ui.theme.InkPrimary
import com.usbvault.app.ui.theme.InkSecondary
import com.usbvault.app.ui.theme.StatusAmber
import com.usbvault.app.ui.theme.StatusGreen
import com.usbvault.app.ui.theme.StatusRed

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
                Text("Vaults", style = MaterialTheme.typography.headlineMedium, color = InkPrimary)
                TextButton(onClick = onScanDrive) {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = InkPrimary, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Scan USB", color = InkPrimary)
                }
            }
        }

        if (vaults.isEmpty()) {
            item {
                UtilitySurface(modifier = Modifier.fillMaxWidth()) {
                    Text("No vaults yet", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Encrypted .7z archives you create or scan on a USB drive appear here.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkSecondary
                    )
                }
            }
        } else {
            items(vaults, key = { it.id }) { vault ->
                val dotColor = when (vault.verificationStatus) {
                    "VERIFIED" -> StatusGreen
                    "FAILED" -> StatusRed
                    else -> StatusAmber
                }
                UtilitySurface(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(0.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 12.dp, top = 14.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = InkPrimary, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = vault.archiveName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = InkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                StatusDot(dotColor)
                            }
                            Text(
                                text = "${vault.driveDisplayName} · ${Formatters.formatBytes(vault.sizeBytes)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = InkSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = { onRemoveRecord(vault.id) }, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove from list", tint = InkMuted, modifier = Modifier.size(18.dp))
                        }
                    }
                    HairlineDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        TextButton(onClick = { onOpenDecrypt(vault) }) {
                            Text("Decrypt", color = InkPrimary)
                        }
                        TextButton(onClick = {
                            promptVault = vault
                            promptAction = VaultPromptAction.VERIFY
                            promptPassword = ""
                        }) {
                            Text("Verify", color = InkSecondary)
                        }
                        TextButton(onClick = {
                            promptVault = vault
                            promptAction = VaultPromptAction.INSPECT
                            promptPassword = ""
                        }) {
                            Text("Contents", color = InkSecondary)
                        }
                    }
                }
            }
        }
    }

    promptVault?.let { vault ->
        AlertDialog(
            onDismissRequest = { promptVault = null },
            containerColor = CarbonSurface,
            title = {
                Text(
                    text = if (promptAction == VaultPromptAction.VERIFY) "Verify archive" else "View contents",
                    color = InkPrimary
                )
            },
            text = {
                OutlinedTextField(
                    value = promptPassword,
                    onValueChange = { promptPassword = it },
                    label = { Text("Password") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    colors = utilityTextFieldColors()
                )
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
                ) { Text("Continue", color = InkPrimary) }
            },
            dismissButton = {
                TextButton(onClick = { promptVault = null }) { Text("Cancel", color = InkSecondary) }
            }
        )
    }

    verificationResult?.let { (name, outcome) ->
        AlertDialog(
            onDismissRequest = onDismissVerification,
            containerColor = CarbonSurface,
            title = {
                Text(
                    text = if (outcome.valid) "Archive Verified" else "Verification Failed",
                    color = if (outcome.valid) StatusGreen else StatusRed
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(name, style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                    Text(
                        text = if (outcome.valid) {
                            "${outcome.entriesChecked} entry checksum(s) passed."
                        } else {
                            outcome.errorSummary ?: "Wrong password or damaged archive."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkSecondary
                    )
                    Text("SHA-256: ${Formatters.formatShortHash(outcome.archiveSha256)}", style = MaterialTheme.typography.labelMedium, color = InkMuted)
                }
            },
            confirmButton = {
                TextButton(onClick = onDismissVerification) { Text("Done", color = InkPrimary) }
            }
        )
    }

    inspectionResult?.let { insp ->
        AlertDialog(
            onDismissRequest = onDismissInspection,
            containerColor = CarbonSurface,
            title = { Text(insp.archiveName, color = InkPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "${insp.entries.size} item(s) · ${if (insp.probe.headersEncrypted) "Headers encrypted" else "Headers visible"}",
                        style = MaterialTheme.typography.labelMedium,
                        color = InkSecondary
                    )
                    insp.entries.take(15).forEach { e ->
                        Text(
                            text = "${e.path} (${Formatters.formatBytes(e.sizeBytes)})",
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (insp.entries.size > 15) {
                        Text("+${insp.entries.size - 15} more", style = MaterialTheme.typography.labelMedium, color = InkMuted)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = onDismissInspection) { Text("Close", color = InkPrimary) }
            }
        )
    }
}
