package com.usbvault.app.ui.screens

import android.net.Uri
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.EnhancedEncryption
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.usbvault.app.core.crypto.CompressionLevel
import com.usbvault.app.core.crypto.PasswordStrengthAnalyzer
import com.usbvault.app.core.crypto.RecoveryKeyManager
import com.usbvault.app.core.util.Formatters
import com.usbvault.app.data.local.SecuritySettingsState
import com.usbvault.app.data.repository.DecryptionJobResult
import com.usbvault.app.data.repository.EncryptionJobResult
import com.usbvault.app.ui.components.ElectricPrimaryButton
import com.usbvault.app.ui.components.GlassCard
import com.usbvault.app.ui.components.PasswordStrengthMeter
import com.usbvault.app.ui.components.StatusPill
import com.usbvault.app.ui.state.StagedSourceTarget
import com.usbvault.app.ui.theme.AmberWarn
import com.usbvault.app.ui.theme.CrispWhite
import com.usbvault.app.ui.theme.ElectricBlue
import com.usbvault.app.ui.theme.ElectricCyan
import com.usbvault.app.ui.theme.EmeraldSafe
import com.usbvault.app.ui.theme.NavyCardSurface
import com.usbvault.app.ui.theme.NavyGlassBorder
import com.usbvault.app.ui.theme.SlateMuted
import com.usbvault.app.ui.theme.SlateSecondary

