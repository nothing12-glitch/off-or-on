package com.offoron.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Minimal monochrome base + a single amber accent; follows system light/dark.

private val LightScheme = lightColorScheme(
    primary = Color(0xFF8A5300),
    onPrimary = Color(0xFFFFFFFF),
    secondary = Color(0xFF6F5B40),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFF6E3C8),
    onSecondaryContainer = Color(0xFF271904),
    background = Color(0xFFF7F8F9),
    onBackground = Color(0xFF17191C),
    surface = Color(0xFFF7F8F9),
    onSurface = Color(0xFF17191C),
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFF1F3F4),
    onSurfaceVariant = Color(0xFF5F6670),
    outlineVariant = Color(0xFFDEE1E6),
    error = Color(0xFFB91C1C),
)

private val DarkScheme = darkColorScheme(
    primary = Color(0xFFF0B24C),
    onPrimary = Color(0xFF2A1A00),
    secondary = Color(0xFFD6C3A8),
    onSecondary = Color(0xFF3A2E1A),
    secondaryContainer = Color(0xFF3A2E1D),
    onSecondaryContainer = Color(0xFFF0E0C0),
    background = Color(0xFF000000),
    onBackground = Color(0xFFE3E6E8),
    surface = Color(0xFF000000),
    onSurface = Color(0xFFE3E6E8),
    surfaceContainerLow = Color(0xFF1C1C1E),
    surfaceContainer = Color(0xFF1C1C1E),
    surfaceContainerHigh = Color(0xFF2C2C2E),
    onSurfaceVariant = Color(0xFFA3A9B0),
    outlineVariant = Color(0xFF33383D),
    error = Color(0xFFF2B8B5),
)

@Composable
fun OffOrOnTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkScheme else LightScheme,
        content = content,
    )
}

@Composable
fun cardColor(): Color =
    if (isSystemInDarkTheme()) Color(0xFF1C1C1E) else Color(0xFFFFFFFF)

@Composable
fun offRed(): Color =
    if (isSystemInDarkTheme()) Color(0xFFF87171) else Color(0xFFB91C1C)

@Composable
fun onGreen(): Color =
    if (isSystemInDarkTheme()) Color(0xFF4ADE80) else Color(0xFF15803D)

@Composable
fun warnAmber(): Color =
    if (isSystemInDarkTheme()) Color(0xFFF0B24C) else Color(0xFFB45309)

@Composable
fun unknownGray(): Color =
    if (isSystemInDarkTheme()) Color(0xFF4B525A) else Color(0xFFB9BFC6)
