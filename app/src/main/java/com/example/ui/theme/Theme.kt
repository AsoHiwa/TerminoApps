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

val LocalIsDarkTheme = staticCompositionLocalOf { true }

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
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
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
        LocalIsDarkTheme provides darkTheme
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
