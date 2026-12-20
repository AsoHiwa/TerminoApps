package com.example.widget

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import android.text.TextUtils
import android.util.LruCache
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.core.content.res.ResourcesCompat
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.glance.GlanceModifier
import androidx.glance.layout.Alignment
import androidx.glance.layout.RowScope
import androidx.glance.layout.Spacer
import androidx.glance.text.TextAlign
import com.example.R
import com.example.domain.calendar.DigitFormatter
import com.example.domain.model.AppFont
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.roundToInt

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

        fun nearestForScale(scale: Float): WidgetFontSizeLevel =
            entries.minByOrNull { kotlin.math.abs(it.scale - scale) } ?: MEDIUM
    }
}

enum class WidgetThemeMode(
    val code: Int,
    val labelFa: String
) {
    SYSTEM(0, "سیستم"),
    DARK(1, "تاریک"),
    LIGHT(2, "روشن");

    fun resolveDarkTheme(context: Context): Boolean = when (this) {
        DARK -> true
        LIGHT -> false
        SYSTEM -> {
            val nightFlags = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
            nightFlags == Configuration.UI_MODE_NIGHT_YES
        }
    }

    companion object {
        fun fromCode(code: Int?): WidgetThemeMode =
            entries.firstOrNull { it.code == code } ?: SYSTEM
    }
}

data class WidgetAppearancePrefs(
    val fontSizeLevel: WidgetFontSizeLevel = WidgetFontSizeLevel.MEDIUM,
    val fontScale: Float = fontSizeLevel.scale,
    val bgOpacityPercent: Int = DEFAULT_OPACITY_PERCENT,
    val themeMode: WidgetThemeMode = WidgetThemeMode.SYSTEM
) {
    companion object {
        const val MIN_OPACITY_PERCENT = 25
        const val MAX_OPACITY_PERCENT = 100
        const val DEFAULT_OPACITY_PERCENT = 88
        const val MIN_FONT_SCALE = 0.80f
        const val MAX_FONT_SCALE = 1.35f

        val KEY_FONT_SIZE_LEVEL = intPreferencesKey("widget_font_size_level")
        val KEY_FONT_SCALE = floatPreferencesKey("widget_font_scale")
        val KEY_BG_OPACITY_PERCENT = intPreferencesKey("widget_bg_opacity_percent")
        val KEY_THEME_MODE = intPreferencesKey("widget_theme_mode")
        val KEY_STATE_REVISION = longPreferencesKey("widget_state_revision")

        // Exam widget keys
        val KEY_EXAM_DISPLAY_COUNT = intPreferencesKey("exam_display_count")
        val KEY_EXAM_PAGE_INDEX = intPreferencesKey("exam_page_index")
        val KEY_EXAM_SHOW_TIME = booleanPreferencesKey("exam_show_time")
        val KEY_EXAM_SHOW_LOCATION = booleanPreferencesKey("exam_show_location")
        val KEY_EXAM_SHOW_SEAT = booleanPreferencesKey("exam_show_seat")
        val KEY_EXAM_SHOW_REMINDER_BADGE = booleanPreferencesKey("exam_show_reminder_badge")

        // Class widget keys
        val KEY_CLASS_DISPLAY_COUNT = intPreferencesKey("class_display_count")
        val KEY_CLASS_DISPLAY_MODE = intPreferencesKey("class_display_mode")
        val KEY_CLASS_SHOW_INSTRUCTOR = booleanPreferencesKey("class_show_instructor")
        val KEY_CLASS_SHOW_LOCATION = booleanPreferencesKey("class_show_location")
        const val DEFAULT_CLASS_DISPLAY_COUNT = 3

        // Academic progress widget keys
        val KEY_PROGRESS_SHOW_TERM_GPA = booleanPreferencesKey("progress_show_term_gpa")
        val KEY_PROGRESS_SHOW_CUMULATIVE_GPA = booleanPreferencesKey("progress_show_cumulative_gpa")
        val KEY_PROGRESS_SHOW_PERCENT = booleanPreferencesKey("progress_show_percent")
        val KEY_PROGRESS_SHOW_CREDITS = booleanPreferencesKey("progress_show_credits")

        fun fromPreferences(prefs: Preferences): WidgetAppearancePrefs {
            val level = WidgetFontSizeLevel.fromCode(prefs[KEY_FONT_SIZE_LEVEL])
            val resolvedScale = (prefs[KEY_FONT_SCALE] ?: level.scale)
                .coerceIn(MIN_FONT_SCALE, MAX_FONT_SCALE)
            val resolvedLevel = if (prefs[KEY_FONT_SCALE] != null) {
                WidgetFontSizeLevel.nearestForScale(resolvedScale)
            } else {
                level
            }
            val opacity = (prefs[KEY_BG_OPACITY_PERCENT] ?: DEFAULT_OPACITY_PERCENT)
                .coerceIn(MIN_OPACITY_PERCENT, MAX_OPACITY_PERCENT)
            val theme = WidgetThemeMode.fromCode(prefs[KEY_THEME_MODE])
            return WidgetAppearancePrefs(
                fontSizeLevel = resolvedLevel,
                fontScale = resolvedScale,
                bgOpacityPercent = opacity,
                themeMode = theme
            )
        }
    }
}

enum class WidgetSizeClass {
    STRIP,
    COMPACT,
    STANDARD,
    EXPANDED
}

object WidgetResponsiveSizes {
    val SUPPORTED = setOf(
        DpSize(110.dp, 88.dp),
        DpSize(110.dp, 115.dp),
        DpSize(200.dp, 48.dp),
        DpSize(220.dp, 115.dp),
        DpSize(250.dp, 150.dp),
        DpSize(290.dp, 175.dp)
    )
}

fun resolveWidgetSizeClass(size: DpSize): WidgetSizeClass = when {
    size.width >= 195.dp && size.height < 90.dp -> WidgetSizeClass.STRIP
    size.width < 205.dp || size.height < 120.dp -> WidgetSizeClass.COMPACT
    size.width >= 275.dp && size.height >= 165.dp -> WidgetSizeClass.EXPANDED
    else -> WidgetSizeClass.STANDARD
}

fun stripTextWidthDp(width: Dp, reservedWidth: Dp): Int =
    (width - reservedWidth).coerceAtLeast(48.dp).value.toInt()

object WidgetVisualRenderer {

    // Bounded in-memory LRU bitmap cache (10 MB cap) to prevent re-rendering identical Glass/Ring/Font bitmaps.
    private val bitmapCache = object : LruCache<String, Bitmap>(10 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int =
            (value.allocationByteCount / 1024).coerceAtLeast(1)
    }

    private fun getOrBuild(key: String, builder: () -> Bitmap): Bitmap {
        val existing = bitmapCache.get(key)
        if (existing != null && !existing.isRecycled) {
            return existing
        }
        val created = builder()
        bitmapCache.put(key, created)
        return created
    }

    fun clearCache() {
        bitmapCache.evictAll()
    }

    fun isHostRtl(context: Context): Boolean =
        context.resources.configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL

    /**
     * 30-day countdown ring fraction:
     * - >= 30 days remaining -> 1.0 (full circle)
     * - 1..29 days remaining -> proportional to remaining/30
     * - <= 0 days remaining -> 0.0 (today/imminent)
     */
    fun calculateThirtyDayRingFraction(daysRemaining: Long): Float =
        if (daysRemaining >= 30L) 1.0f else (daysRemaining.coerceAtLeast(0L) / 30f)

