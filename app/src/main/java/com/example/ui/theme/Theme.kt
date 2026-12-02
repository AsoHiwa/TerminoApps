package com.example.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.view.WindowCompat
import com.example.domain.model.AppFont
import com.example.domain.model.CourseStatus
import com.example.domain.model.GpaLevel
import com.example.domain.model.ThemeMode

data class TerminoExtendedPalette(
    val heroGradientColors: List<Color>,
    val heroAmbientGlow: Color,
    val heroCardOverlay: Color,
    val heroCardBorder: Color,
    val heroSubtitleColor: Color,
    val splashGradientColors: List<Color>,
    val keypadSurface: Color,
    val keypadBorder: Color
)

private val DarkTerminoPalette = TerminoExtendedPalette(
    heroGradientColors = listOf(Color(0xFF1B1F27), Color(0xFF141820), Color(0xFF101319)),
    heroAmbientGlow = RichGoldDark,
    heroCardOverlay = Color(0xFF1E232B),
    heroCardBorder = Color(0xFF3A3220),
    heroSubtitleColor = Color(0xFFA7B0BE),
    splashGradientColors = listOf(Color(0xFF0A0D12), Color(0xFF131922), Color(0xFF0B0D10)),
    keypadSurface = Color(0xFF181C24),
    keypadBorder = Color(0xFF2D3542)
)

private val LightTerminoPalette = TerminoExtendedPalette(
    heroGradientColors = listOf(Color(0xFF0B4654), Color(0xFF0E5A6A), Color(0xFF136D7E)),
    heroAmbientGlow = Color(0xFF5EEAD4),
    heroCardOverlay = Color(0xFF0A404D),
    heroCardBorder = Color(0xFF2A8A9D),
    heroSubtitleColor = Color(0xFFCCE7ED),
    splashGradientColors = listOf(Color(0xFF093945), Color(0xFF0E5A6A), Color(0xFF147284)),
    keypadSurface = Color(0xFFFFFFFF),
    keypadBorder = Color(0xFFCBD8DC)
)

private val OceanTerminoPalette = TerminoExtendedPalette(
    heroGradientColors = listOf(Color(0xFF0B2340), Color(0xFF0E2C52), Color(0xFF081A33)),
    heroAmbientGlow = OceanCyanPrimary,
    heroCardOverlay = Color(0xFF102847),
    heroCardBorder = Color(0xFF265382),
    heroSubtitleColor = Color(0xFF9EC5E8),
    splashGradientColors = listOf(Color(0xFF050F1E), Color(0xFF0B2444), Color(0xFF07162C)),
    keypadSurface = Color(0xFF0E1F38),
    keypadBorder = Color(0xFF234572)
)

private val CreamyTerminoPalette = TerminoExtendedPalette(
    heroGradientColors = listOf(Color(0xFF6B3E2E), Color(0xFF84503C), Color(0xFF532C20)),
    heroAmbientGlow = CreamyCrimsonPrimary,
    heroCardOverlay = Color(0xFF7A4836),
    heroCardBorder = Color(0xFFC99D80),
    heroSubtitleColor = Color(0xFFF4E2D3),
    splashGradientColors = listOf(Color(0xFF532C20), Color(0xFF784634), Color(0xFF8B5E42)),
    keypadSurface = CreamySurface,
    keypadBorder = CreamyOutline
)

val LocalIsDarkTheme = staticCompositionLocalOf { true }
val LocalAppThemeMode = staticCompositionLocalOf { ThemeMode.DARK }
val LocalTerminoExtendedPalette = staticCompositionLocalOf { DarkTerminoPalette }

private val DarkColorScheme = darkColorScheme(
    primary = RichGoldDark,
    onPrimary = OnRichGoldDark,
    primaryContainer = GoldContainerDark,
    onPrimaryContainer = OnGoldContainerDark,
    secondary = WarmBronzeGoldDark,
    onSecondary = OnWarmBronzeGoldDark,
    secondaryContainer = BronzeContainerDark,
    onSecondaryContainer = OnBronzeContainerDark,
    tertiary = TerminoRoyalAccentDark,
    onTertiary = OnTerminoRoyalAccentDark,
    tertiaryContainer = TerminoRoyalContainerDark,
    onTertiaryContainer = OnTerminoRoyalContainerDark,
    background = ObsidianBackground,
    onBackground = TextPrimaryDark,
    surface = CharcoalSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = CharcoalSurfaceElevated,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLowest = ObsidianBackground,
    surfaceContainerLow = Color(0xFF101318),
    surfaceContainer = CharcoalSurface,
    surfaceContainerHigh = Color(0xFF191D24),
    surfaceContainerHighest = CharcoalSurfaceElevated,
    outline = CharcoalOutline,
    outlineVariant = CharcoalOutlineVariant,
    error = SoftDeleteRedDark,
    onError = OnSoftDeleteRedDark,
    errorContainer = ErrorContainerDark,
    onErrorContainer = OnErrorContainerDark
)

