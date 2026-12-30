package com.usbvault.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val UsbVaultColorScheme = darkColorScheme(
    primary = ElectricBlue,
    onPrimary = CrispWhite,
    primaryContainer = NavyCardSurface,
    onPrimaryContainer = ElectricBlueBright,
    secondary = ElectricCyan,
    onSecondary = NavyObsidian,
    secondaryContainer = NavyDeepSurface,
    onSecondaryContainer = CrispWhite,
    background = NavyObsidian,
    onBackground = CrispWhite,
    surface = NavyDeepSurface,
    onSurface = CrispWhite,
    surfaceVariant = NavyCardSurface,
    onSurfaceVariant = SlateSecondary,
    outline = NavyGlassBorder,
    outlineVariant = NavyDivider,
    error = CrimsonDanger,
    onError = CrispWhite
)

@Composable
fun UsbVaultTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = UsbVaultColorScheme,
        typography = UsbVaultTypography,
        content = content
    )
}
