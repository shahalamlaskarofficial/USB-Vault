package com.usbvault.app.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteOutline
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.usbvault.app.core.util.Formatters
import com.usbvault.app.data.local.ActivityLogEntity
import com.usbvault.app.ui.components.HairlineDivider
import com.usbvault.app.ui.components.StatusDot
import com.usbvault.app.ui.components.UtilitySurface
import com.usbvault.app.ui.theme.InkMuted
import com.usbvault.app.ui.theme.InkPrimary
import com.usbvault.app.ui.theme.InkSecondary
import com.usbvault.app.ui.theme.StatusAmber
import com.usbvault.app.ui.theme.StatusGreen
import com.usbvault.app.ui.theme.StatusRed

@Composable
fun ActivityHistoryScreen(
    logs: List<ActivityLogEntity>,
    onBack: () -> Unit,
    onClearHistory: () -> Unit
) {
    val filters = listOf("ALL", "ENCRYPT", "DECRYPT", "VERIFY", "USB", "SECURITY")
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
                    Icon(Icons.Rounded.ArrowBack, contentDescription = "Back", tint = InkPrimary)
                }
                Text("Activity", style = MaterialTheme.typography.headlineMedium, color = InkPrimary)
            }
            IconButton(onClick = onClearHistory, enabled = logs.isNotEmpty()) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Clear", tint = InkSecondary)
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
                    label = { Text(f.lowercase().replaceFirstChar { it.uppercase() }) }
                )
            }
        }

        if (visibleLogs.isEmpty()) {
            UtilitySurface(modifier = Modifier.fillMaxWidth()) {
                Text("No activity recorded", style = MaterialTheme.typography.bodyMedium, color = InkMuted)
            }
        } else {
            UtilitySurface(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(0.dp)
            ) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 32.dp)
                ) {
                    itemsIndexed(visibleLogs, key = { _, log -> log.id }) { idx, log ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            StatusDot(
                                color = when (log.status) {
                                    "SUCCESS" -> StatusGreen
                                    "WARNING", "CANCELLED" -> StatusAmber
                                    else -> StatusRed
                                },
                                modifier = Modifier.padding(top = 6.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(log.title, style = MaterialTheme.typography.bodyLarge, color = InkPrimary)
                                Text(
                                    text = log.detail,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = InkSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = Formatters.formatTimestamp(log.timestampMs),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = InkMuted
                                )
                            }
                        }
                        if (idx < visibleLogs.lastIndex) HairlineDivider()
                    }
                }
            }
        }
    }
}