    fun renderExamGlassBackground(
        opacityPercent: Int,
        widthPx: Int = 320,
        heightPx: Int = 150,
        isDark: Boolean = true
    ): Bitmap {
        val op = opacityPercent.coerceIn(WidgetAppearancePrefs.MIN_OPACITY_PERCENT, 100)
        val key = "exam_bg_v2|$isDark|$op|$widthPx|$heightPx"
        return getOrBuild(key) {
            val alphaFactor = op / 100f
            if (isDark) {
                renderAuroraGlassBackgroundBitmap(
                    widthPx = widthPx,
                    heightPx = heightPx,
                    cornerRadiusPx = 23f,
                    baseColors = intArrayOf(
                        applyAlpha(0xFF1A0736.toInt(), alphaFactor),
                        applyAlpha(0xFF4B1248.toInt(), alphaFactor),
                        applyAlpha(0xFF9C2955.toInt(), alphaFactor)
                    ),
                    primaryGlowCenter = Pair(0.18f, 0.85f),
                    primaryGlowColor = applyAlpha(0xFFFF7A18.toInt(), (0.68f * alphaFactor).coerceAtLeast(0.18f)),
                    secondaryGlowCenter = Pair(0.84f, 0.14f),
                    secondaryGlowColor = applyAlpha(0xFFEA580C.toInt(), (0.55f * alphaFactor).coerceAtLeast(0.15f)),
                    waveColors = Pair(
                        applyAlpha(0xFFFB923C.toInt(), 0.24f * alphaFactor + 0.04f),
                        applyAlpha(0xFFC026D3.toInt(), 0.22f * alphaFactor + 0.04f)
                    ),
                    borderGradient = intArrayOf(
                        applyAlpha(0xFFFDE047.toInt(), 0.78f),
                        applyAlpha(0xFFFB923C.toInt(), 0.65f),
                        applyAlpha(0xFFE879F9.toInt(), 0.75f),
                        applyAlpha(0xFF38BDF8.toInt(), 0.45f)
                    ),
                    sparkleColor = applyAlpha(0xFFFDE68A.toInt(), 0.55f)
                )
            } else {
                val lightAlpha = (0.76f + 0.24f * alphaFactor).coerceAtMost(1f)
                renderAuroraGlassBackgroundBitmap(
                    widthPx = widthPx,
                    heightPx = heightPx,
                    cornerRadiusPx = 23f,
                    baseColors = intArrayOf(
                        applyAlpha(0xFFFFF7ED.toInt(), lightAlpha),
                        applyAlpha(0xFFFDF2F8.toInt(), lightAlpha),
                        applyAlpha(0xFFF3E8FF.toInt(), lightAlpha)
                    ),
                    primaryGlowCenter = Pair(0.18f, 0.82f),
                    primaryGlowColor = applyAlpha(0xFFFDBA74.toInt(), 0.42f * lightAlpha),
                    secondaryGlowCenter = Pair(0.84f, 0.16f),
                    secondaryGlowColor = applyAlpha(0xFFF472B6.toInt(), 0.28f * lightAlpha),
                    waveColors = Pair(
                        applyAlpha(0xFFFB923C.toInt(), 0.16f),
                        applyAlpha(0xFFC084FC.toInt(), 0.15f)
                    ),
                    borderGradient = intArrayOf(
                        applyAlpha(0xFFEA580C.toInt(), 0.55f),
                        applyAlpha(0xFFDB2777.toInt(), 0.45f),
                        applyAlpha(0xFF9333EA.toInt(), 0.45f)
                    ),
                    sparkleColor = applyAlpha(0xFFEA580C.toInt(), 0.35f)
                )
            }
        }
    }

    fun renderExamGlassTile(
        opacityPercent: Int,
        isPrimary: Boolean = true,
        widthPx: Int = 460,
        heightPx: Int = 140,
        isDark: Boolean = true
    ): Bitmap {
        val op = opacityPercent.coerceIn(WidgetAppearancePrefs.MIN_OPACITY_PERCENT, 100)
        val key = "exam_tile_v2|$isDark|$isPrimary|$op|$widthPx|$heightPx"
        return getOrBuild(key) {
            val alphaFactor = op / 100f
            if (isDark) {
                val fillAlpha = if (isPrimary) 0.22f + 0.16f * alphaFactor else 0.14f + 0.12f * alphaFactor
                val borderAlpha = if (isPrimary) 0.46f else 0.28f
                renderGlassContainerBitmap(
                    widthPx = widthPx,
                    heightPx = heightPx,
                    cornerRadiusPx = 30f,
                    gradientColors = intArrayOf(
                        applyAlpha(0xFF3E1859.toInt(), fillAlpha + 0.18f),
                        applyAlpha(0xFF210B3D.toInt(), fillAlpha + 0.28f)
                    ),
                    borderColor = applyAlpha(if (isPrimary) 0xFFFB923C.toInt() else 0xFFFFFFFF.toInt(), borderAlpha),
                    topGlowColor = applyAlpha(0xFFFFFFFF.toInt(), 0.16f)
                )
            } else {
                val baseAlpha = if (isPrimary) 0.72f else 0.54f
                renderGlassContainerBitmap(
                    widthPx = widthPx,
                    heightPx = heightPx,
                    cornerRadiusPx = 30f,
                    gradientColors = intArrayOf(
                        applyAlpha(0xFFFFFFFF.toInt(), (baseAlpha + 0.18f * alphaFactor).coerceAtMost(0.95f)),
                        applyAlpha(0xFFFDF2F8.toInt(), (baseAlpha + 0.12f * alphaFactor).coerceAtMost(0.92f))
                    ),
                    borderColor = applyAlpha(0xFFC026D3.toInt(), if (isPrimary) 0.34f else 0.20f),
                    topGlowColor = applyAlpha(0xFFFFFFFF.toInt(), 0.48f)
                )
            }
        }
    }