private val OceanColorScheme = darkColorScheme(
    primary = OceanCyanPrimary,
    onPrimary = OnOceanCyanPrimary,
    primaryContainer = OceanCyanContainer,
    onPrimaryContainer = OnOceanCyanContainer,
    secondary = OceanTealSecondary,
    onSecondary = OnOceanTealSecondary,
    secondaryContainer = OceanTealContainer,
    onSecondaryContainer = OnOceanTealContainer,
    tertiary = OceanIndigoTertiary,
    onTertiary = OnOceanIndigoTertiary,
    tertiaryContainer = OceanIndigoContainer,
    onTertiaryContainer = OnOceanIndigoContainer,
    background = OceanBackground,
    onBackground = OceanTextPrimary,
    surface = OceanSurface,
    onSurface = OceanTextPrimary,
    surfaceVariant = OceanSurfaceElevated,
    onSurfaceVariant = OceanTextSecondary,
    surfaceContainerLowest = OceanBackground,
    surfaceContainerLow = Color(0xFF091526),
    surfaceContainer = OceanSurface,
    surfaceContainerHigh = Color(0xFF10213A),
    surfaceContainerHighest = OceanSurfaceElevated,
    outline = OceanOutline,
    outlineVariant = OceanOutlineVariant,
    error = SoftDeleteRedDark,
    onError = OnSoftDeleteRedDark,
    errorContainer = ErrorContainerDark,
    onErrorContainer = OnErrorContainerDark
)

private val CreamyColorScheme = lightColorScheme(
    primary = CreamyCrimsonPrimary,
    onPrimary = OnCreamyCrimsonPrimary,
    primaryContainer = CreamyCrimsonContainer,
    onPrimaryContainer = OnCreamyCrimsonContainer,
    secondary = CreamyNescafeSecondary,
    onSecondary = OnCreamyNescafeSecondary,
    secondaryContainer = CreamyNescafeContainer,
    onSecondaryContainer = OnCreamyNescafeContainer,
    tertiary = CreamyCaramelTertiary,
    onTertiary = OnCreamyCaramelTertiary,
    tertiaryContainer = CreamyCaramelContainer,
    onTertiaryContainer = OnCreamyCaramelContainer,
    background = CreamyBackground,
    onBackground = CreamyTextPrimary,
    surface = CreamySurface,
    onSurface = CreamyTextPrimary,
    surfaceVariant = CreamySurfaceElevated,
    onSurfaceVariant = CreamyTextSecondary,
    surfaceContainerLowest = CreamySurface,
    surfaceContainerLow = CreamySurfaceLow,
    surfaceContainer = CreamySurface,
    surfaceContainerHigh = CreamySurfaceHigh,
    surfaceContainerHighest = CreamySurfaceElevated,
    outline = CreamyOutline,
    outlineVariant = CreamyOutlineVariant,
    error = CreamyErrorRed,
    onError = OnCreamyErrorRed,
    errorContainer = CreamyErrorContainer,
    onErrorContainer = OnCreamyErrorContainer
)

