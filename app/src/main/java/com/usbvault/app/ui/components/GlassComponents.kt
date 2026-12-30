package com.usbvault.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.usbvault.app.core.crypto.PasswordAssessment
import com.usbvault.app.core.crypto.StrengthTier
import com.usbvault.app.ui.theme.AmberWarn
import com.usbvault.app.ui.theme.CrispWhite
import com.usbvault.app.ui.theme.CrimsonDanger
import com.usbvault.app.ui.theme.ElectricBlue
import com.usbvault.app.ui.theme.ElectricBlueBright
import com.usbvault.app.ui.theme.ElectricCyan
import com.usbvault.app.ui.theme.EmeraldSafe
import com.usbvault.app.ui.theme.NavyCardSurface
import com.usbvault.app.ui.theme.NavyDeepSurface
import com.usbvault.app.ui.theme.NavyGlassBorder
import com.usbvault.app.ui.theme.NavyObsidian
import com.usbvault.app.ui.theme.SlateMuted
import com.usbvault.app.ui.theme.SlateSecondary

@Composable
fun VaultBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF09142B),
                        NavyObsidian,
                        Color(0xFF050914)
                    )
                )
            )
    ) {
        content()
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    highlightBorder: Boolean = false,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val borderBrush = if (highlightBorder) {
        Brush.linearGradient(listOf(ElectricBlue.copy(alpha = 0.85f), ElectricCyan.copy(alpha = 0.45f)))
    } else {
        Brush.linearGradient(listOf(NavyGlassBorder, Color(0x18FFFFFF)))
    }
    val fillBrush = Brush.linearGradient(
        colors = listOf(
            Color(0xD9122140),
            Color(0xCC0B152B)
        )
    )

    Column(
        modifier = modifier
            .clip(shape)
            .background(fillBrush)
            .border(width = 1.dp, brush = borderBrush, shape = shape)
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
            .padding(contentPadding),
        content = content
    )
}

@Composable
fun StatusPill(
    label: String,
    color: Color,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = color.copy(alpha = 0.14f),
        shape = CircleShape,
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(13.dp))
            } else {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(color)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun ElectricPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(50.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = ElectricBlue,
            contentColor = CrispWhite,
            disabledContainerColor = NavyCardSurface,
            disabledContentColor = SlateMuted
        )
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text = text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun MetricStatTile(
    label: String,
    value: String,
    subtitle: String,
    accent: Color = ElectricBlue,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    GlassCard(
        modifier = modifier,
        cornerRadius = 18.dp,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = SlateSecondary
            )
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium,
            color = CrispWhite,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = SlateMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun PasswordStrengthMeter(
    assessment: PasswordAssessment,
    modifier: Modifier = Modifier
) {
    val targetColor = when (assessment.tier) {
        StrengthTier.EMPTY -> SlateMuted
        StrengthTier.CRITICAL -> CrimsonDanger
        StrengthTier.WEAK -> Color(0xFFF97316)
        StrengthTier.MODERATE -> AmberWarn
        StrengthTier.STRONG -> ElectricBlueBright
        StrengthTier.FORTRESS -> EmeraldSafe
    }
    val barColor by animateColorAsState(targetColor, tween(250), label = "strengthColor")
    val barProgress by animateFloatAsState(assessment.tier.score, tween(300), label = "strengthFill")

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${assessment.tier.label} • ${assessment.entropyBits.toInt()} bits",
                style = MaterialTheme.typography.labelLarge,
                color = barColor
            )
            Text(
                text = "Offline 7z: ${assessment.crackTimeEstimate}",
                style = MaterialTheme.typography.labelMedium,
                color = SlateSecondary
            )
        }
        Spacer(Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(CircleShape)
                .background(NavyDeepSurface)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(barProgress.coerceIn(0f, 1f))
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(barColor)
            )
        }
        if (assessment.warnings.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = assessment.warnings.first(),
                style = MaterialTheme.typography.bodyMedium,
                color = SlateSecondary
            )
        }
    }
}