    fun renderClassGlassBackground(
        opacityPercent: Int,
        widthPx: Int = 280,
        heightPx: Int = 190,
        isDark: Boolean = true
    ): Bitmap {
        val op = opacityPercent.coerceIn(WidgetAppearancePrefs.MIN_OPACITY_PERCENT, 100)
        val key = "class_bg_v2|$isDark|$op|$widthPx|$heightPx"
        return getOrBuild(key) {
            val alphaFactor = op / 100f
            if (isDark) {
                renderAuroraGlassBackgroundBitmap(
                    widthPx = widthPx,
                    heightPx = heightPx,
                    cornerRadiusPx = 23f,
                    baseColors = intArrayOf(
                        applyAlpha(0xFF04122E.toInt(), alphaFactor),
                        applyAlpha(0xFF082E61.toInt(), alphaFactor),
                        applyAlpha(0xFF0B4E7E.toInt(), alphaFactor)
                    ),
                    primaryGlowCenter = Pair(0.16f, 0.88f),
                    primaryGlowColor = applyAlpha(0xFF06B6D4.toInt(), (0.65f * alphaFactor).coerceAtLeast(0.18f)),
                    secondaryGlowCenter = Pair(0.86f, 0.16f),
                    secondaryGlowColor = applyAlpha(0xFF2563EB.toInt(), (0.50f * alphaFactor).coerceAtLeast(0.15f)),
                    waveColors = Pair(
                        applyAlpha(0xFF22D3EE.toInt(), 0.20f * alphaFactor + 0.04f),
                        applyAlpha(0xFF38BDF8.toInt(), 0.18f * alphaFactor + 0.04f)
                    ),
                    borderGradient = intArrayOf(
                        applyAlpha(0xFF22D3EE.toInt(), 0.80f),
                        applyAlpha(0xFF3B82F6.toInt(), 0.55f),
                        applyAlpha(0xFF38BDF8.toInt(), 0.78f)
                    ),
                    sparkleColor = applyAlpha(0xFFBAE6FD.toInt(), 0.55f)
                )
            } else {
                val lightAlpha = (0.76f + 0.24f * alphaFactor).coerceAtMost(1f)
                renderAuroraGlassBackgroundBitmap(
                    widthPx = widthPx,
                    heightPx = heightPx,
                    cornerRadiusPx = 23f,
                    baseColors = intArrayOf(
                        applyAlpha(0xFFF0F9FF.toInt(), lightAlpha),
                        applyAlpha(0xFFE0F2FE.toInt(), lightAlpha),
                        applyAlpha(0xFFDBEAFE.toInt(), lightAlpha)
                    ),
                    primaryGlowCenter = Pair(0.16f, 0.85f),
                    primaryGlowColor = applyAlpha(0xFF67E8F9.toInt(), 0.36f * lightAlpha),
                    secondaryGlowCenter = Pair(0.85f, 0.18f),
                    secondaryGlowColor = applyAlpha(0xFF93C5FD.toInt(), 0.32f * lightAlpha),
                    waveColors = Pair(
                        applyAlpha(0xFF06B6D4.toInt(), 0.14f),
                        applyAlpha(0xFF0284C7.toInt(), 0.12f)
                    ),
                    borderGradient = intArrayOf(
                        applyAlpha(0xFF0284C7.toInt(), 0.52f),
                        applyAlpha(0xFF0891B2.toInt(), 0.45f),
                        applyAlpha(0xFF2563EB.toInt(), 0.48f)
                    ),
                    sparkleColor = applyAlpha(0xFF0284C7.toInt(), 0.30f)
                )
            }
        }
    }

    fun renderClassGlassTile(
        opacityPercent: Int,
        isOngoing: Boolean = false,
        isFinishedToday: Boolean = false,
        widthPx: Int = 460,
        heightPx: Int = 120,
        isDark: Boolean = true
    ): Bitmap {
        val op = opacityPercent.coerceIn(WidgetAppearancePrefs.MIN_OPACITY_PERCENT, 100)
        val key = "class_tile_v2|$isDark|$isOngoing|$isFinishedToday|$op|$widthPx|$heightPx"
        return getOrBuild(key) {
            val alphaFactor = op / 100f
            if (isDark) {
                val colors = when {
                    isOngoing -> intArrayOf(
                        applyAlpha(0xFF0EA5E9.toInt(), 0.24f + 0.12f * alphaFactor),
                        applyAlpha(0xFF082F5E.toInt(), 0.42f + 0.18f * alphaFactor)
                    )
                    isFinishedToday -> intArrayOf(
                        applyAlpha(0xFF94A3B8.toInt(), 0.08f + 0.04f * alphaFactor),
                        applyAlpha(0xFF0F172A.toInt(), 0.22f + 0.10f * alphaFactor)
                    )
                    else -> intArrayOf(
                        applyAlpha(0xFFFFFFFF.toInt(), 0.12f + 0.08f * alphaFactor),
                        applyAlpha(0xFF08224A.toInt(), 0.30f + 0.14f * alphaFactor)
                    )
                }
                val border = when {
                    isOngoing -> applyAlpha(0xFF22D3EE.toInt(), 0.85f)
                    isFinishedToday -> applyAlpha(0xFF94A3B8.toInt(), 0.22f)
                    else -> applyAlpha(0xFF7DD3FC.toInt(), 0.34f)
                }
                renderGlassContainerBitmap(
                    widthPx = widthPx,
                    heightPx = heightPx,
                    cornerRadiusPx = 28f,
                    gradientColors = colors,
                    borderColor = border,
                    topGlowColor = applyAlpha(0xFFFFFFFF.toInt(), if (isOngoing) 0.22f else if (isFinishedToday) 0.06f else 0.14f)
                )
            } else {
                val colors = when {
                    isOngoing -> intArrayOf(
                        applyAlpha(0xFFE0F2FE.toInt(), (0.78f + 0.20f * alphaFactor).coerceAtMost(0.98f)),
                        applyAlpha(0xFFCCFBF1.toInt(), (0.74f + 0.20f * alphaFactor).coerceAtMost(0.96f))
                    )
                    isFinishedToday -> intArrayOf(
                        applyAlpha(0xFFF1F5F9.toInt(), 0.55f),
                        applyAlpha(0xFFE2E8F0.toInt(), 0.45f)
                    )
                    else -> intArrayOf(
                        applyAlpha(0xFFFFFFFF.toInt(), (0.72f + 0.22f * alphaFactor).coerceAtMost(0.95f)),
                        applyAlpha(0xFFE0F2FE.toInt(), (0.64f + 0.22f * alphaFactor).coerceAtMost(0.92f))
                    )
                }
                val border = when {
                    isOngoing -> applyAlpha(0xFF0891B2.toInt(), 0.68f)
                    isFinishedToday -> applyAlpha(0xFF94A3B8.toInt(), 0.28f)
                    else -> applyAlpha(0xFF0284C7.toInt(), 0.30f)
                }
                renderGlassContainerBitmap(
                    widthPx = widthPx,
                    heightPx = heightPx,
                    cornerRadiusPx = 28f,
                    gradientColors = colors,
                    borderColor = border,
                    topGlowColor = applyAlpha(0xFFFFFFFF.toInt(), 0.48f)
                )
            }
        }
    }

    fun renderProgressGlassBackground(
        opacityPercent: Int,
        widthPx: Int = 280,
        heightPx: Int = 190,
        isDark: Boolean = true
    ): Bitmap {
        val op = opacityPercent.coerceIn(WidgetAppearancePrefs.MIN_OPACITY_PERCENT, 100)
        val key = "prog_bg_v2|$isDark|$op|$widthPx|$heightPx"
        return getOrBuild(key) {
            val alphaFactor = op / 100f
            if (isDark) {
                renderAuroraGlassBackgroundBitmap(
                    widthPx = widthPx,
                    heightPx = heightPx,
                    cornerRadiusPx = 23f,
                    baseColors = intArrayOf(
                        applyAlpha(0xFF280D57.toInt(), alphaFactor),
                        applyAlpha(0xFF141E5A.toInt(), alphaFactor),
                        applyAlpha(0xFF0A4372.toInt(), alphaFactor)
                    ),
                    primaryGlowCenter = Pair(0.18f, 0.85f),
                    primaryGlowColor = applyAlpha(0xFF7C3AED.toInt(), (0.60f * alphaFactor).coerceAtLeast(0.16f)),
                    secondaryGlowCenter = Pair(0.86f, 0.14f),
                    secondaryGlowColor = applyAlpha(0xFFF97316.toInt(), (0.34f * alphaFactor).coerceAtLeast(0.10f)),
                    waveColors = Pair(
                        applyAlpha(0xFFA855F7.toInt(), 0.22f * alphaFactor + 0.04f),
                        applyAlpha(0xFF22D3EE.toInt(), 0.20f * alphaFactor + 0.04f)
                    ),
                    borderGradient = intArrayOf(
                        applyAlpha(0xFFA855F7.toInt(), 0.78f),
                        applyAlpha(0xFF60A5FA.toInt(), 0.65f),
                        applyAlpha(0xFF22D3EE.toInt(), 0.82f)
                    ),
                    sparkleColor = applyAlpha(0xFFDDD6FE.toInt(), 0.55f)
                )
            } else {
                val lightAlpha = (0.76f + 0.24f * alphaFactor).coerceAtMost(1f)
                renderAuroraGlassBackgroundBitmap(
                    widthPx = widthPx,
                    heightPx = heightPx,
                    cornerRadiusPx = 23f,
                    baseColors = intArrayOf(
                        applyAlpha(0xFFF5F3FF.toInt(), lightAlpha),
                        applyAlpha(0xFFE0F2FE.toInt(), lightAlpha),
                        applyAlpha(0xFFCCFBF1.toInt(), lightAlpha)
                    ),
                    primaryGlowCenter = Pair(0.18f, 0.85f),
                    primaryGlowColor = applyAlpha(0xFFC4B5FD.toInt(), 0.36f * lightAlpha),
                    secondaryGlowCenter = Pair(0.85f, 0.18f),
                    secondaryGlowColor = applyAlpha(0xFF5EEAD4.toInt(), 0.30f * lightAlpha),
                    waveColors = Pair(
                        applyAlpha(0xFF8B5CF6.toInt(), 0.14f),
                        applyAlpha(0xFF06B6D4.toInt(), 0.14f)
                    ),
                    borderGradient = intArrayOf(
                        applyAlpha(0xFF7C3AED.toInt(), 0.50f),
                        applyAlpha(0xFF0284C7.toInt(), 0.45f),
                        applyAlpha(0xFF0D9488.toInt(), 0.50f)
                    ),
                    sparkleColor = applyAlpha(0xFF7C3AED.toInt(), 0.28f)
                )
            }
        }
    }

