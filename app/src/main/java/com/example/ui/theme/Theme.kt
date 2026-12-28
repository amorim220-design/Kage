package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val KageDarkColorScheme = darkColorScheme(
    primary = KageElectricCyan,
    onPrimary = KageGraphiteDeep,
    primaryContainer = KageIndigo,
    onPrimaryContainer = KageAshText,
    secondary = KageCopper,
    onSecondary = KageGraphiteDeep,
    secondaryContainer = KageGraphiteSurface,
    onSecondaryContainer = KageAmber,
    tertiary = KageVoidViolet,
    onTertiary = KageAshText,
    background = KageGraphiteDeep,
    onBackground = KageAshText,
    surface = KageGraphite,
    onSurface = KageAshText,
    surfaceVariant = KageGraphiteSurface,
    onSurfaceVariant = KageMutedText,
    outline = KageCopper,
    error = KageDangerRed,
    onError = KageAshText
)

@Composable
fun KageTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = KageDarkColorScheme,
        typography = KageTypography,
        content = content
    )
}
