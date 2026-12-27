package com.offoron.app.ui

import android.app.Activity
import android.content.Context
import android.content.res.Configuration
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Minimal monochrome base + a single amber accent; follows system light/dark.

private val LightScheme = lightColorScheme(
    primary = Color(0xFF4D6B00),
    onPrimary = Color(0xFFFFFFFF),
    secondary = Color(0xFF6F5B40),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFF6E3C8),
    onSecondaryContainer = Color(0xFF271904),
    background = Color(0xFFF2F2F7),
    onBackground = Color(0xFF17191C),
    surface = Color(0xFFF2F2F7),
    onSurface = Color(0xFF17191C),
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFF1F3F4),
    onSurfaceVariant = Color(0xFF5F6670),
    outlineVariant = Color(0xFFDEE1E6),
    error = Color(0xFFB91C1C),
)

private val DarkScheme = darkColorScheme(
    primary = Color(0xFFC9F73A),
    onPrimary = Color(0xFF101204),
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

/** 0 = follow the phone, 1 = light, 2 = dark. */
object ThemeChoice {
    var mode by mutableIntStateOf(0)
        private set
    private var loaded = false

    fun load(context: Context) {
        if (loaded) return
        mode = context.getSharedPreferences("settings", Context.MODE_PRIVATE).getInt("theme_mode", 0)
        loaded = true
    }

    fun set(context: Context, value: Int) {
        mode = value
        context.getSharedPreferences("settings", Context.MODE_PRIVATE).edit().putInt("theme_mode", value).apply()
    }
}

@Composable
fun OffOrOnTheme(content: @Composable () -> Unit) {
    ThemeChoice.load(LocalContext.current)
    val system = LocalConfiguration.current
    // Overriding uiMode makes every isSystemInDarkTheme() call below follow the user's choice.
    val config = Configuration(system)
    if (ThemeChoice.mode != 0) {
        val night = if (ThemeChoice.mode == 2) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
        config.uiMode = (config.uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or night
    }
    CompositionLocalProvider(LocalConfiguration provides config) {
        val dark = isSystemInDarkTheme()
        val view = LocalView.current
        SideEffect {
            (view.context as? Activity)?.window?.let { window ->
                val bars = WindowCompat.getInsetsController(window, view)
                bars.isAppearanceLightStatusBars = !dark
                bars.isAppearanceLightNavigationBars = !dark
            }
        }
        MaterialTheme(colorScheme = if (dark) DarkScheme else LightScheme, typography = AppType, content = content)
    }
}

/** Heavy headings everywhere, so every screen matches the home card. */
private val AppType = Typography().run {
    copy(
        headlineLarge = headlineLarge.copy(fontWeight = FontWeight.Black),
        headlineMedium = headlineMedium.copy(fontWeight = FontWeight.Black),
        titleLarge = titleLarge.copy(fontWeight = FontWeight.ExtraBold),
        titleMedium = titleMedium.copy(fontWeight = FontWeight.Bold),
    )
}

@Composable
fun cardColor(): Color =
    if (isSystemInDarkTheme()) Color(0xFF1C1C1E) else Color(0xFFFFFFFF)

@Composable
fun offRed(): Color =
    if (isSystemInDarkTheme()) Color(0xFFFF5C35) else Color(0xFFB91C1C)

@Composable
fun onGreen(): Color =
    if (isSystemInDarkTheme()) Color(0xFFC9F73A) else Color(0xFF15803D)

@Composable
fun warnAmber(): Color =
    if (isSystemInDarkTheme()) Color(0xFFF0B24C) else Color(0xFFB45309)

@Composable
fun unknownGray(): Color =
    if (isSystemInDarkTheme()) Color(0xFF4B525A) else Color(0xFFB9BFC6)