    fun renderProgressGlassTile(
        opacityPercent: Int,
        highlighted: Boolean = false,
        widthPx: Int = 460,
        heightPx: Int = 140,
        isDark: Boolean = true
    ): Bitmap {
        val op = opacityPercent.coerceIn(WidgetAppearancePrefs.MIN_OPACITY_PERCENT, 100)
        val key = "prog_tile_v2|$isDark|$highlighted|$op|$widthPx|$heightPx"
        return getOrBuild(key) {
            val alphaFactor = op / 100f
            if (isDark) {
                val fillAlpha = if (highlighted) 0.24f + 0.16f * alphaFactor else 0.18f + 0.14f * alphaFactor
                renderGlassContainerBitmap(
                    widthPx = widthPx,
                    heightPx = heightPx,
                    cornerRadiusPx = 30f,
                    gradientColors = intArrayOf(
                        applyAlpha(0xFF1F1D57.toInt(), fillAlpha + 0.22f),
                        applyAlpha(0xFF0F1942.toInt(), fillAlpha + 0.32f)
                    ),
                    borderColor = applyAlpha(
                        if (highlighted) 0xFF2DD4BF.toInt() else 0xFF818CF8.toInt(),
                        if (highlighted) 0.62f else 0.34f
                    ),
                    topGlowColor = applyAlpha(0xFFFFFFFF.toInt(), 0.15f)
                )
            } else {
                renderGlassContainerBitmap(
                    widthPx = widthPx,
                    heightPx = heightPx,
                    cornerRadiusPx = 30f,
                    gradientColors = intArrayOf(
                        applyAlpha(0xFFFFFFFF.toInt(), (0.72f + 0.22f * alphaFactor).coerceAtMost(0.96f)),
                        applyAlpha(0xFFECFEFF.toInt(), (0.64f + 0.22f * alphaFactor).coerceAtMost(0.93f))
                    ),
                    borderColor = applyAlpha(
                        if (highlighted) 0xFF0D9488.toInt() else 0xFF6366F1.toInt(),
                        if (highlighted) 0.42f else 0.26f
                    ),
                    topGlowColor = applyAlpha(0xFFFFFFFF.toInt(), 0.50f)
                )
            }
        }
    }

    /**
     * Frosted glass pill container (optionally with a luminous glowing status dot) matching Reference Image 2.
     */
    fun renderAuroraPillBitmap(
        opacityPercent: Int,
        isDark: Boolean = true,
        borderColorArgb: Int = if (isDark) 0x55FFFFFF else 0x440284C7,
        fillTopArgb: Int = if (isDark) 0x88140C2E.toInt() else 0xCCFFFFFF.toInt(),
        fillBottomArgb: Int = if (isDark) 0xAA0C0720.toInt() else 0xBBF1F5F9.toInt(),
        dotColorArgb: Int? = null,
        dotOnRight: Boolean = true,
        widthPx: Int = 260,
        heightPx: Int = 58
    ): Bitmap {
        val op = opacityPercent.coerceIn(WidgetAppearancePrefs.MIN_OPACITY_PERCENT, 100)
        val key = "aurora_pill|$op|$isDark|$borderColorArgb|$fillTopArgb|$fillBottomArgb|${dotColorArgb ?: 0}|$dotOnRight|$widthPx|$heightPx"
        return getOrBuild(key) {
            val alphaScale = (0.55f + 0.45f * (op / 100f)).coerceIn(0.4f, 1f)
            val bmp = Bitmap.createBitmap(widthPx.coerceAtLeast(20), heightPx.coerceAtLeast(16), Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            val pad = 2f
            val rect = RectF(pad, pad, widthPx - pad, heightPx - pad)
            val radius = (heightPx - pad * 2f) / 2f

            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, 0f, heightPx.toFloat(),
                    intArrayOf(applyAlpha(fillTopArgb, alphaScale), applyAlpha(fillBottomArgb, alphaScale)),
                    null,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRoundRect(rect, radius, radius, fillPaint)

            val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, pad, 0f, heightPx * 0.5f,
                    intArrayOf(applyAlpha(0xFFFFFFFF.toInt(), if (isDark) 0.16f else 0.45f), 0x00FFFFFF),
                    null,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.save()
            val clip = Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) }
            canvas.clipPath(clip)
            canvas.drawRect(RectF(pad, pad, widthPx - pad, heightPx * 0.5f), sheenPaint)
            canvas.restore()

            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2.0f
                color = borderColorArgb
            }
            canvas.drawRoundRect(rect, radius, radius, borderPaint)

