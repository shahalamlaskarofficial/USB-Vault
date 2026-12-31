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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.usbvault.app.core.crypto.PasswordAssessment
import com.usbvault.app.core.crypto.StrengthTier
import com.usbvault.app.ui.theme.AccentOnPrimary
import com.usbvault.app.ui.theme.AccentPrimary
import com.usbvault.app.ui.theme.CarbonElevated
import com.usbvault.app.ui.theme.CarbonSurface
import com.usbvault.app.ui.theme.HairlineBorder
import com.usbvault.app.ui.theme.InkMuted
import com.usbvault.app.ui.theme.InkPrimary
import com.usbvault.app.ui.theme.InkSecondary
import com.usbvault.app.ui.theme.ObsidianBg
import com.usbvault.app.ui.theme.StatusAmber
import com.usbvault.app.ui.theme.StatusGreen
import com.usbvault.app.ui.theme.StatusRed
import com.usbvault.app.ui.theme.SubtleDivider

@Composable
fun VaultBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        content()
    }
}

@Composable
fun UtilitySurface(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 16.dp,
    elevated: Boolean = false,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    Column(
        modifier = modifier
            .clip(shape)
            .background(if (elevated) CarbonElevated else CarbonSurface)
            .border(1.dp, HairlineBorder, shape)
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
            .padding(contentPadding),
        content = content
    )
}

@Composable
fun SectionLabel(
    text: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = InkMuted,
        modifier = modifier.padding(start = 4.dp, bottom = 6.dp)
    )
}

@Composable
fun HairlineDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(modifier = modifier, thickness = 1.dp, color = SubtleDivider)
}

@Composable
fun StatusDot(
    color: Color,
    size: Dp = 7.dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(color)
    )
}

@Composable
fun PrimaryActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(48.dp),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = AccentPrimary,
            contentColor = AccentOnPrimary,
            disabledContainerColor = CarbonElevated,
            disabledContentColor = InkMuted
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
fun SecondaryActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(48.dp),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, HairlineBorder),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = CarbonSurface,
            contentColor = InkPrimary,
            disabledContentColor = InkMuted
        )
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text = text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun utilityTextFieldColors(): TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = InkPrimary,
    unfocusedBorderColor = HairlineBorder,
    focusedTextColor = InkPrimary,
    unfocusedTextColor = InkPrimary,
    focusedLabelColor = InkPrimary,
    unfocusedLabelColor = InkSecondary,
    cursorColor = InkPrimary,
    focusedContainerColor = CarbonElevated,
    unfocusedContainerColor = CarbonElevated
)

@Composable
fun PasswordStrengthMeter(
    assessment: PasswordAssessment,
    modifier: Modifier = Modifier
) {
    val targetColor = when (assessment.tier) {
        StrengthTier.EMPTY -> InkMuted
        StrengthTier.CRITICAL -> StatusRed
        StrengthTier.WEAK -> StatusAmber
        StrengthTier.MODERATE -> StatusAmber
        StrengthTier.STRONG -> StatusGreen
        StrengthTier.FORTRESS -> StatusGreen
    }
    val barColor by animateColorAsState(targetColor, tween(200), label = "strengthColor")
    val barProgress by animateFloatAsState(assessment.tier.score, tween(250), label = "strengthFill")

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = assessment.tier.label,
                style = MaterialTheme.typography.labelMedium,
                color = barColor
            )
            if (assessment.length > 0) {
                Text(
                    text = "${assessment.length} chars",
                    style = MaterialTheme.typography.labelMedium,
                    color = InkMuted
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .clip(CircleShape)
                .background(CarbonElevated)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(barProgress.coerceIn(0f, 1f))
                    .height(3.dp)
                    .clip(CircleShape)
                    .background(barColor)
            )
        }
    }
}
