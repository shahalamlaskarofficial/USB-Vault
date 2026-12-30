package com.usbvault.app.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.EnhancedEncryption
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.usbvault.app.core.usb.ConnectedUsbHardware
import com.usbvault.app.core.usb.MountedDrive
import com.usbvault.app.core.util.Formatters
import com.usbvault.app.data.local.ActivityLogEntity
import com.usbvault.app.data.local.VaultRecordEntity
import com.usbvault.app.ui.components.ElectricPrimaryButton
import com.usbvault.app.ui.components.GlassCard
import com.usbvault.app.ui.components.MetricStatTile
import com.usbvault.app.ui.components.StatusPill
import com.usbvault.app.ui.theme.AmberWarn
import com.usbvault.app.ui.theme.CrispWhite
import com.usbvault.app.ui.theme.CrimsonDanger
import com.usbvault.app.ui.theme.ElectricBlue
import com.usbvault.app.ui.theme.ElectricCyan
import com.usbvault.app.ui.theme.EmeraldSafe
import com.usbvault.app.ui.theme.NavyDeepSurface
import com.usbvault.app.ui.theme.SlateMuted
import com.usbvault.app.ui.theme.SlateSecondary

@Composable
fun DashboardScreen(
    connectedHardware: List<ConnectedUsbHardware>,
    mountedDrives: List<MountedDrive>,
    vaults: List<VaultRecordEntity>,
    recentLogs: List<ActivityLogEntity>,
    stagingBytes: Long,
    engineVersion: String,
    onMountUsbClick: () -> Unit,
    onRefreshDrives: () -> Unit,
    onSelectDrive: (MountedDrive) -> Unit,
    onUnmountDrive: (MountedDrive) -> Unit,
    onOpenCryptoStudio: () -> Unit,
    onOpenHistory: () -> Unit,
    onScrubTemp: () -> Unit,
    onLockNow: () -> Unit
) {
    val totalEncryptedBytes = vaults.sumOf { it.sizeBytes }
    val verifiedCount = vaults.count { it.verificationStatus == "VERIFIED" }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("USB VAULT", style = MaterialTheme.typography.headlineMedium, color = CrispWhite)
                    Text(
                        text = "$engineVersion • AES-256 Offline",
                        style = MaterialTheme.typography.labelMedium,
                        color = ElectricCyan
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    IconButton(onClick = onOpenHistory) {
                        Icon(Icons.Rounded.History, contentDescription = "History", tint = SlateSecondary)
                    }
                    IconButton(onClick = onRefreshDrives) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh USB", tint = SlateSecondary)
                    }
                    IconButton(onClick = onLockNow) {
                        Icon(Icons.Rounded.Lock, contentDescription = "Lock Vault", tint = ElectricBlue)
                    }
                }
            }
        }

        // Hero Security & Hardware Status Card
        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                highlightBorder = true,
                cornerRadius = 24.dp
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        StatusPill(
                            label = if (mountedDrives.any { it.isOnline }) "USB OTG READY" else "NO DRIVE MOUNTED",
                            color = if (mountedDrives.any { it.isOnline }) EmeraldSafe else AmberWarn,
                            icon = Icons.Rounded.Usb
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Zero-Cloud USB Encryption",
                            style = MaterialTheme.typography.titleLarge,
                            color = CrispWhite
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Standard AES-256 .7z containers with encrypted headers (-mhe=on). Originals are never deleted.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SlateSecondary
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(ElectricBlue.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Shield, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(28.dp))
                    }
                }

                Spacer(Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ElectricPrimaryButton(
                        text = "Mount USB Drive",
                        icon = Icons.Rounded.Add,
                        onClick = onMountUsbClick,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = onOpenCryptoStudio,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.EnhancedEncryption, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Encrypt Now", color = CrispWhite, maxLines = 1)
                    }
                }
            }
        }

        // Metrics Grid
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MetricStatTile(
                    label = "PROTECTED VAULTS",
                    value = vaults.size.toString(),
                    subtitle = "$verifiedCount verified CRC-32",
                    accent = ElectricBlue,
                    icon = Icons.Rounded.Inventory2,
                    modifier = Modifier.weight(1f)
                )
                MetricStatTile(
                    label = "ENCRYPTED DATA",
                    value = Formatters.formatBytes(totalEncryptedBytes),
                    subtitle = "${mountedDrives.count { it.isOnline }} drive(s) online",
                    accent = ElectricCyan,
                    icon = Icons.Rounded.VerifiedUser,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Detected USB Hardware section
        if (connectedHardware.isNotEmpty()) {
            item {
                Text(
                    text = "DETECTED USB HARDWARE (${connectedHardware.size})",
                    style = MaterialTheme.typography.labelMedium,
                    color = SlateSecondary
                )
            }
            items(connectedHardware, key = { it.deviceId }) { hw ->
                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(ElectricBlue.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Usb, contentDescription = null, tint = ElectricCyan)
                            }
                            Column {
                                Text(hw.displayName, style = MaterialTheme.typography.titleMedium, color = CrispWhite)
                                Text(
                                    text = "${hw.vendorIdHex} • ${hw.productIdHex}" +
                                        (hw.volumeState?.let { " • $it" } ?: ""),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = SlateSecondary
                                )
                            }
                        }
                        TextButton(onClick = onMountUsbClick) {
                            Text("Grant SAF", color = ElectricCyan)
                        }
                    }
                }
            }
        }

        // Mounted Drives Manager
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("MOUNTED USB DRIVES", style = MaterialTheme.typography.labelMedium, color = SlateSecondary)
                TextButton(onClick = onMountUsbClick) {
                    Text("+ Mount Drive", color = ElectricBlue)
                }
            }
        }

        if (mountedDrives.isEmpty()) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("No USB drive mounted yet", style = MaterialTheme.typography.titleMedium, color = CrispWhite)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Plug in a USB-C / OTG flash drive or SSD, then tap 'Mount USB Drive' and select its root folder.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SlateSecondary
                    )
                }
            }
        } else {
            items(mountedDrives, key = { it.treeUri.toString() }) { drive ->
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { onSelectDrive(drive) }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(drive.displayName, style = MaterialTheme.typography.titleMedium, color = CrispWhite)
                            Text(drive.volumeLabel, style = MaterialTheme.typography.labelMedium, color = SlateSecondary)
                        }
                        StatusPill(
                            label = if (drive.isOnline) "ONLINE" else "OFFLINE",
                            color = if (drive.isOnline) EmeraldSafe else CrimsonDanger
                        )
                    }
                    if (drive.totalBytes > 0L) {
                        Spacer(Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = { drive.usedFraction },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape),
                            color = ElectricBlue,
                            trackColor = NavyDeepSurface
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Used ${Formatters.formatBytes(drive.usedBytes)} of ${Formatters.formatBytes(drive.totalBytes)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = SlateSecondary
                            )
                            Text(
                                text = "${Formatters.formatBytes(drive.availableBytes)} free",
                                style = MaterialTheme.typography.labelMedium,
                                color = ElectricCyan
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { onUnmountDrive(drive) }) {
                            Text("Unmount", color = SlateMuted)
                        }
                        TextButton(onClick = { onSelectDrive(drive) }) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(4.dp))
                            Text("Open Explorer", color = ElectricCyan)
                        }
                    }
                }
            }
        }

        // Workspace Hygiene Tile
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Staging Workspace Hygiene", style = MaterialTheme.typography.titleMedium, color = CrispWhite)
                        Text(
                            text = if (stagingBytes == 0L) "0 B residual temporary data"
                            else "${Formatters.formatBytes(stagingBytes)} waiting for wipe",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (stagingBytes == 0L) EmeraldSafe else AmberWarn
                        )
                    }
                    OutlinedButton(onClick = onScrubTemp, shape = RoundedCornerShape(12.dp)) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Scrub Now", color = CrispWhite)
                    }
                }
            }
        }

        // Recent Activity Preview
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("RECENT AUDIT EVENTS", style = MaterialTheme.typography.labelMedium, color = SlateSecondary)
                TextButton(onClick = onOpenHistory) {
                    Text("View All", color = ElectricBlue)
                }
            }
        }

        if (recentLogs.isEmpty()) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("No operations recorded yet.", style = MaterialTheme.typography.bodyMedium, color = SlateMuted)
                }
            }
        } else {
            items(recentLogs.take(4), key = { it.id }) { log ->
                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 14.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(log.title, style = MaterialTheme.typography.titleMedium, color = CrispWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(log.detail, style = MaterialTheme.typography.bodyMedium, color = SlateSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Spacer(Modifier.size(8.dp))
                        StatusPill(
                            label = log.status,
                            color = when (log.status) {
                                "SUCCESS" -> EmeraldSafe
                                "WARNING", "CANCELLED" -> AmberWarn
                                else -> CrimsonDanger
                            }
                        )
                    }
                }
            }
        }
    }
}
