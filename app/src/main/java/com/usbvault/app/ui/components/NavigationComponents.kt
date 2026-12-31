package com.usbvault.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EnhancedEncryption
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.usbvault.app.ui.theme.HairlineBorder
import com.usbvault.app.ui.theme.InkMuted
import com.usbvault.app.ui.theme.InkPrimary

enum class VaultDestination(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    DASHBOARD("dashboard", "Home", Icons.Rounded.Home),
    EXPLORER("explorer", "Files", Icons.Rounded.FolderOpen),
    CRYPTO("crypto", "Encrypt", Icons.Rounded.EnhancedEncryption),
    VAULTS("vaults", "Vaults", Icons.Rounded.Inventory2),
    SECURITY("security", "Settings", Icons.Rounded.Settings)
}

@Composable
fun FloatingCapsuleNavBar(
    currentRoute: String,
    onSelect: (VaultDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(Color(0xEB15181C))
                .border(1.dp, HairlineBorder, RoundedCornerShape(26.dp))
                .padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            VaultDestination.entries.forEach { dest ->
                val selected = currentRoute == dest.route
                val tint by animateColorAsState(
                    targetValue = if (selected) InkPrimary else InkMuted,
                    animationSpec = tween(160),
                    label = "navTint"
                )
                val pillBg by animateColorAsState(
                    targetValue = if (selected) Color(0xFF23272F) else Color.Transparent,
                    animationSpec = tween(160),
                    label = "navPill"
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(20.dp))
                        .background(pillBg)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onSelect(dest) }
                        .padding(vertical = 7.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = dest.icon,
                        contentDescription = dest.label,
                        tint = tint,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = dest.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = tint,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
