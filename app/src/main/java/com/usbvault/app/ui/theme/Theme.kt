package com.usbvault.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val UsbVaultColorScheme = darkColorScheme(
    primary = AccentPrimary,
    onPrimary = AccentOnPrimary,
    primaryContainer = CarbonElevated,
    onPrimaryContainer = InkPrimary,
    secondary = SteelAccent,
    onSecondary = ObsidianBg,
    secondaryContainer = CarbonSurface,
    onSecondaryContainer = InkPrimary,
    background = ObsidianBg,
    onBackground = InkPrimary,
    surface = CarbonSurface,
    onSurface = InkPrimary,
    surfaceVariant = CarbonElevated,
    onSurfaceVariant = InkSecondary,
    outline = HairlineBorder,
    outlineVariant = SubtleDivider,
    error = StatusRed,
    onError = InkPrimary
)

@Composable
fun UsbVaultTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = UsbVaultColorScheme,
        typography = UsbVaultTypography,
        content = content
    )
}
