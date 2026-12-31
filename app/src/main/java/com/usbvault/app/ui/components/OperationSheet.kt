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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.usbvault.app.core.util.Formatters
import com.usbvault.app.data.repository.ActiveOperationState
import com.usbvault.app.ui.theme.AccentPrimary
import com.usbvault.app.ui.theme.CarbonElevated
import com.usbvault.app.ui.theme.InkMuted
import com.usbvault.app.ui.theme.InkPrimary
import com.usbvault.app.ui.theme.InkSecondary
import com.usbvault.app.ui.theme.StatusRed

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
                .background(Color(0xC807080A))
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            UtilitySurface(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 18.dp
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(op.kind.label, style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                        Text(
                            text = op.title,
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "${(op.progress * 100).toInt()}%",
                        style = MaterialTheme.typography.titleLarge,
                        color = InkPrimary
                    )
                }

                Spacer(Modifier.height(14.dp))

                LinearProgressIndicator(
                    progress = { op.progress.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = AccentPrimary,
                    trackColor = CarbonElevated
                )

                Spacer(Modifier.height(10.dp))

                Text(
                    text = op.currentFile.ifBlank { op.stageLabel },
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = Formatters.formatSpeed(op.speedBytesPerSec),
                        style = MaterialTheme.typography.labelMedium,
                        color = InkMuted
                    )
                    if (op.totalBytes > 0L) {
                        Text(
                            text = "${Formatters.formatBytes(op.processedBytes)} / ${Formatters.formatBytes(op.totalBytes)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = InkMuted
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onCancel) {
                        Text("Cancel", color = StatusRed)
                    }
                }
            }
        }
    }
}
