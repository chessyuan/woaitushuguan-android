package com.venue.companion.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import com.venue.companion.ui.design.accessibleColorScheme

@Composable
fun WoAiTuShuGuanTheme(
    themeManager: ThemeManager = ThemeManager.getInstance(LocalContext.current),
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val themeState by themeManager.themeState.collectAsState()
    val isSystemDark = isSystemInDarkTheme()

    val isDark = when (themeState.themeMode) {
        ThemeMode.SYSTEM -> isSystemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.AMOLED -> true
    }

    val seedColor = ThemeColorGenerator.parseColor(themeState.seedColorHex)

    val colorScheme: ColorScheme = when {
        themeState.themeMode == ThemeMode.AMOLED -> {
            ThemeColorGenerator.createAmoledColorScheme(seedColor)
        }
        themeState.useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        isDark -> {
            ThemeColorGenerator.createDarkColorScheme(seedColor)
        }
        else -> {
            ThemeColorGenerator.createLightColorScheme(seedColor)
        }
    }

    CompositionLocalProvider(
        LocalThemeState provides themeState,
        LocalThemeManager provides themeManager
    ) {
        MaterialTheme(
            colorScheme = accessibleColorScheme(colorScheme),
            typography = Typography,
            content = content
        )
    }
}

/**
 * Backward compatibility alias for VenueCompanionTheme
 */
@Composable
fun VenueCompanionTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) = WoAiTuShuGuanTheme(content = content)