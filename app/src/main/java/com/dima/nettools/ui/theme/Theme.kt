package com.dima.nettools.ui.theme

import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/*
 * Light-first palette. Every text color meets WCAG AA (≥ 4.5:1) on both background and surface:
 *   onSurface #1A2233 15.6:1 · onSurfaceVariant #4A5568 7.5:1 · primary #1D5FD1 5.8:1
 *   success #1E7A46 5.4:1 · warning #8A5A00 5.9:1 · error #C0262D 5.9:1
 */
private val LightColors = lightColorScheme(
    primary = Color(0xFF1D5FD1),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDCE7FB),
    onPrimaryContainer = Color(0xFF0B2A66),

    secondary = Color(0xFF4A5568),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE6EBF2),
    onSecondaryContainer = Color(0xFF1A2233),

    tertiary = Color(0xFF8A5A00),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFCEFD6),
    onTertiaryContainer = Color(0xFF3D2800),

    error = Color(0xFFC0262D),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFCE4E4),
    onErrorContainer = Color(0xFF5C0D10),

    background = Color(0xFFF7F9FC),
    onBackground = Color(0xFF1A2233),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1A2233),
    surfaceVariant = Color(0xFFEEF2F7),
    onSurfaceVariant = Color(0xFF4A5568),
    surfaceTint = Color(0xFF1D5FD1),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFBFCFE),
    surfaceContainer = Color(0xFFF1F4F9),
    surfaceContainerHigh = Color(0xFFEBEFF5),
    surfaceContainerHighest = Color(0xFFE4E9F0),
    outline = Color(0xFF8A94A6),
    outlineVariant = Color(0xFFE3E8EF),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF8AB4FF),
    onPrimary = Color(0xFF002E6E),
    primaryContainer = Color(0xFF15428F),
    onPrimaryContainer = Color(0xFFDCE7FB),

    secondary = Color(0xFFB8C2D3),
    onSecondary = Color(0xFF232C3B),
    secondaryContainer = Color(0xFF323B4B),
    onSecondaryContainer = Color(0xFFDDE3EE),

    tertiary = Color(0xFFF2C46B),
    onTertiary = Color(0xFF412D00),
    tertiaryContainer = Color(0xFF5C4300),
    onTertiaryContainer = Color(0xFFFCEFD6),

    error = Color(0xFFFF9B95),
    onError = Color(0xFF5C0D10),
    errorContainer = Color(0xFF7A1A1E),
    onErrorContainer = Color(0xFFFCE4E4),

    background = Color(0xFF12161D),
    onBackground = Color(0xFFE3E7EE),
    surface = Color(0xFF181D25),
    onSurface = Color(0xFFE3E7EE),
    surfaceVariant = Color(0xFF232A35),
    onSurfaceVariant = Color(0xFFB4BCCA),
    surfaceTint = Color(0xFF8AB4FF),
    surfaceContainerLowest = Color(0xFF0E1218),
    surfaceContainerLow = Color(0xFF161B22),
    surfaceContainer = Color(0xFF1C222B),
    surfaceContainerHigh = Color(0xFF232A35),
    surfaceContainerHighest = Color(0xFF2B3340),
    outline = Color(0xFF6B7587),
    outlineVariant = Color(0xFF2E3644),
)

/** Semantic result colors that Material's scheme has no slot for. */
@Immutable
data class StatusColors(
    val success: Color,
    val warning: Color,
    val error: Color,
    val successContainer: Color,
    val warningContainer: Color,
    val errorContainer: Color,
)

private val LightStatus = StatusColors(
    success = Color(0xFF1E7A46), warning = Color(0xFF8A5A00), error = Color(0xFFC0262D),
    successContainer = Color(0xFFE1F3E8), warningContainer = Color(0xFFFCEFD6), errorContainer = Color(0xFFFCE4E4),
)

private val DarkStatus = StatusColors(
    success = Color(0xFF7BD6A0), warning = Color(0xFFF2C46B), error = Color(0xFFFF9B95),
    successContainer = Color(0xFF173B27), warningContainer = Color(0xFF3D2E0A), errorContainer = Color(0xFF4A1416),
)

val LocalStatusColors = staticCompositionLocalOf { LightStatus }

/** Shortcut: `MaterialTheme.status.success`. */
val MaterialTheme.status: StatusColors
    @Composable get() = LocalStatusColors.current

/**
 * Monospace style for tool output: larger than terminal defaults, generous line height, and a
 * hanging indent so a wrapped line is visibly a continuation of the one above.
 */
val OutputTextStyle = TextStyle(
    fontFamily = FontFamily.Monospace,
    fontSize = 14.sp,
    lineHeight = 20.sp,
    textIndent = TextIndent(firstLine = 0.sp, restLine = 16.sp),
)

private val base = Typography()
private val AppTypography = Typography(
    headlineSmall = base.headlineSmall.copy(fontSize = 24.sp, lineHeight = 32.sp, fontWeight = FontWeight.SemiBold),
    titleLarge = base.titleLarge.copy(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = base.titleMedium.copy(fontSize = 17.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold),
    titleSmall = base.titleSmall.copy(fontSize = 15.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = base.bodyLarge.copy(fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = base.bodyMedium.copy(fontSize = 15.sp, lineHeight = 22.sp),
    bodySmall = base.bodySmall.copy(fontSize = 13.sp, lineHeight = 19.sp),
    labelLarge = base.labelLarge.copy(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = base.labelMedium.copy(fontSize = 13.sp, lineHeight = 18.sp),
    labelSmall = base.labelSmall.copy(fontSize = 12.sp, lineHeight = 16.sp),
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
)

@Composable
fun NetToolsTheme(
    darkTheme: Boolean,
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
    CompositionLocalProvider(LocalStatusColors provides if (darkTheme) DarkStatus else LightStatus) {
        MaterialTheme(colorScheme = colorScheme, typography = AppTypography, shapes = AppShapes, content = content)
    }
}