            if (dotColorArgb != null) {
                val dotR = (heightPx * 0.145f).coerceIn(5f, 10f)
                val cx = if (dotOnRight) widthPx - heightPx * 0.48f else heightPx * 0.48f
                val cy = heightPx / 2f
                val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        cx, cy, dotR * 2.5f,
                        intArrayOf(applyAlpha(dotColorArgb, 0.78f), 0x00000000),
                        null,
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawCircle(cx, cy, dotR * 2.5f, haloPaint)
                val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = dotColorArgb
                }
                canvas.drawCircle(cx, cy, dotR, corePaint)
            }
            bmp
        }
    }

    /**
     * Circular frosted glass icon button matching the sleek circular chevron / settings buttons in Reference Image 2.
     */
    fun renderCircleGlassButtonBitmap(
        opacityPercent: Int,
        isDark: Boolean = true,
        accentColorArgb: Int = if (isDark) 0xFFFFFFFF.toInt() else 0xFF0284C7.toInt(),
        px: Int = 72
    ): Bitmap {
        val op = opacityPercent.coerceIn(WidgetAppearancePrefs.MIN_OPACITY_PERCENT, 100)
        val key = "circle_btn|$op|$isDark|$accentColorArgb|$px"
        return getOrBuild(key) {
            val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            val cx = px / 2f
            val cy = px / 2f
            val r = px / 2f - 3f
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, 0f, px.toFloat(),
                    if (isDark) {
                        intArrayOf(applyAlpha(0xFFFFFFFF.toInt(), 0.22f), applyAlpha(0xFF0F172A.toInt(), 0.56f))
                    } else {
                        intArrayOf(applyAlpha(0xFFFFFFFF.toInt(), 0.92f), applyAlpha(0xFFE0F2FE.toInt(), 0.85f))
                    },
                    null,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawCircle(cx, cy, r, fillPaint)
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2.0f
                color = applyAlpha(accentColorArgb, if (isDark) 0.40f else 0.35f)
            }
            canvas.drawCircle(cx, cy, r, borderPaint)
            bmp
        }
    }

    /**
     * Luminous fiery gradient countdown ring for the Exam widget (matching Reference Image 2's glowing yellow-orange-magenta ring).
     */
    fun renderExamRingGlowBitmap(
        daysRemaining: Long,
        px: Int = 220,
        isDark: Boolean = true
    ): Bitmap {
        val clampedDays = daysRemaining.coerceIn(0L, 30L)
        val key = "exam_ring_glow_v3|$clampedDays|$px|$isDark"
        return getOrBuild(key) {
            val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            val strokeWidth = px * 0.082f
            val pad = strokeWidth * 1.10f + 4f
            val rect = RectF(pad, pad, px - pad, px - pad)
            val cx = px / 2f
            val cy = px / 2f

            // Subtle dark interior disk for crisp numeral contrast and generous breathing space
            val innerRadius = ((px / 2f) - pad - strokeWidth * 0.45f).coerceAtLeast(10f)
            val innerDiscPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    cx, cy, innerRadius,
                    if (isDark) {
                        intArrayOf(applyAlpha(0xFF280B45.toInt(), 0.72f), applyAlpha(0xFF14072A.toInt(), 0.35f))
                    } else {
                        intArrayOf(applyAlpha(0xFFFFFFFF.toInt(), 0.85f), applyAlpha(0xFFFDF2F8.toInt(), 0.65f))
                    },
                    null,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawCircle(cx, cy, innerRadius, innerDiscPaint)

            val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                this.strokeWidth = strokeWidth
                color = if (isDark) 0x33FFFFFF else 0x260F172A
                strokeCap = Paint.Cap.ROUND
            }
            canvas.drawArc(rect, 0f, 360f, false, trackPaint)

            val fraction = calculateThirtyDayRingFraction(daysRemaining)
            val displaySweep = 360f * fraction
            val startAngle = -90f
            val sweepColors = intArrayOf(
                0xFFFDE047.toInt(),
                0xFFFB923C.toInt(),
                0xFFF43F5E.toInt(),
                0xFFC026D3.toInt(),
                0xFFFDE047.toInt()
            )
            if (displaySweep > 0f) {
                val auraPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    this.strokeWidth = strokeWidth * 1.65f
                    strokeCap = Paint.Cap.ROUND
                    color = if (daysRemaining <= 1L) 0x55F43F5E else 0x55FB923C
                    maskFilter = BlurMaskFilter(strokeWidth * 0.55f, BlurMaskFilter.Blur.NORMAL)
                }
                canvas.drawArc(rect, startAngle, displaySweep, false, auraPaint)

                val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    this.strokeWidth = strokeWidth
                    strokeCap = Paint.Cap.ROUND
                    shader = SweepGradient(cx, cy, sweepColors, null)
                }
                canvas.drawArc(rect, startAngle, displaySweep, false, arcPaint)
            } else {
                val beaconPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xFFF43F5E.toInt()
                    setShadowLayer(strokeWidth * 0.8f, 0f, 0f, 0x88F43F5E.toInt())
                }
                canvas.drawCircle(cx, pad, strokeWidth * 0.58f, beaconPaint)
            }
            bmp
        }
    }

    /**
     * Vertical timeline connector segment + glowing node dot (Cyan -> Violet -> Amber) matching Reference Image 2.
     */
    fun renderClassTimelineNodeBitmap(
        nodeColorArgb: Int,
        isFirst: Boolean,
        isLast: Boolean,
        lineColorTopArgb: Int = 0xFF22D3EE.toInt(),
        lineColorBottomArgb: Int = 0xFFA855F7.toInt(),
        widthPx: Int = 36,
        heightPx: Int = 110
    ): Bitmap {
        val key = "timeline_node|$nodeColorArgb|$isFirst|$isLast|$lineColorTopArgb|$lineColorBottomArgb|$widthPx|$heightPx"
        return getOrBuild(key) {
            val bmp = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            val cx = widthPx / 2f
            val cy = heightPx / 2f
            val topY = if (isFirst) cy else 0f
            val bottomY = if (isLast) cy else heightPx.toFloat()

            if (bottomY > topY) {
                val glowLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 7f
                    color = applyAlpha(nodeColorArgb, 0.32f)
                }
                canvas.drawLine(cx, topY, cx, bottomY, glowLinePaint)

                val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 3.2f
                    shader = LinearGradient(
                        cx, topY, cx, bottomY,
                        intArrayOf(lineColorTopArgb, lineColorBottomArgb),
                        null,
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawLine(cx, topY, cx, bottomY, linePaint)
            }

            val haloR = min(widthPx, heightPx) * 0.42f
            val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    cx, cy, haloR,
                    intArrayOf(applyAlpha(nodeColorArgb, 0.72f), 0x00000000),
                    null,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawCircle(cx, cy, haloR, haloPaint)

            val dotR = widthPx * 0.23f
            val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = nodeColorArgb
            }
            canvas.drawCircle(cx, cy, dotR, dotPaint)

            val specPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xAAFFFFFF.toInt()
            }
            canvas.drawCircle(cx - dotR * 0.25f, cy - dotR * 0.25f, dotR * 0.30f, specPaint)
            bmp
        }
    }

    /**
     * Glowing cyan-bordered frosted active class capsule matching Reference Image 2.
     */
    fun renderClassActiveRowBitmap(
        opacityPercent: Int,
        isDark: Boolean = true,
        isOngoing: Boolean = true,
        widthPx: Int = 520,
        heightPx: Int = 128
    ): Bitmap {
        val op = opacityPercent.coerceIn(WidgetAppearancePrefs.MIN_OPACITY_PERCENT, 100)
        val key = "class_active_row|$op|$isDark|$isOngoing|$widthPx|$heightPx"
        return getOrBuild(key) {
            val alphaFactor = op / 100f
            val bmp = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            val pad = 3f
            val rect = RectF(pad, pad, widthPx - pad, heightPx - pad)
            val radius = 32f

            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, widthPx.toFloat(), heightPx.toFloat(),
                    if (isDark) {
                        intArrayOf(
                            applyAlpha(if (isOngoing) 0xFF0E7490.toInt() else 0xFF1D4ED8.toInt(), 0.34f + 0.16f * alphaFactor),
                            applyAlpha(0xFF082F5E.toInt(), 0.48f + 0.18f * alphaFactor),
                            applyAlpha(if (isOngoing) 0xFF06B6D4.toInt() else 0xFF0284C7.toInt(), 0.26f + 0.14f * alphaFactor)
                        )
                    } else {
                        intArrayOf(
                            applyAlpha(0xFFFFFFFF.toInt(), 0.88f),
                            applyAlpha(0xFFE0F2FE.toInt(), 0.85f)
                        )
                    },
                    null,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRoundRect(rect, radius, radius, fillPaint)

            val borderGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 5.5f
                color = applyAlpha(if (isOngoing) 0xFF22D3EE.toInt() else 0xFF38BDF8.toInt(), if (isDark) 0.32f else 0.22f)
            }
            canvas.drawRoundRect(rect, radius, radius, borderGlowPaint)

            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2.4f
                shader = LinearGradient(
                    0f, 0f, widthPx.toFloat(), heightPx.toFloat(),
                    intArrayOf(
                        if (isDark) 0xFF67E8F9.toInt() else 0xFF0891B2.toInt(),
                        if (isDark) 0xFF38BDF8.toInt() else 0xFF0284C7.toInt(),
                        if (isDark) 0xFF22D3EE.toInt() else 0xFF06B6D4.toInt()
                    ),
                    null,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRoundRect(rect, radius, radius, borderPaint)
            bmp
        }
    }

    /**
     * Rounded oval-halo Term GPA card with glowing emerald-cyan edge arc matching Reference Image 2.
     */
    fun renderTermGpaGlowCardBitmap(
        opacityPercent: Int,
        isDark: Boolean = true,
        widthPx: Int = 280,
        heightPx: Int = 210
    ): Bitmap {
        val op = opacityPercent.coerceIn(WidgetAppearancePrefs.MIN_OPACITY_PERCENT, 100)
        val key = "term_gpa_glow|$op|$isDark|$widthPx|$heightPx"
        return getOrBuild(key) {
            val alphaFactor = op / 100f
            val bmp = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            val pad = 5f
            val rect = RectF(pad, pad, widthPx - pad, heightPx - pad)
            val radius = heightPx * 0.44f

            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    widthPx * 0.65f,
                    heightPx * 0.60f,
                    widthPx * 0.85f,
                    if (isDark) {
                        intArrayOf(
                            applyAlpha(0xFF064E5B.toInt(), 0.56f + 0.20f * alphaFactor),
                            applyAlpha(0xFF15194D.toInt(), 0.72f + 0.20f * alphaFactor),
                            applyAlpha(0xFF1A1042.toInt(), 0.82f + 0.14f * alphaFactor)
                        )
                    } else {
                        intArrayOf(
                            applyAlpha(0xFFCCFBF1.toInt(), 0.88f),
                            applyAlpha(0xFFFFFFFF.toInt(), 0.92f)
                        )
                    },
                    null,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRoundRect(rect, radius, radius, fillPaint)

            // Outer soft cyan-emerald halo
            val outerGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 7f
                shader = LinearGradient(
                    0f, 0f, widthPx.toFloat(), heightPx.toFloat(),
                    intArrayOf(0x182DD4BF, 0x6610B981, 0x8822D3EE.toInt()),
                    null,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRoundRect(rect, radius, radius, outerGlow)

            // Crisp bright glowing rim
            val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 3.4f
                shader = LinearGradient(
                    0f, 0f, widthPx.toFloat(), heightPx.toFloat(),
                    if (isDark) {
                        intArrayOf(0x55818CF8, 0xAA2DD4BF.toInt(), 0xFF34D399.toInt(), 0xFF22D3EE.toInt())
                    } else {
                        intArrayOf(0x660284C7, 0xCC0D9488.toInt(), 0xEE059669.toInt())
                    },
                    null,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRoundRect(rect, radius, radius, rimPaint)
            bmp
        }
    }

    /** Three rounded comparison bars for previous-term, current-term, and cumulative GPA. */
    fun renderMiniBarChartBitmap(
        currentTermGpa: Double? = null,
        previousTermDelta: Double? = null,
        cumulativeGpa: Double? = null,
        isDark: Boolean = true,
        widthPx: Int = 64,
        heightPx: Int = 46
    ): Bitmap {
        val current = currentTermGpa?.coerceIn(0.0, 20.0)
        val previous = if (current != null && previousTermDelta != null) {
            (current - previousTermDelta).coerceIn(0.0, 20.0)
        } else {
            null
        }
        val cumulative = cumulativeGpa?.coerceIn(0.0, 20.0)
        val values = listOf(previous, current, cumulative)
        val key = "mini_bars|${values.joinToString { it?.times(10)?.roundToInt()?.toString() ?: "-" }}|$isDark|$widthPx|$heightPx"
        return getOrBuild(key) {
            val bmp = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            val barWidth = widthPx * 0.18f
            val gap = widthPx * 0.12f
            val startX = (widthPx - (barWidth * 3f + gap * 2f)) / 2f
            val bottom = heightPx - 2f
            val chartHeight = heightPx - 7f
            val baselinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isDark) 0x66FFFFFF else 0x55334155
                strokeWidth = (heightPx * 0.035f).coerceAtLeast(1f)
            }
            canvas.drawLine(startX - 2f, bottom, widthPx - startX + 2f, bottom, baselinePaint)

            values.forEachIndexed { idx, value ->
                val frac = ((value ?: 0.0) / 20.0).toFloat().coerceIn(0f, 1f)
                if (value == null || frac <= 0f) return@forEachIndexed
                val left = startX + idx * (barWidth + gap)
                val top = bottom - chartHeight * frac
                val rect = RectF(left, top, left + barWidth, bottom)
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        left, top, left, bottom,
                        when (idx) {
                            0 -> intArrayOf(0xFF8B5CF6.toInt(), 0xFFC084FC.toInt())
                            1 -> intArrayOf(0xFF22D3EE.toInt(), 0xFF38BDF8.toInt())
                            else -> intArrayOf(0xFFFBBF24.toInt(), 0xFFF97316.toInt())
                        },
                        null,
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRoundRect(rect, barWidth / 2f, barWidth / 2f, paint)
                val highlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (isDark) 0x99FFFFFF.toInt() else 0xAAFFFFFF.toInt()
                    strokeWidth = (barWidth * 0.12f).coerceAtLeast(1f)
                    strokeCap = Paint.Cap.ROUND
                }
                canvas.drawLine(
                    left + barWidth * 0.25f,
                    top + barWidth * 0.35f,
                    left + barWidth * 0.25f,
                    bottom - barWidth * 0.35f,
                    highlightPaint
                )
            }
            bmp
        }
    }

    /**
     * Bright emerald-green glowing circle with crisp white checkmark matching Reference Image 2.
     */
    fun renderCheckCircleBadgeBitmap(px: Int = 56): Bitmap {
        val key = "check_badge|$px"
        return getOrBuild(key) {
            val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            val cx = px / 2f
            val cy = px / 2f
            val r = px * 0.37f

            val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    cx, cy, px * 0.50f,
                    intArrayOf(0x7710B981, 0x0010B981),
                    null,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawCircle(cx, cy, px * 0.50f, haloPaint)

            val circlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, cy - r, 0f, cy + r,
                    intArrayOf(0xFF34D399.toInt(), 0xFF059669.toInt()),
                    null,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawCircle(cx, cy, r, circlePaint)

            val checkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = px * 0.095f
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                color = android.graphics.Color.WHITE
            }
            val checkPath = Path().apply {
                moveTo(cx - r * 0.42f, cy + r * 0.04f)
                lineTo(cx - r * 0.08f, cy + r * 0.36f)
                lineTo(cx + r * 0.46f, cy - r * 0.28f)
            }
            canvas.drawPath(checkPath, checkPaint)
            bmp
        }
    }

    /**
     * Thick rounded neon purple -> cyan progress capsule matching Reference Image 2.
     */
    fun renderThickGradientProgressBarBitmap(
        fraction: Float,
        widthPx: Int = 420,
        heightPx: Int = 26,
        isDark: Boolean = true
    ): Bitmap {
        val clamped = fraction.coerceIn(0f, 1f)
        val pctBucket = (clamped * 100f).roundToInt()
        val key = "thick_hbar|$pctBucket|$widthPx|$heightPx|$isDark"
        return getOrBuild(key) {
            val bmp = Bitmap.createBitmap(widthPx.coerceAtLeast(24), heightPx.coerceAtLeast(12), Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            val r = heightPx / 2f
            val trackRect = RectF(1f, 1f, widthPx - 1f, heightPx - 1f)
            val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isDark) 0x55080D2B else 0x260F172A
            }
            canvas.drawRoundRect(trackRect, r, r, trackPaint)

            val trackBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 1.6f
                color = if (isDark) 0x33FFFFFF else 0x220F172A
            }
            canvas.drawRoundRect(trackRect, r, r, trackBorderPaint)

            if (clamped > 0f) {
                val fillW = (widthPx * clamped).coerceAtLeast(heightPx.toFloat()).coerceAtMost(widthPx - 2f)
                // Anchor progress visually from right in Persian RTL layout
                val fillRect = RectF(widthPx - 1f - fillW, 1f, widthPx - 1f, heightPx - 1f)
                val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        fillRect.left, 0f, fillRect.right, 0f,
                        intArrayOf(
                            0xFF22D3EE.toInt(),
                            0xFF38BDF8.toInt(),
                            0xFF8B5CF6.toInt()
                        ),
                        null,
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRoundRect(fillRect, r, r, fillPaint)
            }
            bmp
        }
    }

    private fun renderAuroraGlassBackgroundBitmap(
        widthPx: Int,
        heightPx: Int,
        cornerRadiusPx: Float,
        baseColors: IntArray,
        primaryGlowCenter: Pair<Float, Float>,
        primaryGlowColor: Int,
        secondaryGlowCenter: Pair<Float, Float>,
        secondaryGlowColor: Int,
        waveColors: Pair<Int, Int>,
        borderGradient: IntArray,
        sparkleColor: Int
    ): Bitmap {
        val w = widthPx.coerceAtLeast(32)
        val h = heightPx.coerceAtLeast(32)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val strokePad = 1.25f
        val rect = RectF(strokePad, strokePad, w - strokePad, h - strokePad)
        val clipPath = Path().apply {
            addRoundRect(rect, cornerRadiusPx, cornerRadiusPx, Path.Direction.CW)
        }

        canvas.save()
        canvas.clipPath(clipPath)

        // Base atmospheric gradient
        val basePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, w.toFloat(), h.toFloat(),
                baseColors,
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(rect, basePaint)

        // Primary corner aurora glow bloom
        val glow1 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                w * primaryGlowCenter.first,
                h * primaryGlowCenter.second,
                w * 0.62f,
                intArrayOf(primaryGlowColor, 0x00000000),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(rect, glow1)

        // Secondary opposite corner glow bloom
        val glow2 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                w * secondaryGlowCenter.first,
                h * secondaryGlowCenter.second,
                w * 0.56f,
                intArrayOf(secondaryGlowColor, 0x00000000),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(rect, glow2)

        // Organic layered aurora wave 1
        val wave1 = Path().apply {
            moveTo(0f, h * 0.62f)
            cubicTo(w * 0.25f, h * 0.30f, w * 0.58f, h * 0.85f, w.toFloat(), h * 0.34f)
            lineTo(w.toFloat(), h.toFloat())
            lineTo(0f, h.toFloat())
            close()
        }
        val wave1Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, h * 0.30f, w.toFloat(), h.toFloat(),
                intArrayOf(waveColors.first, 0x00FFFFFF),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawPath(wave1, wave1Paint)

        // Organic layered aurora wave 2
        val wave2 = Path().apply {
            moveTo(0f, 0f)
            lineTo(w.toFloat(), 0f)
            lineTo(w.toFloat(), h * 0.48f)
            cubicTo(w * 0.68f, h * 0.22f, w * 0.34f, h * 0.60f, 0f, h * 0.24f)
            close()
        }
        val wave2Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, w.toFloat(), h * 0.55f,
                intArrayOf(waveColors.second, 0x00FFFFFF),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawPath(wave2, wave2Paint)

        // Subtle top glass specular highlight
        val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, h * 0.32f,
                intArrayOf(0x28FFFFFF, 0x00FFFFFF),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(RectF(0f, 0f, w.toFloat(), h * 0.32f), sheenPaint)

        // Delicate ambient sparkle dust flecks
        val sparklePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = sparkleColor
        }
        val sparkles = arrayOf(
            Triple(0.14f, 0.24f, 1.0f),
            Triple(0.28f, 0.78f, 0.9f),
            Triple(0.46f, 0.19f, 0.8f),
            Triple(0.71f, 0.82f, 0.95f),
            Triple(0.89f, 0.32f, 0.75f)
        )
        sparkles.forEach { (sx, sy, sr) ->
            canvas.drawCircle(w * sx, h * sy, sr, sparklePaint)
        }

        canvas.restore()

        // Luminous gradient border rim
        val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.4f
            shader = LinearGradient(
                0f, 0f, w.toFloat(), h.toFloat(),
                borderGradient,
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(rect, cornerRadiusPx, cornerRadiusPx, rimPaint)
        return bmp
    }

    private fun renderGlassContainerBitmap(
        widthPx: Int,
        heightPx: Int,
        cornerRadiusPx: Float,
        gradientColors: IntArray,
        borderColor: Int,
        topGlowColor: Int
    ): Bitmap {
        val bmp = Bitmap.createBitmap(widthPx.coerceAtLeast(2), heightPx.coerceAtLeast(2), Bitmap.Config.ARGB_8888)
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
        val clipPath = Path().apply {
            addRoundRect(rect, cornerRadiusPx, cornerRadiusPx, Path.Direction.CW)
        }
        canvas.clipPath(clipPath)
        canvas.drawRect(sheenRect, sheenPaint)
        canvas.restore()

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.4f
            color = borderColor
        }
        canvas.drawRoundRect(rect, cornerRadiusPx, cornerRadiusPx, borderPaint)
        return bmp
    }

    fun buildCountdownRingBitmap(
        daysRemaining: Long,
        px: Int = 180,
        isDark: Boolean = true
    ): Bitmap {
        val clampedDays = daysRemaining.coerceIn(0L, 30L)
        val key = "countdown_ring|$clampedDays|$px|$isDark"
        return getOrBuild(key) {
            val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            val strokeWidth = px * 0.105f
            val pad = strokeWidth / 2f + 6f
            val rect = RectF(pad, pad, px - pad, px - pad)

            val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                this.strokeWidth = strokeWidth
                color = if (isDark) {
                    android.graphics.Color.argb(68, 255, 255, 255)
                } else {
                    android.graphics.Color.argb(56, 15, 23, 42)
                }
                strokeCap = Paint.Cap.ROUND
            }
            val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                this.strokeWidth = strokeWidth * 1.16f
                color = if (isDark) 0x77000000 else 0x33233455
                strokeCap = Paint.Cap.ROUND
            }
            canvas.save()
            canvas.translate(0f, strokeWidth * 0.09f)
            canvas.drawArc(rect, 0f, 360f, false, shadowPaint)
            canvas.restore()
            canvas.drawArc(rect, 0f, 360f, false, trackPaint)

            val progressFraction = calculateThirtyDayRingFraction(daysRemaining)
            val sweepColors = intArrayOf(
                android.graphics.Color.parseColor("#FFFB923C"),
                android.graphics.Color.parseColor("#FFF43F5E"),
                android.graphics.Color.parseColor("#FFC084FC"),
                android.graphics.Color.parseColor("#FFFDE047")
            )
            if (progressFraction > 0f) {
                val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    this.strokeWidth = strokeWidth * 1.45f
                    strokeCap = Paint.Cap.ROUND
                    color = android.graphics.Color.argb(52, 251, 146, 60)
                }
                canvas.drawArc(rect, -90f, 360f * progressFraction, false, glowPaint)

                val sweepPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    this.strokeWidth = strokeWidth
                    strokeCap = Paint.Cap.ROUND
                    shader = SweepGradient(px / 2f, px / 2f, sweepColors, null)
                }
                canvas.drawArc(rect, -90f, 360f * progressFraction, false, sweepPaint)
            } else {
                val beaconPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.FILL
                    color = android.graphics.Color.parseColor("#FFF43F5E")
                }
                canvas.drawCircle(px / 2f, pad, strokeWidth * 0.62f, beaconPaint)
            }
            bmp
        }
    }

    fun renderProgressRingBitmap(
        fraction: Float,
        px: Int = 180,
        isDark: Boolean = true
    ): Bitmap {
        val clamped = fraction.coerceIn(0f, 1f)
        val pctBucket = (clamped * 100f).roundToInt()
        val key = "prog_ring|$pctBucket|$px|$isDark"
        return getOrBuild(key) {
            val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            val strokeWidth = px * 0.11f
            val pad = strokeWidth / 2f + 6f
            val rect = RectF(pad, pad, px - pad, px - pad)

            val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                this.strokeWidth = strokeWidth
                color = if (isDark) {
                    android.graphics.Color.argb(66, 255, 255, 255)
                } else {
                    android.graphics.Color.argb(48, 15, 23, 42)
                }
                strokeCap = Paint.Cap.ROUND
            }
            canvas.drawArc(rect, 0f, 360f, false, trackPaint)

            if (clamped > 0f) {
                val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    this.strokeWidth = strokeWidth * 1.45f
                    strokeCap = Paint.Cap.ROUND
                    color = android.graphics.Color.argb(56, 45, 212, 191)
                }
                canvas.drawArc(rect, -90f, 360f * clamped, false, glowPaint)

                val sweepPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    this.strokeWidth = strokeWidth
                    strokeCap = Paint.Cap.ROUND
                    shader = SweepGradient(
                        px / 2f,
                        px / 2f,
                        intArrayOf(
                            android.graphics.Color.parseColor("#FF2DD4BF"),
                            android.graphics.Color.parseColor("#FF38BDF8"),
                            android.graphics.Color.parseColor("#FFA855F7"),
                            android.graphics.Color.parseColor("#FF2DD4BF")
                        ),
                        null
                    )
                }
                canvas.drawArc(rect, -90f, 360f * clamped, false, sweepPaint)
                val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    this.strokeWidth = strokeWidth * 0.20f
                    color = if (isDark) 0xAAFFFFFF.toInt() else 0xCCFFFFFF.toInt()
                    strokeCap = Paint.Cap.ROUND
                }
                canvas.drawArc(
                    rect,
                    -90f,
                    min(360f * clamped, 72f),
                    false,
                    sheenPaint
                )
            }
            bmp
        }
    }

    fun renderHorizontalProgressBarBitmap(
        fraction: Float,
        widthPx: Int = 360,
        heightPx: Int = 18,
        isDark: Boolean = true
    ): Bitmap = renderThickGradientProgressBarBitmap(
        fraction = fraction,
        widthPx = widthPx,
        heightPx = heightPx,
        isDark = isDark
    )

    /**
     * Renders text using the user's selected bundled [AppFont] (.ttf in res/font) onto a tightly
     * fitted cached Bitmap so Glance widgets visibly honor custom Persian fonts cleanly.
     */
    fun renderFontTextBitmap(
        context: Context,
        text: String,
        appFont: AppFont,
        textSizeSp: Float,
        colorArgb: Int,
        isBold: Boolean = false,
        maxWidthDp: Int = 220,
        maxLines: Int = 1,
        centered: Boolean = false
    ): Bitmap {
        val density = context.resources.displayMetrics.density.coerceAtLeast(1f)
        val scaledDensity = (context.resources.configuration.fontScale * density).coerceAtLeast(density)
        val maxWidthPx = (maxWidthDp * density).roundToInt().coerceAtLeast(32)
        val sizeKey = (textSizeSp * 10f).roundToInt()
        val key = "txt|${appFont.name}|$isBold|$sizeKey|$colorArgb|$maxWidthPx|$maxLines|$centered|$text"
        return getOrBuild(key) {
            val tf = resolveTypeface(context, appFont, isBold)
            val paint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
                color = colorArgb
                textSize = textSizeSp * scaledDensity
                typeface = tf
                if (isBold && (appFont == AppFont.IRAN_SANS || appFont == AppFont.AVINY || appFont == AppFont.MANELI)) {
                    isFakeBoldText = true
                }
            }
            val safeText = text.ifBlank { " " }
            val layout = StaticLayout.Builder.obtain(safeText, 0, safeText.length, paint, maxWidthPx)
                .setAlignment(if (centered) Layout.Alignment.ALIGN_CENTER else Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(0f, 1.0f)
                .setIncludePad(false)
                .setMaxLines(maxLines)
                .setEllipsize(TextUtils.TruncateAt.END)
                .setTextDirection(TextDirectionHeuristics.FIRSTSTRONG_RTL)
                .build()

            var maxLineW = 1
            for (i in 0 until layout.lineCount) {
                val w = ceil(layout.getLineWidth(i)).toInt()
                if (w > maxLineW) maxLineW = w
            }
            val outW = (maxLineW + 4).coerceIn(8, maxWidthPx)

            val finalLayout = if (outW < maxWidthPx) {
                StaticLayout.Builder.obtain(safeText, 0, safeText.length, paint, outW)
                    .setAlignment(if (centered) Layout.Alignment.ALIGN_CENTER else Layout.Alignment.ALIGN_NORMAL)
                    .setLineSpacing(0f, 1.0f)
                    .setIncludePad(false)
                    .setMaxLines(maxLines)
                    .setEllipsize(TextUtils.TruncateAt.END)
                    .setTextDirection(TextDirectionHeuristics.FIRSTSTRONG_RTL)
                    .build()
            } else {
                layout
            }
            val bmp = Bitmap.createBitmap(
                finalLayout.width.coerceAtLeast(4),
                finalLayout.height.coerceAtLeast(4),
                Bitmap.Config.ARGB_8888
            ).apply {
                this.density = context.resources.displayMetrics.densityDpi
            }
            val canvas = Canvas(bmp)
            finalLayout.draw(canvas)
            bmp
        }
    }

    private fun resolveTypeface(context: Context, appFont: AppFont, isBold: Boolean): Typeface {
        val resId = when (appFont) {
            AppFont.VAZIRMATN -> if (isBold) R.font.vazirmatn_bold else R.font.vazirmatn_medium
            AppFont.IRAN_SANS -> R.font.iranans
            AppFont.AVINY -> R.font.aviny
            AppFont.KOODK -> R.font.koodk
            AppFont.MANELI -> R.font.maneli
        }
        val base = runCatching { ResourcesCompat.getFont(context, resId) }.getOrNull()
            ?: runCatching {
                ResourcesCompat.getFont(context, if (isBold) R.font.vazirmatn_bold else R.font.vazirmatn_regular)
            }.getOrNull()
        return when {
            base != null && appFont != AppFont.VAZIRMATN && isBold -> Typeface.create(base, Typeface.BOLD)
            base != null -> base
            else -> if (isBold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }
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
