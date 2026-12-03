package com.dima.nettools.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

/**
 * Dark-first palette inspired by terminal / sysadmin aesthetics — deep slate background,
 * bright sky-blue primary, with a teal secondary for "good" signals and amber tertiary for warnings.
 */
private val DarkColors = darkColorScheme(
    primary = Color(0xFF38BDF8),
    onPrimary = Color(0xFF00344D),
    primaryContainer = Color(0xFF004C6F),
    onPrimaryContainer = Color(0xFFD0F0FF),

    secondary = Color(0xFF5EEAD4),
    onSecondary = Color(0xFF003730),
    secondaryContainer = Color(0xFF1E4A44),
    onSecondaryContainer = Color(0xFFB2F5EA),

    tertiary = Color(0xFFFBBF24),
    onTertiary = Color(0xFF3B2A00),
    tertiaryContainer = Color(0xFF5A4200),
    onTertiaryContainer = Color(0xFFFFE7B3),

    error = Color(0xFFF87171),
    onError = Color(0xFF4B0000),
    errorContainer = Color(0xFF6B1010),
    onErrorContainer = Color(0xFFFFD6D6),

    background = Color(0xFF0B1220),
    onBackground = Color(0xFFE2E8F0),
    surface = Color(0xFF101A2E),
    onSurface = Color(0xFFE2E8F0),
    surfaceVariant = Color(0xFF1C2942),
    onSurfaceVariant = Color(0xFFB6C2D9),
    surfaceTint = Color(0xFF38BDF8),

    outline = Color(0xFF3B4A68),
    outlineVariant = Color(0xFF26344F),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF0369A1),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFCFEBFA),
    onPrimaryContainer = Color(0xFF001F30),

    secondary = Color(0xFF0F766E),
    onSecondary = Color(0xFFFFFFFF),

    tertiary = Color(0xFF92400E),
    onTertiary = Color(0xFFFFFFFF),

    error = Color(0xFFB91C1C),

    background = Color(0xFFF8FAFC),
    onBackground = Color(0xFF0F172A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFE2E8F0),
    onSurfaceVariant = Color(0xFF475569),
)

@Composable
fun NetToolsTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val ctx = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        }
        darkTheme -> DarkColors
        else -> LightColors
    }
    MaterialTheme(colorScheme = colorScheme, content = content)
}
