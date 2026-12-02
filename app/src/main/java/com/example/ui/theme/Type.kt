package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.model.AppFont

fun fontFamilyFor(appFont: AppFont): FontFamily = when (appFont) {
    AppFont.VAZIRMATN -> FontFamily(
        Font(R.font.vazirmatn_regular, FontWeight.Normal),
        Font(R.font.vazirmatn_medium, FontWeight.Medium),
        Font(R.font.vazirmatn_semibold, FontWeight.SemiBold),
        Font(R.font.vazirmatn_bold, FontWeight.Bold)
    )
    AppFont.IRAN_SANS -> FontFamily(
        Font(R.font.iranans, FontWeight.Normal),
        Font(R.font.iranans, FontWeight.Medium),
        Font(R.font.iranans, FontWeight.SemiBold),
        Font(R.font.iranans, FontWeight.Bold)
    )
    AppFont.AVINY -> FontFamily(
        Font(R.font.aviny, FontWeight.Normal),
        Font(R.font.aviny, FontWeight.Medium),
        Font(R.font.aviny, FontWeight.SemiBold),
        Font(R.font.aviny, FontWeight.Bold)
    )
    AppFont.KOODK -> FontFamily(
        Font(R.font.koodk, FontWeight.Normal),
        Font(R.font.koodk, FontWeight.Medium),
        Font(R.font.koodk, FontWeight.SemiBold),
        Font(R.font.koodk, FontWeight.Bold)
    )
    AppFont.MANELI -> FontFamily(
        Font(R.font.maneli, FontWeight.Normal),
        Font(R.font.maneli, FontWeight.Medium),
        Font(R.font.maneli, FontWeight.SemiBold),
        Font(R.font.maneli, FontWeight.Bold)
    )
}

fun buildAppTypography(
    appFont: AppFont = AppFont.VAZIRMATN,
    scale: Float = 1.0f
): Typography {
    val family = fontFamilyFor(appFont)
    fun s(base: Int) = (base * scale).sp
    return Typography(
        displayLarge = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Bold,
            fontSize = s(44),
            lineHeight = s(52)
        ),
        displayMedium = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Bold,
            fontSize = s(36),
            lineHeight = s(44)
        ),
        displaySmall = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Bold,
            fontSize = s(30),
            lineHeight = s(38)
        ),
        headlineLarge = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Bold,
            fontSize = s(28),
            lineHeight = s(36)
        ),
        headlineMedium = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Bold,
            fontSize = s(23),
            lineHeight = s(31)
        ),
        headlineSmall = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Bold,
            fontSize = s(20),
            lineHeight = s(28)
        ),
        titleLarge = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Bold,
            fontSize = s(18),
            lineHeight = s(26)
        ),
        titleMedium = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.SemiBold,
            fontSize = s(16),
            lineHeight = s(24)
        ),
        titleSmall = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Medium,
            fontSize = s(14),
            lineHeight = s(20)
        ),
        bodyLarge = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Normal,
            fontSize = s(15),
            lineHeight = s(22)
        ),
        bodyMedium = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Normal,
            fontSize = s(13),
            lineHeight = s(20)
        ),
        bodySmall = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Normal,
            fontSize = s(12),
            lineHeight = s(18)
        ),
        labelLarge = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.SemiBold,
            fontSize = s(13),
            lineHeight = s(18)
        ),
        labelMedium = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Medium,
            fontSize = s(12),
            lineHeight = s(16)
        ),
        labelSmall = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Medium,
            fontSize = s(11),
            lineHeight = s(14)
        )
    )
}
