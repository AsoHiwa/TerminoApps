package com.example.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.glance.GlanceModifier
import androidx.glance.layout.Alignment
import androidx.glance.layout.RowScope
import androidx.glance.layout.Spacer
import androidx.glance.layout.width
import androidx.glance.text.TextAlign
import com.example.domain.calendar.DigitFormatter

enum class WidgetFontSizeLevel(
    val code: Int,
    val labelFa: String,
    val scale: Float
) {
    SMALL(0, "کوچک", 0.88f),
    MEDIUM(1, "متوسط", 1.00f),
    LARGE(2, "بزرگ", 1.15f),
    EXTRA_LARGE(3, "خیلی بزرگ", 1.30f);

    companion object {
        fun fromCode(code: Int?): WidgetFontSizeLevel =
            entries.firstOrNull { it.code == code } ?: MEDIUM
    }
}

data class WidgetAppearancePrefs(
    val fontSizeLevel: WidgetFontSizeLevel = WidgetFontSizeLevel.MEDIUM,
    val bgOpacityPercent: Int = DEFAULT_OPACITY_PERCENT
) {
    val fontScale: Float get() = fontSizeLevel.scale

    companion object {
        const val MIN_OPACITY_PERCENT = 35
        const val MAX_OPACITY_PERCENT = 100
        const val DEFAULT_OPACITY_PERCENT = 88

        val KEY_FONT_SIZE_LEVEL = intPreferencesKey("widget_font_size_level")
        val KEY_BG_OPACITY_PERCENT = intPreferencesKey("widget_bg_opacity_percent")
        val KEY_CLASS_DISPLAY_COUNT = intPreferencesKey("class_display_count")
        const val DEFAULT_CLASS_DISPLAY_COUNT = 3

        fun fromPreferences(prefs: Preferences): WidgetAppearancePrefs {
            val level = WidgetFontSizeLevel.fromCode(prefs[KEY_FONT_SIZE_LEVEL])
            val opacity = (prefs[KEY_BG_OPACITY_PERCENT] ?: DEFAULT_OPACITY_PERCENT)
                .coerceIn(MIN_OPACITY_PERCENT, MAX_OPACITY_PERCENT)
            return WidgetAppearancePrefs(
                fontSizeLevel = level,
                bgOpacityPercent = opacity
            )
        }
    }
}

object WidgetVisualRenderer {

    fun isHostRtl(context: Context): Boolean =
        context.resources.configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL

    fun renderExamGlassBackground(
        opacityPercent: Int,
        widthPx: Int = 520,
        heightPx: Int = 280
    ): Bitmap {
        val alphaFactor = (opacityPercent.coerceIn(35, 100) / 100f)
        return renderGlassContainerBitmap(
            widthPx = widthPx,
            heightPx = heightPx,
            cornerRadiusPx = 42f,
            gradientColors = intArrayOf(
                applyAlpha(0xFFE85D1A.toInt(), alphaFactor),
                applyAlpha(0xFFA2246F.toInt(), alphaFactor),
                applyAlpha(0xFF1F0B3F.toInt(), alphaFactor)
            ),
            borderColor = applyAlpha(0xFFFB923C.toInt(), (0.58f + 0.30f * alphaFactor).coerceAtMost(0.92f)),
            topGlowColor = applyAlpha(0xFFFFFFFF.toInt(), 0.22f * alphaFactor + 0.06f)
        )
    }

    fun renderExamGlassTile(
        opacityPercent: Int,
        isPrimary: Boolean = true,
        widthPx: Int = 460,
        heightPx: Int = 140
    ): Bitmap {
        val alphaFactor = (opacityPercent.coerceIn(35, 100) / 100f)
        val fillAlpha = if (isPrimary) 0.16f + 0.12f * alphaFactor else 0.10f + 0.08f * alphaFactor
        val borderAlpha = if (isPrimary) 0.38f else 0.24f
        return renderGlassContainerBitmap(
            widthPx = widthPx,
            heightPx = heightPx,
            cornerRadiusPx = 28f,
            gradientColors = intArrayOf(
                applyAlpha(0xFFFFFFFF.toInt(), fillAlpha + 0.05f),
                applyAlpha(0xFF2D1154.toInt(), fillAlpha + 0.18f)
            ),
            borderColor = applyAlpha(0xFFFFFFFF.toInt(), borderAlpha),
            topGlowColor = applyAlpha(0xFFFFFFFF.toInt(), 0.16f)
        )
    }

    fun renderClassGlassBackground(
        opacityPercent: Int,
        widthPx: Int = 520,
        heightPx: Int = 340
    ): Bitmap {
        val alphaFactor = (opacityPercent.coerceIn(35, 100) / 100f)
        return renderGlassContainerBitmap(
            widthPx = widthPx,
            heightPx = heightPx,
            cornerRadiusPx = 42f,
            gradientColors = intArrayOf(
                applyAlpha(0xFF0A396B.toInt(), alphaFactor),
                applyAlpha(0xFF0D5E82.toInt(), alphaFactor),
                applyAlpha(0xFF081734.toInt(), alphaFactor)
            ),
            borderColor = applyAlpha(0xFF38BDF8.toInt(), (0.55f + 0.30f * alphaFactor).coerceAtMost(0.90f)),
            topGlowColor = applyAlpha(0xFFBAE6FD.toInt(), 0.22f * alphaFactor + 0.06f)
        )
    }

