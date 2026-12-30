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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.usbvault.app.core.util.Formatters
import com.usbvault.app.data.local.ActivityLogEntity
import com.usbvault.app.ui.components.GlassCard
import com.usbvault.app.ui.components.StatusPill
import com.usbvault.app.ui.theme.AmberWarn
import com.usbvault.app.ui.theme.CrispWhite
import com.usbvault.app.ui.theme.CrimsonDanger
import com.usbvault.app.ui.theme.ElectricCyan
import com.usbvault.app.ui.theme.EmeraldSafe
import com.usbvault.app.ui.theme.SlateMuted
import com.usbvault.app.ui.theme.SlateSecondary

@Composable
fun ActivityHistoryScreen(
    logs: List<ActivityLogEntity>,
    onBack: () -> Unit,
    onClearHistory: () -> Unit
) {
    val filters = listOf("ALL", "ENCRYPT", "DECRYPT", "VERIFY", "USB", "SECURITY", "CLEANUP")
    var selectedFilter by remember { mutableStateOf("ALL") }

    val visibleLogs = remember(logs, selectedFilter) {
        if (selectedFilter == "ALL") logs else logs.filter { it.actionType == selectedFilter }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Rounded.ArrowBack, contentDescription = "Back", tint = CrispWhite)
                }
                Column {
                    Text("Activity Audit Log", style = MaterialTheme.typography.headlineMedium, color = CrispWhite)
                    Text("${visibleLogs.size} local security event(s)", style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
                }
            }
            IconButton(onClick = onClearHistory, enabled = logs.isNotEmpty()) {
                Icon(Icons.Rounded.DeleteSweep, contentDescription = "Clear", tint = SlateSecondary)
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            filters.forEach { f ->
                FilterChip(
                    selected = selectedFilter == f,
                    onClick = { selectedFilter = f },
                    label = { Text(f) }
                )
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (visibleLogs.isEmpty()) {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text("No activity logs recorded for this category.", style = MaterialTheme.typography.bodyMedium, color = SlateMuted)
                    }
                }
            } else {
                items(visibleLogs, key = { it.id }) { log ->
                    GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusPill(log.actionType, ElectricCyan)
                            StatusPill(
                                label = log.status,
                                color = when (log.status) {
                                    "SUCCESS" -> EmeraldSafe
                                    "WARNING", "CANCELLED" -> AmberWarn
                                    else -> CrimsonDanger
                                }
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(log.title, style = MaterialTheme.typography.titleMedium, color = CrispWhite)
                        Text(log.detail, style = MaterialTheme.typography.bodyMedium, color = SlateSecondary)
                        Spacer(Modifier.height(6.dp))
                        val meta = buildString {
                            append(Formatters.formatTimestamp(log.timestampMs))
                            if (log.durationMs > 0L) append(" • ${Formatters.formatDuration(log.durationMs)}")
                            if (log.bytesProcessed > 0L) append(" • ${Formatters.formatBytes(log.bytesProcessed)}")
                        }
                        Text(meta, style = MaterialTheme.typography.labelMedium, color = SlateMuted)
                    }
                }
            }
        }
    }
}