@Composable
fun CryptoStudioScreen(
    initialModeDecrypt: Boolean,
    settings: SecuritySettingsState,
    encryptSources: List<StagedSourceTarget>,
    encryptDestinationUri: Uri?,
    decryptTarget: StagedSourceTarget?,
    decryptDestinationUri: Uri?,
    recoveryEnvelopeUri: Uri?,
    lastEncryptionResult: EncryptionJobResult?,
    lastDecryptionResult: DecryptionJobResult?,
    onPickFilesToEncrypt: () -> Unit,
    onPickFolderToEncrypt: () -> Unit,
    onRemoveEncryptSource: (Uri) -> Unit,
    onPickEncryptDestination: () -> Unit,
    onPickArchiveToDecrypt: () -> Unit,
    onPickDecryptDestination: () -> Unit,
    onPickRecoveryEnvelope: () -> Unit,
    onStartEncrypt: (
        archiveName: String,
        password: CharArray,
        level: CompressionLevel,
        encryptHeaders: Boolean,
        solid: Boolean,
        threads: Int,
        verifyAfter: Boolean,
        generateRecoveryKey: Boolean
    ) -> Unit,
    onStartDecryptPassword: (CharArray) -> Unit,
    onStartDecryptRecovery: (String) -> Unit,
    onStartVerifyArchive: (Uri, String, CharArray) -> Unit,
    onDismissEncryptionResult: () -> Unit,
    onDismissDecryptionResult: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var mode by remember(initialModeDecrypt) { mutableIntStateOf(if (initialModeDecrypt) 1 else 0) }

    // Encrypt state
    var archiveName by remember { mutableStateOf("USBVault_Archive.7z") }
    var encPassword by remember { mutableStateOf("") }
    var encConfirm by remember { mutableStateOf("") }
    var showEncPass by remember { mutableStateOf(false) }
    var compressionLevel by remember(settings.defaultCompressionLevel) {
        mutableStateOf(
            CompressionLevel.entries.firstOrNull { it.level == settings.defaultCompressionLevel }
                ?: CompressionLevel.NORMAL
        )
    }
    var encryptHeaders by remember(settings.defaultEncryptHeaders) { mutableStateOf(settings.defaultEncryptHeaders) }
    var solidMode by remember(settings.defaultSolidMode) { mutableStateOf(settings.defaultSolidMode) }
    var verifyAfter by remember(settings.defaultVerifyAfterEncrypt) { mutableStateOf(settings.defaultVerifyAfterEncrypt) }
    var generateRecoveryKey by remember { mutableStateOf(true) }
    var threadCount by remember(settings.defaultThreadCount) { mutableIntStateOf(settings.defaultThreadCount) }

    // Decrypt state
    var decPassword by remember { mutableStateOf("") }
    var showDecPass by remember { mutableStateOf(false) }
    var useRecoveryMode by remember { mutableStateOf(false) }
    var recoveryKeyInput by remember { mutableStateOf("") }

    LaunchedEffect(encryptSources) {
        if (encryptSources.size == 1) {
            val base = encryptSources.first().name.substringBeforeLast('.')
            archiveName = "${base}_vault.7z"
        }
    }

    val assessment = remember(encPassword) {
        PasswordStrengthAnalyzer.analyze(encPassword.toCharArray())
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Crypto Studio", style = MaterialTheme.typography.headlineMedium, color = CrispWhite)
            Text(
                text = "Standard AES-256 .7z • Cross-platform Windows / Linux / macOS",
                style = MaterialTheme.typography.labelMedium,
                color = ElectricCyan
            )
        }

        // Mode switcher
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FilterChip(
                    selected = mode == 0,
                    onClick = { mode = 0 },
                    modifier = Modifier.weight(1f),
                    label = { Text("Encrypt to .7z") },
                    leadingIcon = { Icon(Icons.Rounded.EnhancedEncryption, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
                FilterChip(
                    selected = mode == 1,
                    onClick = { mode = 1 },
                    modifier = Modifier.weight(1f),
                    label = { Text("Decrypt / Verify") },
                    leadingIcon = { Icon(Icons.Rounded.LockOpen, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
            }
        }

        if (mode == 0) {
            // 1. Source files/folders
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("1. Files & Folders (${encryptSources.size})", style = MaterialTheme.typography.titleMedium, color = CrispWhite)
                        StatusPill("Originals Preserved", EmeraldSafe)
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onPickFilesToEncrypt, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) {
                            Icon(Icons.Rounded.Add, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(4.dp))
                            Text("Add Files", color = CrispWhite)
                        }
                        OutlinedButton(onClick = onPickFolderToEncrypt, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) {
                            Icon(Icons.Rounded.CreateNewFolder, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(4.dp))
                            Text("Add Folder", color = CrispWhite)
                        }
                    }

                    if (encryptSources.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        encryptSources.forEach { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Icon(
                                        imageVector = if (item.isDirectory) Icons.Rounded.Folder else Icons.Rounded.InsertDriveFile,
                                        contentDescription = null,
                                        tint = if (item.isDirectory) AmberWarn else ElectricCyan,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.size(8.dp))
                                    Text(item.name, style = MaterialTheme.typography.bodyMedium, color = CrispWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                IconButton(onClick = { onRemoveEncryptSource(item.uri) }, modifier = Modifier.size(28.dp)) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Remove", tint = SlateMuted, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }

            // 2. Destination & Archive Name
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("2. USB Output Container", style = MaterialTheme.typography.titleMedium, color = CrispWhite)
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = archiveName,
                        onValueChange = { archiveName = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Output Archive Name (.7z)") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ElectricBlue,
                            unfocusedBorderColor = NavyGlassBorder,
                            focusedTextColor = CrispWhite,
                            unfocusedTextColor = CrispWhite
                        )
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Destination Folder", style = MaterialTheme.typography.labelMedium, color = SlateSecondary)
                            Text(
                                text = encryptDestinationUri?.lastPathSegment ?: "Not selected",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (encryptDestinationUri != null) ElectricCyan else AmberWarn,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        TextButton(onClick = onPickEncryptDestination) {
                            Text("Change", color = ElectricBlue)
                        }
                    }
                }
            }

            // 3. Password & Recovery Key
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), highlightBorder = true) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("3. AES-256 Passphrase", style = MaterialTheme.typography.titleMedium, color = CrispWhite)
                        Row {
                            TextButton(onClick = {
                                val gen = PasswordStrengthAnalyzer.generatePassphrase(5)
                                encPassword = gen
                                encConfirm = gen
                                showEncPass = true
                            }) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.size(4.dp))
                                Text("Passphrase", color = ElectricCyan)
                            }
                            TextButton(onClick = {
                                val gen = PasswordStrengthAnalyzer.generateStrongPassword(20)
                                encPassword = gen
                                encConfirm = gen
                                showEncPass = true
                            }) {
                                Text("20-Char", color = ElectricBlue)
                            }
                        }
                    }

                    OutlinedTextField(
                        value = encPassword,
                        onValueChange = { encPassword = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Encryption Password") },
                        singleLine = true,
                        visualTransformation = if (showEncPass) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            Row {
                                if (encPassword.isNotEmpty()) {
                                    IconButton(onClick = {
                                        Formatters.copySensitiveWithAutoClear(
                                            context, scope, "USB Vault Password", encPassword, settings.clipboardClearSeconds
                                        )
                                    }) {
                                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy", tint = ElectricCyan, modifier = Modifier.size(18.dp))
                                    }
                                }
                                IconButton(onClick = { showEncPass = !showEncPass }) {
                                    Icon(
                                        imageVector = if (showEncPass) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = "Toggle",
                                        tint = SlateSecondary
                                    )
                                }
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ElectricBlue,
                            unfocusedBorderColor = NavyGlassBorder,
                            focusedTextColor = CrispWhite,
                            unfocusedTextColor = CrispWhite
                        )
                    )

                    Spacer(Modifier.height(10.dp))
                    PasswordStrengthMeter(assessment = assessment)
                    Spacer(Modifier.height(10.dp))

                    OutlinedTextField(
                        value = encConfirm,
                        onValueChange = { encConfirm = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Confirm Encryption Password") },
                        singleLine = true,
                        visualTransformation = if (showEncPass) VisualTransformation.None else PasswordVisualTransformation(),
                        isError = encConfirm.isNotEmpty() && encConfirm != encPassword,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ElectricBlue,
                            unfocusedBorderColor = NavyGlassBorder,
                            focusedTextColor = CrispWhite,
                            unfocusedTextColor = CrispWhite
                        )
                    )
                }
            }

            // 4. Compression & Security Options
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("4. Compression & 7-Zip Parameters", style = MaterialTheme.typography.titleMedium, color = CrispWhite)
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CompressionLevel.entries.forEach { lvl ->
                            FilterChip(
                                selected = compressionLevel == lvl,
                                onClick = { compressionLevel = lvl },
                                label = { Text("${lvl.label} (${lvl.level})") }
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    StudioToggleRow("Encrypt Archive Headers (-mhe=on)", "Hides filenames, folder tree, and sizes", encryptHeaders) { encryptHeaders = it }
                    StudioToggleRow("Verify Integrity After Creation", "In-memory AES-256 + CRC-32 validation", verifyAfter) { verifyAfter = it }
                    StudioToggleRow("Generate Offline Recovery Key (.uvkey)", "256-bit key + AES-256-GCM recovery envelope", generateRecoveryKey) { generateRecoveryKey = it }
                    StudioToggleRow("Solid LZMA2 Block Mode", "Higher compression ratio for similar files", solidMode) { solidMode = it }

                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("CPU Threads", style = MaterialTheme.typography.bodyMedium, color = SlateSecondary)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(1, 2, 4).forEach { t ->
                                FilterChip(
                                    selected = threadCount == t,
                                    onClick = { threadCount = t },
                                    label = { Text("${t}T") }
                                )
                            }
                        }
                    }
                }
            }

            // Action CTA
            item {
                val canEncrypt = encryptSources.isNotEmpty() &&
                    encryptDestinationUri != null &&
                    encPassword.isNotEmpty() &&
                    encPassword == encConfirm

                ElectricPrimaryButton(
                    text = "Encrypt to Standard AES-256 .7z",
                    icon = Icons.Rounded.EnhancedEncryption,
                    enabled = canEncrypt,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        val secret = encPassword.toCharArray()
                        encPassword = ""
                        encConfirm = ""
                        onStartEncrypt(
                            archiveName,
                            secret,
                            compressionLevel,
                            encryptHeaders,
                            solidMode,
                            threadCount,
                            verifyAfter,
                            generateRecoveryKey
                        )
                    }
                )
            }
        } else {
            // DECRYPT & VERIFY MODE
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), highlightBorder = true) {
                    Text("1. Target .7z Vault", style = MaterialTheme.typography.titleMedium, color = CrispWhite)
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = decryptTarget?.name ?: "No .7z archive selected",
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (decryptTarget != null) ElectricCyan else SlateMuted,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        OutlinedButton(onClick = onPickArchiveToDecrypt, shape = RoundedCornerShape(12.dp)) {
                            Text("Choose .7z", color = CrispWhite)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Extract Destination", style = MaterialTheme.typography.labelMedium, color = SlateSecondary)
                            Text(
                                text = decryptDestinationUri?.lastPathSegment ?: "Select USB or device folder",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (decryptDestinationUri != null) CrispWhite else AmberWarn,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        TextButton(onClick = onPickDecryptDestination) {
                            Text("Select Folder", color = ElectricBlue)
                        }
                    }
                }
            }

            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = !useRecoveryMode,
                            onClick = { useRecoveryMode = false },
                            label = { Text("Password") }
                        )
                        FilterChip(
                            selected = useRecoveryMode,
                            onClick = { useRecoveryMode = true },
                            label = { Text("Offline Recovery Key") },
                            leadingIcon = { Icon(Icons.Rounded.VpnKey, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        )
                    }

                    Spacer(Modifier.height(12.dp))

                    if (!useRecoveryMode) {
                        OutlinedTextField(
                            value = decPassword,
                            onValueChange = { decPassword = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Archive Password") },
                            singleLine = true,
                            visualTransformation = if (showDecPass) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showDecPass = !showDecPass }) {
                                    Icon(
                                        imageVector = if (showDecPass) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = "Toggle",
                                        tint = SlateSecondary
                                    )
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = ElectricBlue,
                                unfocusedBorderColor = NavyGlassBorder,
                                focusedTextColor = CrispWhite,
                                unfocusedTextColor = CrispWhite
                            )
                        )

                        Spacer(Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ElectricPrimaryButton(
                                text = "Decrypt",
                                icon = Icons.Rounded.LockOpen,
                                enabled = decryptTarget != null && decryptDestinationUri != null && decPassword.isNotEmpty(),
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    val secret = decPassword.toCharArray()
                                    decPassword = ""
                                    onStartDecryptPassword(secret)
                                }
                            )
                            OutlinedButton(
                                onClick = {
                                    val target = decryptTarget
                                    if (target != null) {
                                        val secret = decPassword.toCharArray()
                                        decPassword = ""
                                        onStartVerifyArchive(target.uri, target.name, secret)
                                    }
                                },
                                enabled = decryptTarget != null && decPassword.isNotEmpty(),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = EmeraldSafe, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.size(6.dp))
                                Text("Verify CRC", color = CrispWhite)
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Companion .uvkey Envelope", style = MaterialTheme.typography.labelMedium, color = SlateSecondary)
                                Text(
                                    text = recoveryEnvelopeUri?.lastPathSegment ?: "Select archive.7z.uvkey file",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (recoveryEnvelopeUri != null) EmeraldSafe else AmberWarn,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            OutlinedButton(onClick = onPickRecoveryEnvelope, shape = RoundedCornerShape(12.dp)) {
                                Text("Pick .uvkey", color = CrispWhite)
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = recoveryKeyInput,
                            onValueChange = { recoveryKeyInput = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Offline Recovery Key (UVRK-...)") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = ElectricBlue,
                                unfocusedBorderColor = NavyGlassBorder,
                                focusedTextColor = CrispWhite,
                                unfocusedTextColor = CrispWhite
                            )
                        )
                        val validKey = RecoveryKeyManager.validateRecoveryKeyFormat(recoveryKeyInput)
                        if (recoveryKeyInput.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            StatusPill(
                                label = if (validKey) "Checksum Valid" else "Check characters & dashes",
                                color = if (validKey) EmeraldSafe else AmberWarn
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                        ElectricPrimaryButton(
                            text = "Recover & Decrypt Vault",
                            icon = Icons.Rounded.VpnKey,
                            enabled = decryptTarget != null && recoveryEnvelopeUri != null && decryptDestinationUri != null && validKey,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                val key = recoveryKeyInput
                                recoveryKeyInput = ""
                                onStartDecryptRecovery(key)
                            }
                        )
                    }
                }
            }
        }
    }

    // Encryption Result + Recovery Key Display Dialog
    lastEncryptionResult?.let { res ->
        AlertDialog(
            onDismissRequest = onDismissEncryptionResult,
            containerColor = NavyCardSurface,
            title = { Text("Vault Encrypted Successfully", color = EmeraldSafe) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${res.archiveName} (${Formatters.formatBytes(res.archiveBytes)})", style = MaterialTheme.typography.titleMedium, color = CrispWhite)
                    Text(
                        text = "${res.itemCount} item(s) • Originals untouched • Duration ${Formatters.formatDuration(res.durationMs)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SlateSecondary
                    )
                    Text("SHA-256: ${Formatters.formatShortHash(res.sha256)}", style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
                    if (res.verifiedOk) {
                        StatusPill("Post-Encrypt CRC-32 Verified", EmeraldSafe)
                    }
                    res.recoveryKey?.let { key ->
                        Spacer(Modifier.height(6.dp))
                        Text("OFFLINE RECOVERY KEY (SAVE NOW — SHOWN ONCE):", style = MaterialTheme.typography.labelMedium, color = AmberWarn)
                        GlassCard(cornerRadius = 12.dp, contentPadding = PaddingValues(10.dp)) {
                            Text(key, style = MaterialTheme.typography.labelMedium, color = CrispWhite)
                        }
                        OutlinedButton(
                            onClick = {
                                val sheet = RecoveryKeyManager.formatPrintableRecoverySheet(
                                    res.archiveName, res.sha256, key, res.recoveryFingerprint.orEmpty()
                                )
                                Formatters.copySensitiveWithAutoClear(
                                    context, scope, "USB Vault Recovery Key", sheet, settings.clipboardClearSeconds
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(6.dp))
                            Text("Copy Recovery Sheet (${settings.clipboardClearSeconds}s auto-clear)", color = CrispWhite)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = onDismissEncryptionResult) { Text("Done", color = ElectricCyan) }
            }
        )
    }

    // Decryption Result Dialog
    lastDecryptionResult?.let { res ->
        AlertDialog(
            onDismissRequest = onDismissDecryptionResult,
            containerColor = NavyCardSurface,
            title = { Text("Decryption Complete", color = EmeraldSafe) },
            text = {
                Text(
                    text = "Extracted ${res.filesExtracted} file(s) (${Formatters.formatBytes(res.bytesExtracted)}) in ${Formatters.formatDuration(res.durationMs)}. Original .7z archive remains intact.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = CrispWhite
                )
            },
            confirmButton = {
                TextButton(onClick = onDismissDecryptionResult) { Text("OK", color = ElectricCyan) }
            }
        )
    }
}

@Composable
private fun StudioToggleRow(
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
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = SlateSecondary)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
