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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.EnhancedEncryption
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.usbvault.app.ui.theme.CrispWhite
import com.usbvault.app.ui.theme.ElectricBlue
import com.usbvault.app.ui.theme.NavyGlassBorder
import com.usbvault.app.ui.theme.SlateMuted

enum class VaultDestination(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    DASHBOARD("dashboard", "Dashboard", Icons.Rounded.Dashboard),
    EXPLORER("explorer", "USB", Icons.Rounded.FolderOpen),
    CRYPTO("crypto", "Encrypt", Icons.Rounded.EnhancedEncryption),
    VAULTS("vaults", "Vaults", Icons.Rounded.Inventory2),
    SECURITY("security", "Security", Icons.Rounded.Shield)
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
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(
                    Brush.horizontalGradient(
                        listOf(Color(0xEE0D1933), Color(0xEE091226), Color(0xEE0D1933))
                    )
                )
                .border(1.dp, NavyGlassBorder, RoundedCornerShape(28.dp))
                .padding(horizontal = 8.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            VaultDestination.entries.forEach { dest ->
                val selected = currentRoute == dest.route
                val tint by animateColorAsState(
                    targetValue = if (selected) CrispWhite else SlateMuted,
                    animationSpec = tween(180),
                    label = "navTint"
                )
                val pillBg by animateColorAsState(
                    targetValue = if (selected) ElectricBlue.copy(alpha = 0.24f) else Color.Transparent,
                    animationSpec = tween(180),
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
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(if (selected) ElectricBlue else Color.Transparent),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = dest.icon,
                            contentDescription = dest.label,
                            tint = tint,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    Text(
                        text = dest.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) CrispWhite else SlateMuted,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
