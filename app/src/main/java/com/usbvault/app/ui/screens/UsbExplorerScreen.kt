package com.usbvault.app.ui.screens

import android.net.Uri
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.EnhancedEncryption
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.usbvault.app.core.usb.BreadcrumbNode
import com.usbvault.app.core.usb.ExplorerEntry
import com.usbvault.app.core.usb.ExplorerFilter
import com.usbvault.app.core.usb.MountedDrive
import com.usbvault.app.core.usb.SortOption
import com.usbvault.app.core.util.Formatters
import com.usbvault.app.ui.components.ElectricPrimaryButton
import com.usbvault.app.ui.components.GlassCard
import com.usbvault.app.ui.components.StatusPill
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
fun UsbExplorerScreen(
    mountedDrives: List<MountedDrive>,
    activeDrive: MountedDrive?,
    breadcrumbs: List<BreadcrumbNode>,
    entries: List<ExplorerEntry>,
    selectedUris: Set<Uri>,
    searchQuery: String,
    sortOption: SortOption,
    filter: ExplorerFilter,
    onMountUsb: () -> Unit,
    onSelectDrive: (MountedDrive) -> Unit,
    onOpenDirectory: (ExplorerEntry) -> Unit,
    onNavigateBreadcrumb: (Int) -> Unit,
    onNavigateUp: () -> Unit,
    onRefresh: () -> Unit,
    onSearchChange: (String) -> Unit,
    onSortChange: (SortOption) -> Unit,
    onFilterChange: (ExplorerFilter) -> Unit,
    onToggleSelect: (Uri) -> Unit,
    onClearSelection: () -> Unit,
    onCreateFolder: (String) -> Unit,
    onRenameEntry: (ExplorerEntry, String) -> Unit,
    onEncryptSelected: () -> Unit,
    onEncryptSingle: (ExplorerEntry) -> Unit,
    onDecryptVault: (ExplorerEntry) -> Unit
) {
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }
    var renameTarget by remember { mutableStateOf<ExplorerEntry?>(null) }
    var renameInput by remember { mutableStateOf("") }
    var showSortMenu by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (breadcrumbs.size > 1) {
                    IconButton(onClick = onNavigateUp) {
                        Icon(Icons.Rounded.ArrowBack, contentDescription = "Up", tint = CrispWhite)
                    }
                }
                Column {
                    Text("USB Explorer", style = MaterialTheme.typography.headlineMedium, color = CrispWhite)
                    Text(
                        text = activeDrive?.displayName ?: "No USB mounted",
                        style = MaterialTheme.typography.labelMedium,
                        color = ElectricCyan
                    )
                }
            }
            Row {
                IconButton(onClick = { showNewFolderDialog = true }, enabled = activeDrive != null) {
                    Icon(Icons.Rounded.CreateNewFolder, contentDescription = "New Folder", tint = SlateSecondary)
                }
                Box {
                    IconButton(onClick = { showSortMenu = true }) {
                        Icon(Icons.Rounded.Sort, contentDescription = "Sort", tint = SlateSecondary)
                    }
                    DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                        SortOption.entries.forEach { opt ->
                            DropdownMenuItem(
                                text = { Text(opt.label) },
                                onClick = {
                                    onSortChange(opt)
                                    showSortMenu = false
                                }
                            )
                        }
                    }
                }
                IconButton(onClick = onRefresh) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = SlateSecondary)
                }
            }
        }

        if (activeDrive == null) {
            Spacer(Modifier.height(24.dp))
            GlassCard(modifier = Modifier.fillMaxWidth(), highlightBorder = true) {
                Icon(Icons.Rounded.Usb, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(36.dp))
                Spacer(Modifier.height(10.dp))
                Text("Mount a USB OTG / USB-C Drive", style = MaterialTheme.typography.titleLarge, color = CrispWhite)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Grant Android Storage Access Framework permission once to browse folders, encrypt files directly on USB, and verify .7z archives.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SlateSecondary
                )
                Spacer(Modifier.height(14.dp))
                ElectricPrimaryButton(
                    text = "Select USB Drive Root",
                    icon = Icons.Rounded.Usb,
                    onClick = onMountUsb,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            return
        }

        // Drive switcher chips if multiple mounted
        if (mountedDrives.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                mountedDrives.forEach { d ->
                    FilterChip(
                        selected = d.treeUri == activeDrive.treeUri,
                        onClick = { onSelectDrive(d) },
                        label = { Text(d.displayName) }
                    )
                }
            }
        }

        // Breadcrumb bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            breadcrumbs.forEachIndexed { idx, node ->
                TextButton(
                    onClick = { onNavigateBreadcrumb(idx) },
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = node.label,
                        color = if (idx == breadcrumbs.lastIndex) ElectricCyan else SlateSecondary,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
                if (idx < breadcrumbs.lastIndex) {
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = SlateMuted, modifier = Modifier.size(16.dp))
                }
            }
        }

        // Search input
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Search files, folders, or .7z vaults...", color = SlateMuted) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = SlateSecondary) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = ElectricBlue,
                unfocusedBorderColor = NavyGlassBorder,
                focusedTextColor = CrispWhite,
                unfocusedTextColor = CrispWhite
            )
        )

        Spacer(Modifier.height(8.dp))

        // Filter row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ExplorerFilter.entries.forEach { f ->
                FilterChip(
                    selected = filter == f,
                    onClick = { onFilterChange(f) },
                    label = { Text(f.label) }
                )
            }
        }

        // Multi-select action bar
        if (selectedUris.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                highlightBorder = true,
                cornerRadius = 16.dp,
                contentPadding = PaddingValues(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("${selectedUris.size} item(s) selected", style = MaterialTheme.typography.titleMedium, color = CrispWhite)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton(onClick = onClearSelection) { Text("Clear", color = SlateSecondary) }
                        ElectricPrimaryButton(
                            text = "Encrypt",
                            icon = Icons.Rounded.EnhancedEncryption,
                            onClick = onEncryptSelected
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (entries.isEmpty()) {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text("This folder is empty or no items match the filter.", style = MaterialTheme.typography.bodyMedium, color = SlateMuted)
                    }
                }
            } else {
                items(entries, key = { it.uri.toString() }) { entry ->
                    val isSelected = entry.uri in selectedUris
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        highlightBorder = isSelected || entry.isSevenZip,
                        cornerRadius = 16.dp,
                        onClick = {
                            if (entry.isDirectory) onOpenDirectory(entry)
                            else if (entry.isSevenZip) onDecryptVault(entry)
                            else onToggleSelect(entry.uri)
                        },
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            IconButton(
                                onClick = { onToggleSelect(entry.uri) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = if (isSelected) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                                    contentDescription = "Select",
                                    tint = if (isSelected) ElectricCyan else SlateMuted
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(
                                        when {
                                            entry.isSevenZip -> ElectricBlue.copy(alpha = 0.22f)
                                            entry.isRecoveryEnvelope -> EmeraldSafe.copy(alpha = 0.18f)
                                            entry.isDirectory -> AmberWarn.copy(alpha = 0.16f)
                                            else -> NavyCardSurface
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = when {
                                        entry.isSevenZip -> Icons.Rounded.Lock
                                        entry.isRecoveryEnvelope -> Icons.Rounded.VpnKey
                                        entry.isDirectory -> Icons.Rounded.Folder
                                        else -> Icons.Rounded.InsertDriveFile
                                    },
                                    contentDescription = null,
                                    tint = when {
                                        entry.isSevenZip -> ElectricCyan
                                        entry.isRecoveryEnvelope -> EmeraldSafe
                                        entry.isDirectory -> AmberWarn
                                        else -> SlateSecondary
                                    }
                                )
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = CrispWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = if (entry.isDirectory) "Folder" else Formatters.formatBytes(entry.sizeBytes),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = SlateSecondary
                                    )
                                    if (entry.isSevenZip) {
                                        StatusPill("7Z VAULT", ElectricCyan)
                                    } else if (entry.isRecoveryEnvelope) {
                                        StatusPill("UVKEY", EmeraldSafe)
                                    }
                                }
                            }

                            IconButton(
                                onClick = {
                                    renameTarget = entry
                                    renameInput = entry.name
                                },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(Icons.Rounded.DriveFileRenameOutline, contentDescription = "Rename", tint = SlateMuted, modifier = Modifier.size(18.dp))
                            }

                            if (entry.isSevenZip) {
                                IconButton(
                                    onClick = { onDecryptVault(entry) },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(Icons.Rounded.LockOpen, contentDescription = "Decrypt", tint = ElectricCyan, modifier = Modifier.size(19.dp))
                                }
                            } else {
                                IconButton(
                                    onClick = { onEncryptSingle(entry) },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(Icons.Rounded.EnhancedEncryption, contentDescription = "Encrypt", tint = ElectricBlue, modifier = Modifier.size(19.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewFolderDialog) {
        AlertDialog(
            onDismissRequest = { showNewFolderDialog = false },
            containerColor = NavyCardSurface,
            title = { Text("Create USB Folder", color = CrispWhite) },
            text = {
                OutlinedTextField(
                    value = newFolderName,
                    onValueChange = { newFolderName = it },
                    label = { Text("Folder name") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (newFolderName.isNotBlank()) onCreateFolder(newFolderName)
                        newFolderName = ""
                        showNewFolderDialog = false
                    }
                ) { Text("Create", color = ElectricCyan) }
            },
            dismissButton = {
                TextButton(onClick = { showNewFolderDialog = false }) { Text("Cancel", color = SlateSecondary) }
            }
        )
    }

    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = NavyCardSurface,
            title = { Text("Rename on USB", color = CrispWhite) },
            text = {
                OutlinedTextField(
                    value = renameInput,
                    onValueChange = { renameInput = it },
                    label = { Text("New name") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (renameInput.isNotBlank()) onRenameEntry(target, renameInput)
                        renameTarget = null
                    }
                ) { Text("Save", color = ElectricCyan) }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("Cancel", color = SlateSecondary) }
            }
        )
    }
}
