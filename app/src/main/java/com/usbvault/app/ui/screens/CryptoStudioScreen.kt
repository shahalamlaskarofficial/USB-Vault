package com.usbvault.app.ui.screens

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import com.usbvault.app.ui.components.HairlineDivider
import com.usbvault.app.ui.components.PasswordStrengthMeter
import com.usbvault.app.ui.components.PrimaryActionButton
import com.usbvault.app.ui.components.SecondaryActionButton
import com.usbvault.app.ui.components.SectionLabel
import com.usbvault.app.ui.components.UtilitySurface
import com.usbvault.app.ui.components.utilityTextFieldColors
import com.usbvault.app.ui.state.StagedSourceTarget
import com.usbvault.app.ui.theme.AccentOnPrimary
import com.usbvault.app.ui.theme.AccentPrimary
import com.usbvault.app.ui.theme.CarbonElevated
import com.usbvault.app.ui.theme.CarbonSurface
import com.usbvault.app.ui.theme.HairlineBorder
import com.usbvault.app.ui.theme.InkMuted
import com.usbvault.app.ui.theme.InkPrimary
import com.usbvault.app.ui.theme.InkSecondary
import com.usbvault.app.ui.theme.StatusAmber
import com.usbvault.app.ui.theme.StatusGreen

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

    // Encrypt form state
    var archiveName by remember { mutableStateOf("Archive.7z") }
    var encPassword by remember { mutableStateOf("") }
    var encConfirm by remember { mutableStateOf("") }
    var showEncPass by remember { mutableStateOf(false) }
    var showAdvanced by remember { mutableStateOf(false) }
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

    // Decrypt form state
    var decPassword by remember { mutableStateOf("") }
    var showDecPass by remember { mutableStateOf(false) }
    var useRecoveryMode by remember { mutableStateOf(false) }
    var recoveryKeyInput by remember { mutableStateOf("") }

    LaunchedEffect(encryptSources) {
        if (encryptSources.size == 1) {
            val base = encryptSources.first().name.substringBeforeLast('.')
            archiveName = "$base.7z"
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
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                text = if (mode == 0) "Encrypt" else "Decrypt",
                style = MaterialTheme.typography.headlineMedium,
                color = InkPrimary
            )
        }

        // Clean Segmented Switch
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(CarbonSurface)
                    .border(1.dp, HairlineBorder, RoundedCornerShape(12.dp))
                    .padding(4.dp)
            ) {
                listOf("Encrypt", "Decrypt").forEachIndexed { idx, label ->
                    val active = mode == idx
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (active) AccentPrimary else Color.Transparent)
                            .clickable { mode = idx }
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (active) AccentOnPrimary else InkSecondary
                        )
                    }
                }
            }
        }

        if (mode == 0) {
            // 1. Sources
            item {
                Column {
                    SectionLabel("Files & Folders")
                    UtilitySurface(modifier = Modifier.fillMaxWidth()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SecondaryActionButton(
                                text = "Add Files",
                                icon = Icons.Rounded.Add,
                                onClick = onPickFilesToEncrypt,
                                modifier = Modifier.weight(1f)
                            )
                            SecondaryActionButton(
                                text = "Add Folder",
                                icon = Icons.Rounded.CreateNewFolder,
                                onClick = onPickFolderToEncrypt,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (encryptSources.isNotEmpty()) {
                            Spacer(Modifier.height(10.dp))
                            HairlineDivider()
                            encryptSources.forEachIndexed { idx, item ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (item.isDirectory) Icons.Rounded.Folder else Icons.Rounded.InsertDriveFile,
                                        contentDescription = null,
                                        tint = if (item.isDirectory) StatusAmber else InkSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = item.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = InkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(onClick = { onRemoveEncryptSource(item.uri) }, modifier = Modifier.size(28.dp)) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Remove", tint = InkMuted, modifier = Modifier.size(16.dp))
                                    }
                                }
                                if (idx < encryptSources.lastIndex) HairlineDivider()
                            }
                        }
                    }
                }
            }

            // 2. Output
            item {
                Column {
                    SectionLabel("Output")
                    UtilitySurface(modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = archiveName,
                            onValueChange = { archiveName = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Archive name (.7z)") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = utilityTextFieldColors()
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onPickEncryptDestination),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Save to", style = MaterialTheme.typography.labelMedium, color = InkMuted)
                                Text(
                                    text = encryptDestinationUri?.lastPathSegment ?: "Select destination folder",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (encryptDestinationUri != null) InkPrimary else StatusAmber,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text("Change", style = MaterialTheme.typography.labelLarge, color = InkSecondary)
                        }
                    }
                }
            }

            // 3. Password
            item {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SectionLabel("Password")
                        TextButton(
                            onClick = {
                                val gen = PasswordStrengthAnalyzer.generateStrongPassword(18)
                                encPassword = gen
                                encConfirm = gen
                                showEncPass = true
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                        ) {
                            Text("Generate", color = InkPrimary, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                    UtilitySurface(modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = encPassword,
                            onValueChange = { encPassword = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Password") },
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
                                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy", tint = InkSecondary, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                    IconButton(onClick = { showEncPass = !showEncPass }) {
                                        Icon(
                                            imageVector = if (showEncPass) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                            contentDescription = "Toggle",
                                            tint = InkSecondary
                                        )
                                    }
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = utilityTextFieldColors()
                        )
                        if (encPassword.isNotEmpty()) {
                            Spacer(Modifier.height(10.dp))
                            PasswordStrengthMeter(assessment = assessment)
                        }
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = encConfirm,
                            onValueChange = { encConfirm = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Confirm password") },
                            singleLine = true,
                            visualTransformation = if (showEncPass) VisualTransformation.None else PasswordVisualTransformation(),
                            isError = encConfirm.isNotEmpty() && encConfirm != encPassword,
                            shape = RoundedCornerShape(12.dp),
                            colors = utilityTextFieldColors()
                        )
                    }
                }
            }

            // 4. Collapsible Advanced Options
            item {
                UtilitySurface(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(0.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showAdvanced = !showAdvanced }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Options", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                            Text(
                                text = "${compressionLevel.label} · ${if (encryptHeaders) "Encrypted headers" else "Plain headers"}" +
                                    if (generateRecoveryKey) " · Recovery key" else "",
                                style = MaterialTheme.typography.bodyMedium,
                                color = InkSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = if (showAdvanced) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = "Toggle options",
                            tint = InkSecondary
                        )
                    }

                    AnimatedVisibility(visible = showAdvanced) {
                        Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp)) {
                            HairlineDivider()
                            Spacer(Modifier.height(12.dp))
                            Text("Compression", style = MaterialTheme.typography.labelMedium, color = InkMuted)
                            Spacer(Modifier.height(6.dp))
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
                                        label = { Text(lvl.label) }
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            OptionSwitchRow("Encrypt filenames & headers", encryptHeaders) { encryptHeaders = it }
                            OptionSwitchRow("Generate offline recovery key", generateRecoveryKey) { generateRecoveryKey = it }
                            OptionSwitchRow("Verify after encryption", verifyAfter) { verifyAfter = it }
                            OptionSwitchRow("Solid archive", solidMode) { solidMode = it }
                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Threads", style = MaterialTheme.typography.bodyMedium, color = InkSecondary)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(1, 2, 4).forEach { t ->
                                        FilterChip(
                                            selected = threadCount == t,
                                            onClick = { threadCount = t },
                                            label = { Text("$t") }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Primary CTA
            item {
                val canEncrypt = encryptSources.isNotEmpty() &&
                    encryptDestinationUri != null &&
                    encPassword.isNotEmpty() &&
                    encPassword == encConfirm

                PrimaryActionButton(
                    text = "Encrypt to .7z",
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
            // DECRYPT MODE
            item {
                Column {
                    SectionLabel("Archive & Destination")
                    UtilitySurface(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(0.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onPickArchiveToDecrypt)
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Archive (.7z)", style = MaterialTheme.typography.labelMedium, color = InkMuted)
                                Text(
                                    text = decryptTarget?.name ?: "Choose .7z file",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = if (decryptTarget != null) InkPrimary else InkSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text("Choose", style = MaterialTheme.typography.labelLarge, color = InkSecondary)
                        }
                        HairlineDivider()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onPickDecryptDestination)
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Extract to", style = MaterialTheme.typography.labelMedium, color = InkMuted)
                                Text(
                                    text = decryptDestinationUri?.lastPathSegment ?: "Choose destination folder",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = if (decryptDestinationUri != null) InkPrimary else StatusAmber,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text("Change", style = MaterialTheme.typography.labelLarge, color = InkSecondary)
                        }
                    }
                }
            }

            item {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SectionLabel(if (useRecoveryMode) "Recovery Key" else "Password")
                        TextButton(
                            onClick = { useRecoveryMode = !useRecoveryMode },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                        ) {
                            Text(
                                text = if (useRecoveryMode) "Use password" else "Use recovery key",
                                color = InkSecondary,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }

                    UtilitySurface(modifier = Modifier.fillMaxWidth()) {
                        if (!useRecoveryMode) {
                            OutlinedTextField(
                                value = decPassword,
                                onValueChange = { decPassword = it },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("Archive password") },
                                singleLine = true,
                                visualTransformation = if (showDecPass) VisualTransformation.None else PasswordVisualTransformation(),
                                trailingIcon = {
                                    IconButton(onClick = { showDecPass = !showDecPass }) {
                                        Icon(
                                            imageVector = if (showDecPass) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                            contentDescription = "Toggle",
                                            tint = InkSecondary
                                        )
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = utilityTextFieldColors()
                            )
                            Spacer(Modifier.height(14.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                PrimaryActionButton(
                                    text = "Decrypt",
                                    enabled = decryptTarget != null && decryptDestinationUri != null && decPassword.isNotEmpty(),
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        val secret = decPassword.toCharArray()
                                        decPassword = ""
                                        onStartDecryptPassword(secret)
                                    }
                                )
                                SecondaryActionButton(
                                    text = "Verify",
                                    enabled = decryptTarget != null && decPassword.isNotEmpty(),
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        val target = decryptTarget
                                        if (target != null) {
                                            val secret = decPassword.toCharArray()
                                            decPassword = ""
                                            onStartVerifyArchive(target.uri, target.name, secret)
                                        }
                                    }
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(onClick = onPickRecoveryEnvelope)
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Recovery file (.uvkey)", style = MaterialTheme.typography.labelMedium, color = InkMuted)
                                    Text(
                                        text = recoveryEnvelopeUri?.lastPathSegment ?: "Select companion .uvkey file",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (recoveryEnvelopeUri != null) StatusGreen else StatusAmber,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text("Choose", style = MaterialTheme.typography.labelLarge, color = InkSecondary)
                            }
                            Spacer(Modifier.height(10.dp))
                            OutlinedTextField(
                                value = recoveryKeyInput,
                                onValueChange = { recoveryKeyInput = it },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("UVRK-...") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                colors = utilityTextFieldColors()
                            )
                            val validKey = RecoveryKeyManager.validateRecoveryKeyFormat(recoveryKeyInput)
                            if (recoveryKeyInput.isNotBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = if (validKey) "Key format valid" else "Check key characters",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (validKey) StatusGreen else StatusAmber
                                )
                            }
                            Spacer(Modifier.height(14.dp))
                            PrimaryActionButton(
                                text = "Recover & Decrypt",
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
    }

    // Encryption Complete Dialog
    lastEncryptionResult?.let { res ->
        AlertDialog(
            onDismissRequest = onDismissEncryptionResult,
            containerColor = CarbonSurface,
            title = { Text("Encryption Complete", color = InkPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "${res.archiveName} · ${Formatters.formatBytes(res.archiveBytes)}",
                        style = MaterialTheme.typography.titleMedium,
                        color = InkPrimary
                    )
                    Text(
                        text = "${res.itemCount} item(s) encrypted. Original files were not modified.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkSecondary
                    )
                    res.recoveryKey?.let { key ->
                        Spacer(Modifier.height(4.dp))
                        Text("Save recovery key (shown once)", style = MaterialTheme.typography.labelMedium, color = StatusAmber)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(CarbonElevated)
                                .padding(10.dp)
                        ) {
                            Text(key, style = MaterialTheme.typography.labelMedium, color = InkPrimary)
                        }
                        SecondaryActionButton(
                            text = "Copy Recovery Key",
                            icon = Icons.Rounded.ContentCopy,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                val sheet = RecoveryKeyManager.formatPrintableRecoverySheet(
                                    res.archiveName, res.sha256, key, res.recoveryFingerprint.orEmpty()
                                )
                                Formatters.copySensitiveWithAutoClear(
                                    context, scope, "USB Vault Recovery Key", sheet, settings.clipboardClearSeconds
                                )
                            }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = onDismissEncryptionResult) { Text("Done", color = InkPrimary) }
            }
        )
    }

    lastDecryptionResult?.let { res ->
        AlertDialog(
            onDismissRequest = onDismissDecryptionResult,
            containerColor = CarbonSurface,
            title = { Text("Decryption Complete", color = InkPrimary) },
            text = {
                Text(
                    text = "Extracted ${res.filesExtracted} file(s) (${Formatters.formatBytes(res.bytesExtracted)}).",
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = onDismissDecryptionResult) { Text("Done", color = InkPrimary) }
            }
        )
    }
}

@Composable
private fun OptionSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = InkPrimary, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
