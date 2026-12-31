package com.usbvault.app.ui.screens

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EnhancedEncryption
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.usbvault.app.core.usb.ConnectedUsbHardware
import com.usbvault.app.core.usb.MountedDrive
import com.usbvault.app.core.util.Formatters
import com.usbvault.app.data.local.ActivityLogEntity
import com.usbvault.app.data.local.VaultRecordEntity
import com.usbvault.app.ui.components.HairlineDivider
import com.usbvault.app.ui.components.PrimaryActionButton
import com.usbvault.app.ui.components.SecondaryActionButton
import com.usbvault.app.ui.components.SectionLabel
import com.usbvault.app.ui.components.StatusDot
import com.usbvault.app.ui.components.UtilitySurface
import com.usbvault.app.ui.theme.AccentPrimary
import com.usbvault.app.ui.theme.CarbonElevated
import com.usbvault.app.ui.theme.InkMuted
import com.usbvault.app.ui.theme.InkPrimary
import com.usbvault.app.ui.theme.InkSecondary
import com.usbvault.app.ui.theme.StatusAmber
import com.usbvault.app.ui.theme.StatusGreen
import com.usbvault.app.ui.theme.StatusRed

@Composable
fun DashboardScreen(
    connectedHardware: List<ConnectedUsbHardware>,
    mountedDrives: List<MountedDrive>,
    vaults: List<VaultRecordEntity>,
    recentLogs: List<ActivityLogEntity>,
    onMountUsbClick: () -> Unit,
    onRefreshDrives: () -> Unit,
    onSelectDrive: (MountedDrive) -> Unit,
    onUnmountDrive: (MountedDrive) -> Unit,
    onOpenEncrypt: () -> Unit,
    onOpenDecrypt: () -> Unit,
    onOpenVaults: () -> Unit,
    onOpenHistory: () -> Unit,
    onLockNow: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Minimal Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("USB Vault", style = MaterialTheme.typography.headlineMedium, color = InkPrimary)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onRefreshDrives) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = InkSecondary)
                    }
                    IconButton(onClick = onLockNow) {
                        Icon(Icons.Rounded.Lock, contentDescription = "Lock", tint = InkPrimary)
                    }
                }
            }
        }

        // Primary Actions
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PrimaryActionButton(
                    text = "Encrypt",
                    icon = Icons.Rounded.EnhancedEncryption,
                    onClick = onOpenEncrypt,
                    modifier = Modifier.weight(1f)
                )
                SecondaryActionButton(
                    text = "Decrypt",
                    icon = Icons.Rounded.LockOpen,
                    onClick = onOpenDecrypt,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Detected Unmounted USB Hardware Notice (only shown when hardware is plugged in)
        if (connectedHardware.isNotEmpty() && mountedDrives.none { it.isOnline && it.isRemovableUsb }) {
            item {
                UtilitySurface(
                    modifier = Modifier.fillMaxWidth(),
                    elevated = true,
                    onClick = onMountUsbClick,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Usb, contentDescription = null, tint = InkPrimary, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = connectedHardware.first().displayName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = InkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text("USB detected — tap to grant folder access", style = MaterialTheme.typography.bodyMedium, color = InkSecondary)
                            }
                        }
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = InkMuted)
                    }
                }
            }
        }

        // Drives Section
        item {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionLabel("Drives")
                    TextButton(onClick = onMountUsbClick, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = InkPrimary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Mount", color = InkPrimary, style = MaterialTheme.typography.labelLarge)
                    }
                }

                if (mountedDrives.isEmpty()) {
                    UtilitySurface(modifier = Modifier.fillMaxWidth()) {
                        Text("No USB drive mounted", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Connect a USB-C or OTG drive and mount its root folder to browse and encrypt files.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkSecondary
                        )
                        Spacer(Modifier.height(14.dp))
                        SecondaryActionButton(
                            text = "Mount USB Drive",
                            icon = Icons.Rounded.Usb,
                            onClick = onMountUsbClick,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                } else {
                    UtilitySurface(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(0.dp)) {
                        mountedDrives.forEachIndexed { idx, drive ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectDrive(drive) }
                                    .padding(horizontal = 16.dp, vertical = 14.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.Usb, contentDescription = null, tint = InkPrimary, modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(
                                                text = drive.displayName,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = InkPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            StatusDot(if (drive.isOnline) StatusGreen else StatusRed)
                                        }
                                        val spaceLabel = if (drive.totalBytes > 0L) {
                                            "${Formatters.formatBytes(drive.availableBytes)} free of ${Formatters.formatBytes(drive.totalBytes)}"
                                        } else {
                                            if (drive.isOnline) "Ready" else "Disconnected"
                                        }
                                        Text(spaceLabel, style = MaterialTheme.typography.bodyMedium, color = InkSecondary)
                                    }
                                    IconButton(
                                        onClick = { onUnmountDrive(drive) },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Unmount", tint = InkMuted, modifier = Modifier.size(16.dp))
                                    }
                                }
                                if (drive.totalBytes > 0L) {
                                    Spacer(Modifier.height(10.dp))
                                    LinearProgressIndicator(
                                        progress = { drive.usedFraction },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(4.dp)
                                            .clip(CircleShape),
                                        color = AccentPrimary,
                                        trackColor = CarbonElevated
                                    )
                                }
                            }
                            if (idx < mountedDrives.lastIndex) HairlineDivider()
                        }
                    }
                }
            }
        }

        // Vaults Compact Row
        item {
            Column {
                SectionLabel("Vaults")
                UtilitySurface(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onOpenVaults,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Inventory2, contentDescription = null, tint = InkPrimary, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "${vaults.size} encrypted archive(s)",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = InkPrimary
                                )
                                val totalBytes = vaults.sumOf { it.sizeBytes }
                                Text(
                                    text = if (vaults.isEmpty()) "No vaults indexed yet" else Formatters.formatBytes(totalBytes),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = InkSecondary
                                )
                            }
                        }
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = InkMuted)
                    }
                }
            }
        }

        // Minimal Recent Activity
        if (recentLogs.isNotEmpty()) {
            item {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SectionLabel("Recent")
                        TextButton(onClick = onOpenHistory, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)) {
                            Text("See all", color = InkSecondary, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                    UtilitySurface(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(0.dp)) {
                        val preview = recentLogs.take(3)
                        preview.forEachIndexed { idx, log ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(onClick = onOpenHistory)
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StatusDot(
                                    color = when (log.status) {
                                        "SUCCESS" -> StatusGreen
                                        "WARNING", "CANCELLED" -> StatusAmber
                                        else -> StatusRed
                                    }
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = log.title,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = InkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = Formatters.formatTimestamp(log.timestampMs),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = InkMuted
                                    )
                                }
                            }
                            if (idx < preview.lastIndex) HairlineDivider()
                        }
                    }
                }
            }
        }
    }
}