    fun renderClassGlassTile(
        opacityPercent: Int,
        isOngoing: Boolean = false,
        widthPx: Int = 460,
        heightPx: Int = 120
    ): Bitmap {
        val alphaFactor = (opacityPercent.coerceIn(35, 100) / 100f)
        val colors = if (isOngoing) {
            intArrayOf(
                applyAlpha(0xFF16A34A.toInt(), 0.24f + 0.14f * alphaFactor),
                applyAlpha(0xFF0B3C32.toInt(), 0.32f + 0.18f * alphaFactor)
            )
        } else {
            intArrayOf(
                applyAlpha(0xFFFFFFFF.toInt(), 0.13f + 0.08f * alphaFactor),
                applyAlpha(0xFF0B2545.toInt(), 0.25f + 0.14f * alphaFactor)
            )
        }
        val border = if (isOngoing) {
            applyAlpha(0xFF4ADE80.toInt(), 0.72f)
        } else {
            applyAlpha(0xFF7DD3FC.toInt(), 0.32f)
        }
        return renderGlassContainerBitmap(
            widthPx = widthPx,
            heightPx = heightPx,
            cornerRadiusPx = 28f,
            gradientColors = colors,
            borderColor = border,
            topGlowColor = applyAlpha(0xFFFFFFFF.toInt(), if (isOngoing) 0.20f else 0.14f)
        )
    }

    private fun renderGlassContainerBitmap(
        widthPx: Int,
        heightPx: Int,
        cornerRadiusPx: Float,
        gradientColors: IntArray,
        borderColor: Int,
        topGlowColor: Int
    ): Bitmap {
        val bmp = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val strokePad = 2f
        val rect = RectF(strokePad, strokePad, widthPx - strokePad, heightPx - strokePad)

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, widthPx.toFloat(), heightPx.toFloat(),
                gradientColors,
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(rect, cornerRadiusPx, cornerRadiusPx, fillPaint)

        // Subtle frosted specular sheen across upper 42%
        val sheenRect = RectF(strokePad, strokePad, widthPx - strokePad, heightPx * 0.45f)
        val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, sheenRect.bottom,
                intArrayOf(topGlowColor, 0x00FFFFFF),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.save()
        val clipPath = android.graphics.Path().apply {
            addRoundRect(rect, cornerRadiusPx, cornerRadiusPx, android.graphics.Path.Direction.CW)
        }
        canvas.clipPath(clipPath)
        canvas.drawRect(sheenRect, sheenPaint)
        canvas.restore()

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.6f
            color = borderColor
        }
        canvas.drawRoundRect(rect, cornerRadiusPx, cornerRadiusPx, borderPaint)
        return bmp
    }

    fun buildCountdownRingBitmap(daysRemaining: Long, px: Int = 180): Bitmap {
        val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val strokeWidth = px * 0.105f
        val pad = strokeWidth / 2f + 4f
        val rect = RectF(pad, pad, px - pad, px - pad)

        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            this.strokeWidth = strokeWidth
            color = android.graphics.Color.argb(72, 255, 255, 255)
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawArc(rect, 0f, 360f, false, trackPaint)

        val progressFraction = when {
            daysRemaining <= 0L -> 1.0f
            daysRemaining == 1L -> 0.92f
            daysRemaining <= 3L -> 0.78f
            daysRemaining <= 7L -> 0.62f
            daysRemaining <= 14L -> 0.45f
            else -> (1f - (daysRemaining / 45f)).coerceIn(0.20f, 0.40f)
        }

        val sweepPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            this.strokeWidth = strokeWidth
            strokeCap = Paint.Cap.ROUND
            shader = SweepGradient(
                px / 2f,
                px / 2f,
                intArrayOf(
                    android.graphics.Color.parseColor("#FFFB923C"),
                    android.graphics.Color.parseColor("#FFF43F5E"),
                    android.graphics.Color.parseColor("#FFC084FC"),
                    android.graphics.Color.parseColor("#FFFDE047")
                ),
                null
            )
        }
        canvas.drawArc(rect, -90f, 360f * progressFraction, false, sweepPaint)
        return bmp
    }

    private fun applyAlpha(argb: Int, factor: Float): Int {
        val baseAlpha = (argb ushr 24) and 0xFF
        val outAlpha = (baseAlpha * factor).toInt().coerceIn(0, 255)
        return (outAlpha shl 24) or (argb and 0x00FFFFFF)
    }

    fun formatPercentLabel(opacityPercent: Int, usePersianDigits: Boolean = true): String =
        "${DigitFormatter.formatNumber(opacityPercent, usePersianDigits)}٪"
}

/**
 * Helper to place an icon & text line pinned physically to the RIGHT edge of a widget card
 * regardless of whether the host Android launcher runs in Persian (RTL) or English (LTR).
 */
fun physicalRightHorizontalAlignment(isSystemRtl: Boolean): Alignment.Horizontal =
    if (isSystemRtl) Alignment.Start else Alignment.End

fun physicalRightTextAlign(): TextAlign = TextAlign.Right

@Composable
fun RowScope.physicalRtlSpacerIfNeeded(isSystemRtl: Boolean) {
    if (!isSystemRtl) {
        Spacer(modifier = GlanceModifier.defaultWeight())
    }
}

@Composable
fun RowScope.physicalRtlTrailingSpacerIfNeeded(isSystemRtl: Boolean) {
    if (isSystemRtl) {
        Spacer(modifier = GlanceModifier.defaultWeight())
    }
}

fun rtlOrderedPairPadding(): androidx.compose.ui.unit.Dp = 4.dp

val ExamTextPrimary = Color.White
val ExamTextWarm = Color(0xFFFFEDD5)
val ExamTextGold = Color(0xFFFDE68A)
val ExamTextMuted = Color(0xFFE9D5FF)
