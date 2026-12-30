package com.usbvault.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.usbvault.app.core.util.Formatters
import com.usbvault.app.data.repository.ActiveOperationState
import com.usbvault.app.ui.theme.CrispWhite
import com.usbvault.app.ui.theme.CrimsonDanger
import com.usbvault.app.ui.theme.ElectricBlue
import com.usbvault.app.ui.theme.ElectricCyan
import com.usbvault.app.ui.theme.NavyDeepSurface
import com.usbvault.app.ui.theme.SlateSecondary

@Composable
fun ActiveOperationOverlay(
    operation: ActiveOperationState?,
    onCancel: () -> Unit
) {
    AnimatedVisibility(
        visible = operation != null,
        enter = fadeIn(),
        exit = fadeOut()
    ) {
        val op = operation ?: return@AnimatedVisibility
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xC9040812))
                .padding(22.dp),
            contentAlignment = Alignment.Center
        ) {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                highlightBorder = true,
                cornerRadius = 24.dp
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(ElectricBlue.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = ElectricCyan)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = op.kind.label,
                            style = MaterialTheme.typography.titleMedium,
                            color = CrispWhite
                        )
                        Text(
                            text = op.title,
                            style = MaterialTheme.typography.bodyMedium,
                            color = SlateSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "${(op.progress * 100).toInt()}%",
                        style = MaterialTheme.typography.titleLarge,
                        color = ElectricCyan
                    )
                }

                Spacer(Modifier.height(16.dp))

                LinearProgressIndicator(
                    progress = { op.progress.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(6.dp)),
                    color = ElectricBlue,
                    trackColor = NavyDeepSurface
                )

                Spacer(Modifier.height(12.dp))

                Text(
                    text = op.stageLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = CrispWhite
                )
                if (op.currentFile.isNotBlank()) {
                    Text(
                        text = op.currentFile,
                        style = MaterialTheme.typography.labelMedium,
                        color = SlateSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Throughput: ${Formatters.formatSpeed(op.speedBytesPerSec)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = SlateSecondary
                    )
                    val byteSummary = if (op.totalBytes > 0L) {
                        "${Formatters.formatBytes(op.processedBytes)} / ${Formatters.formatBytes(op.totalBytes)}"
                    } else {
                        "${op.itemsCompleted}/${op.totalItems} items"
                    }
                    Text(
                        text = byteSummary,
                        style = MaterialTheme.typography.labelMedium,
                        color = SlateSecondary
                    )
                }

                Spacer(Modifier.height(16.dp))

                OutlinedButton(
                    onClick = onCancel,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Cancel & Wipe Temp Workspace", color = CrimsonDanger)
                }
            }
        }
    }
}
