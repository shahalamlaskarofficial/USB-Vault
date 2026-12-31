package com.usbvault.app.ui.screens

import android.net.Uri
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.usbvault.app.core.usb.BreadcrumbNode
import com.usbvault.app.core.usb.ExplorerEntry
import com.usbvault.app.core.usb.ExplorerFilter
import com.usbvault.app.core.usb.MountedDrive
import com.usbvault.app.core.usb.SortOption
import com.usbvault.app.core.util.Formatters
import com.usbvault.app.ui.components.HairlineDivider
import com.usbvault.app.ui.components.PrimaryActionButton
import com.usbvault.app.ui.components.UtilitySurface
import com.usbvault.app.ui.components.utilityTextFieldColors
import com.usbvault.app.ui.theme.CarbonSurface
import com.usbvault.app.ui.theme.InkMuted
import com.usbvault.app.ui.theme.InkPrimary
import com.usbvault.app.ui.theme.InkSecondary
import com.usbvault.app.ui.theme.StatusAmber
import com.usbvault.app.ui.theme.StatusGreen
import com.usbvault.app.ui.theme.SteelAccent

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
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                if (breadcrumbs.size > 1) {
                    IconButton(onClick = onNavigateUp) {
                        Icon(Icons.Rounded.ArrowBack, contentDescription = "Back", tint = InkPrimary)
                    }
                }
                Text(
                    text = activeDrive?.displayName ?: "Files",
                    style = MaterialTheme.typography.headlineMedium,
                    color = InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (activeDrive != null) {
                Row {
                    IconButton(onClick = { showNewFolderDialog = true }) {
                        Icon(Icons.Rounded.CreateNewFolder, contentDescription = "New Folder", tint = InkSecondary)
                    }
                    Box {
                        IconButton(onClick = { showSortMenu = true }) {
                            Icon(Icons.Rounded.Sort, contentDescription = "Sort", tint = InkSecondary)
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
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = InkSecondary)
                    }
                }
            }
        }

        if (activeDrive == null) {
            Spacer(Modifier.height(20.dp))
            UtilitySurface(modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.Usb, contentDescription = null, tint = InkPrimary, modifier = Modifier.size(28.dp))
                Spacer(Modifier.height(10.dp))
                Text("No drive mounted", style = MaterialTheme.typography.titleLarge, color = InkPrimary)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Mount a USB drive to browse, encrypt, and decrypt files.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSecondary
                )
                Spacer(Modifier.height(14.dp))
                PrimaryActionButton(
                    text = "Mount USB Drive",
                    icon = Icons.Rounded.Usb,
                    onClick = onMountUsb,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        } else {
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

            if (breadcrumbs.size > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    breadcrumbs.forEachIndexed { idx, node ->
                        TextButton(
                            onClick = { onNavigateBreadcrumb(idx) },
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                        ) {
                            Text(
                                text = node.label,
                                color = if (idx == breadcrumbs.lastIndex) InkPrimary else InkMuted,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                        if (idx < breadcrumbs.lastIndex) {
                            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = InkMuted, modifier = Modifier.size(14.dp))
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Search", color = InkMuted) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = InkMuted, modifier = Modifier.size(18.dp)) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = utilityTextFieldColors()
            )

            Spacer(Modifier.height(8.dp))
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

            if (selectedUris.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                UtilitySurface(
                    modifier = Modifier.fillMaxWidth(),
                    elevated = true,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("${selectedUris.size} selected", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = onClearSelection) { Text("Clear", color = InkSecondary) }
                            PrimaryActionButton(text = "Encrypt", onClick = onEncryptSelected)
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            if (entries.isEmpty()) {
                UtilitySurface(modifier = Modifier.fillMaxWidth()) {
                    Text("Folder is empty", style = MaterialTheme.typography.bodyMedium, color = InkMuted)
                }
            } else {
                UtilitySurface(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(0.dp)
                ) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 96.dp)
                    ) {
                        itemsIndexed(entries, key = { _, e -> e.uri.toString() }) { index, entry ->
                            val isSelected = entry.uri in selectedUris
                            var rowMenuOpen by remember { mutableStateOf(false) }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (entry.isDirectory) onOpenDirectory(entry)
                                        else if (entry.isSevenZip) onDecryptVault(entry)
                                        else onToggleSelect(entry.uri)
                                    }
                                    .padding(horizontal = 10.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = { onToggleSelect(entry.uri) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isSelected) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                                        contentDescription = "Select",
                                        tint = if (isSelected) InkPrimary else InkMuted,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                                Spacer(Modifier.width(4.dp))
                                Icon(
                                    imageVector = when {
                                        entry.isSevenZip -> Icons.Rounded.Lock
                                        entry.isRecoveryEnvelope -> Icons.Rounded.VpnKey
                                        entry.isDirectory -> Icons.Rounded.Folder
                                        else -> Icons.Rounded.InsertDriveFile
                                    },
                                    contentDescription = null,
                                    tint = when {
                                        entry.isSevenZip -> SteelAccent
                                        entry.isRecoveryEnvelope -> StatusGreen
                                        entry.isDirectory -> StatusAmber
                                        else -> InkSecondary
                                    },
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = entry.name,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = InkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val meta = if (entry.isDirectory) "Folder" else Formatters.formatBytes(entry.sizeBytes)
                                    Text(meta, style = MaterialTheme.typography.labelMedium, color = InkMuted)
                                }

                                Box {
                                    IconButton(
                                        onClick = { rowMenuOpen = true },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(Icons.Rounded.MoreVert, contentDescription = "More", tint = InkMuted, modifier = Modifier.size(18.dp))
                                    }
                                    DropdownMenu(expanded = rowMenuOpen, onDismissRequest = { rowMenuOpen = false }) {
                                        if (entry.isSevenZip) {
                                            DropdownMenuItem(
                                                text = { Text("Decrypt") },
                                                onClick = {
                                                    rowMenuOpen = false
                                                    onDecryptVault(entry)
                                                }
                                            )
                                        } else {
                                            DropdownMenuItem(
                                                text = { Text("Encrypt to .7z") },
                                                onClick = {
                                                    rowMenuOpen = false
                                                    onEncryptSingle(entry)
                                                }
                                            )
                                        }
                                        DropdownMenuItem(
                                            text = { Text("Rename") },
                                            onClick = {
                                                rowMenuOpen = false
                                                renameTarget = entry
                                                renameInput = entry.name
                                            }
                                        )
                                    }
                                }
                            }
                            if (index < entries.lastIndex) HairlineDivider()
                        }
                    }
                }
            }
        }
    }

    if (showNewFolderDialog) {
        AlertDialog(
            onDismissRequest = { showNewFolderDialog = false },
            containerColor = CarbonSurface,
            title = { Text("New Folder", color = InkPrimary) },
            text = {
                OutlinedTextField(
                    value = newFolderName,
                    onValueChange = { newFolderName = it },
                    label = { Text("Folder name") },
                    singleLine = true,
                    colors = utilityTextFieldColors()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (newFolderName.isNotBlank()) onCreateFolder(newFolderName)
                        newFolderName = ""
                        showNewFolderDialog = false
                    }
                ) { Text("Create", color = InkPrimary) }
            },
            dismissButton = {
                TextButton(onClick = { showNewFolderDialog = false }) { Text("Cancel", color = InkSecondary) }
            }
        )
    }

    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = CarbonSurface,
            title = { Text("Rename", color = InkPrimary) },
            text = {
                OutlinedTextField(
                    value = renameInput,
                    onValueChange = { renameInput = it },
                    label = { Text("New name") },
                    singleLine = true,
                    colors = utilityTextFieldColors()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (renameInput.isNotBlank()) onRenameEntry(target, renameInput)
                        renameTarget = null
                    }
                ) { Text("Save", color = InkPrimary) }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("Cancel", color = InkSecondary) }
            }
        )
    }
}