private val LightColorScheme = lightColorScheme(
    primary = DarkTealLight,
    onPrimary = OnDarkTealLight,
    primaryContainer = DarkTealContainerLight,
    onPrimaryContainer = OnDarkTealContainerLight,
    secondary = DeepTealSlateLight,
    onSecondary = OnDeepTealSlateLight,
    secondaryContainer = DeepTealContainerLight,
    onSecondaryContainer = OnDeepTealContainerLight,
    tertiary = TerminoRoyalAccentLight,
    onTertiary = OnTerminoRoyalAccentLight,
    tertiaryContainer = TerminoRoyalContainerLight,
    onTertiaryContainer = OnTerminoRoyalContainerLight,
    background = MistBackgroundLight,
    onBackground = TextPrimaryLight,
    surface = MistSurfaceLight,
    onSurface = TextPrimaryLight,
    surfaceVariant = MistSurfaceVariantLight,
    onSurfaceVariant = TextSecondaryLight,
    surfaceContainerLowest = MistSurfaceLight,
    surfaceContainerLow = Color(0xFFF7FAFB),
    surfaceContainer = MistSurfaceLight,
    surfaceContainerHigh = Color(0xFFEAF2F4),
    surfaceContainerHighest = MistSurfaceVariantLight,
    outline = MistOutlineLight,
    outlineVariant = MistOutlineVariantLight,
    error = SoftDeleteRedLight,
    onError = OnSoftDeleteRedLight,
    errorContainer = ErrorContainerLight,
    onErrorContainer = OnErrorContainerLight
)

@Composable
fun ChartTahsiliTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    selectedFont: AppFont = AppFont.VAZIRMATN,
    fontScale: Float = 1.0f,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val resolvedMode = when (themeMode) {
        ThemeMode.SYSTEM -> if (systemDark) ThemeMode.DARK else ThemeMode.LIGHT
        ThemeMode.LIGHT -> ThemeMode.LIGHT
        ThemeMode.DARK -> ThemeMode.DARK
        ThemeMode.OCEAN -> ThemeMode.OCEAN
        ThemeMode.CREAMY -> ThemeMode.CREAMY
    }
    val darkTheme = resolvedMode == ThemeMode.DARK || resolvedMode == ThemeMode.OCEAN

    val extendedPalette = when (resolvedMode) {
        ThemeMode.LIGHT -> LightTerminoPalette
        ThemeMode.OCEAN -> OceanTerminoPalette
        ThemeMode.CREAMY -> CreamyTerminoPalette
        else -> DarkTerminoPalette
    }

    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        resolvedMode == ThemeMode.OCEAN -> OceanColorScheme
        resolvedMode == ThemeMode.CREAMY -> CreamyColorScheme
        resolvedMode == ThemeMode.DARK -> DarkColorScheme
        else -> LightColorScheme
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                @Suppress("DEPRECATION")
                window.statusBarColor = colorScheme.background.toArgb()
                @Suppress("DEPRECATION")
                window.navigationBarColor = colorScheme.surface.toArgb()
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    val typography = buildAppTypography(selectedFont, fontScale)

    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Rtl,
        LocalIsDarkTheme provides darkTheme,
        LocalAppThemeMode provides resolvedMode,
        LocalTerminoExtendedPalette provides extendedPalette
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography
        ) {
            CompositionLocalProvider(
                LocalTextStyle provides typography.bodyLarge,
                content = content
            )
        }
    }
}

fun statusForegroundColor(status: CourseStatus, isDark: Boolean = true): Color = when (status) {
    CourseStatus.PASSED -> StatusPassedColor
    CourseStatus.IN_PROGRESS -> if (isDark) StatusInProgressColor else StatusInProgressLight
    CourseStatus.FAILED -> if (isDark) StatusFailedColor else StatusFailedLight
    CourseStatus.NOT_TAKEN -> StatusNotTakenColor
}

fun statusContainerColor(status: CourseStatus, isDark: Boolean): Color = when (status) {
    CourseStatus.PASSED -> if (isDark) StatusPassedBgDark else StatusPassedBgLight
    CourseStatus.IN_PROGRESS -> if (isDark) StatusInProgressBgDark else StatusInProgressBgLight
    CourseStatus.FAILED -> if (isDark) StatusFailedBgDark else StatusFailedBgLight
    CourseStatus.NOT_TAKEN -> if (isDark) StatusNotTakenBgDark else StatusNotTakenBgLight
}

fun gpaTierColor(gpa: Double?): Color {
    if (gpa == null) return StatusNotTakenColor
    return when {
        gpa >= 17.0 -> GpaExcellentColor
        gpa >= 15.0 -> GpaGoodColor
        gpa >= 12.0 -> GpaWeakColor
        else -> GpaDangerColor
    }
}

fun gpaLevelColor(level: GpaLevel): Color = when (level) {
    GpaLevel.A -> GpaExcellentColor
    GpaLevel.B -> GpaGoodColor
    GpaLevel.C -> GpaWeakColor
    GpaLevel.D -> GpaDangerColor
    GpaLevel.NONE -> StatusNotTakenColor
}
